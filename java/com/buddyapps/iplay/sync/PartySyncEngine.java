package com.buddyapps.iplay.sync;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaMetadataRetriever;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.buddyapps.iplay.VideoItem;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Synchronized local PCM/ADPCM playback & broadcast engine for iPlay Music Sync (up to 20 speakers).
 * Host decodes local audio to 44.1 kHz stereo PCM, applies 5-band EQ, plays locally, and streams
 * timestamped ADPCM frames to every connected iPlay phone and browser speaker.
 */
public class PartySyncEngine {
    private static volatile PartySyncEngine instance;

    public static PartySyncEngine get(Context ctx) {
        if (instance == null) {
            synchronized (PartySyncEngine.class) {
                if (instance == null) instance = new PartySyncEngine(ctx.getApplicationContext());
            }
        }
        return instance;
    }

    public interface Listener {
        void onTrackChanged(VideoItem item);
        void onPlayStateChanged(boolean playing);
        void onQueueChanged();
        void onRepeatShuffleChanged();
        void onMicChanged(boolean active);
    }

    private final Context ctx;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final SharedPreferences prefs;

    public final EqualizerDsp eq = new EqualizerDsp();

    public final List<VideoItem> queue = new ArrayList<>();
    private final List<VideoItem> preShuffleQueue = new ArrayList<>();
    public int index = -1;
    public boolean shuffle = false;
    public int repeatMode = 1; // 0 off, 1 all, 2 one

    private volatile boolean playing = false;
    private volatile boolean paused = false;
    private int generation = 0;
    private int tokenCounter = (int) ((System.currentTimeMillis() / 1000L) & 0x3FFFFFFF) + 1;
    public volatile int currentToken = 0;

    private final Object trackLock = new Object();
    private AudioTrack audioTrack;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private volatile long trackStartPts = 0;
    private volatile long lastDecodedPts = 0;
    private volatile int lastDecodedFrames = 0;
    private volatile long wallAnchorNs = 0;
    private volatile long wallAnchorPts = 0;
    private volatile boolean wallClockActive = false;

    private Thread playbackThread;
    public volatile float localVolume = 1.0f;
    private PartyServer partyServer;
    private final Random random = new Random();

    public volatile boolean micActive = false;
    private AudioRecord micRecord;
    private Thread micThread;
    private final Object micLock = new Object();

    private final Runnable syncBroadcaster = new Runnable() {
        @Override
        public void run() {
            PartyServer ps = partyServer;
            if (ps != null && ps.isRunning()) {
                try {
                    VideoItem cur = getCurrentSong();
                    JSONObject o = new JSONObject();
                    o.put("t", "sync");
                    o.put("token", currentToken);
                    o.put("hostPts", getPositionFrame());
                    o.put("posMs", getPositionMs());
                    o.put("durationMs", cur != null ? cur.durationMs : 0);
                    o.put("clients", ps.getPeerCount());
                    o.put("max", PartyServer.MAX_DEVICES);
                    o.put("h", System.currentTimeMillis());
                    o.put("playing", isPlaying());
                    ps.broadcastJson(o);
                } catch (Exception ignored) {}
                mainHandler.postDelayed(this, 500);
            }
        }
    };

    private PartySyncEngine(Context ctx) {
        this.ctx = ctx;
        this.prefs = ctx.getSharedPreferences("iplay_sync_prefs", Context.MODE_PRIVATE);
        this.shuffle = prefs.getBoolean("shuffle", false);
        this.repeatMode = prefs.getInt("repeat", 1);
        this.localVolume = prefs.getFloat("local_vol", 1.0f);
        if (this.localVolume < 0.1f) this.localVolume = 1.0f;
        this.eq.enabled = prefs.getBoolean("eq_enabled", false);
        int preset = prefs.getInt("eq_preset", 0);
        if (preset >= 0 && preset < EqualizerDsp.PRESETS.length) eq.setPreset(preset);
        float[] savedBands = loadBands(prefs.getString("eq_bands", ""));
        if (savedBands != null) {
            for (int i = 0; i < 5; i++) eq.setBand(i, savedBands[i]);
        }
    }

    private float[] loadBands(String s) {
        try {
            if (s == null || s.isEmpty()) return null;
            String[] parts = s.split(",");
            if (parts.length != 5) return null;
            float[] out = new float[5];
            for (int i = 0; i < 5; i++) out[i] = Float.parseFloat(parts[i]);
            return out;
        } catch (Exception e) { return null; }
    }

    public void addListener(Listener l) { if (l != null && !listeners.contains(l)) listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    public boolean isPlaying() { return playing && !paused; }
    public boolean hasTrack() { synchronized (queue) { return index >= 0 && index < queue.size(); } }

    public VideoItem getCurrentSong() {
        synchronized (queue) {
            if (index >= 0 && index < queue.size()) return queue.get(index);
            return null;
        }
    }

    public long getDurationMs() {
        VideoItem s = getCurrentSong();
        return s != null ? s.durationMs : 0;
    }

    public long getPositionMs() {
        return (long) (getPositionFrame() / 44.1);
    }

    private void requestHostAudioFocus() {
        try {
            if (audioManager == null) audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                if (focusRequest == null) {
                    focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build())
                            .build();
                }
                audioManager.requestAudioFocus(focusRequest);
            } else {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Throwable ignored) {}
    }

    private void abandonHostAudioFocus() {
        try {
            if (audioManager != null && Build.VERSION.SDK_INT >= 26 && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
            }
        } catch (Throwable ignored) {}
    }

    public long getPositionFrame() {
        long headPts = trackStartPts;
        synchronized (trackLock) {
            AudioTrack at = audioTrack;
            if (at != null) {
                try {
                    if (at.getState() == AudioTrack.STATE_INITIALIZED) {
                        long head = at.getPlaybackHeadPosition() & 0xFFFFFFFFL;
                        headPts = trackStartPts + head;
                    }
                } catch (Throwable ignored) {}
            }
        }
        if (wallClockActive && isPlaying() && wallAnchorNs > 0) {
            long elapsedNs = Math.max(0L, System.nanoTime() - wallAnchorNs);
            long wallPts = wallAnchorPts + (elapsedNs * Protocol.SAMPLE_RATE) / 1_000_000_000L;
            if (headPts > trackStartPts + 441L && Math.abs(headPts - wallPts) < 44100L) {
                return headPts;
            }
            return wallPts;
        }
        return headPts;
    }

    public void setQueue(List<VideoItem> newQueue, int startIndex, long startPosMs, boolean playNow) {
        if (newQueue == null || newQueue.isEmpty()) return;
        synchronized (queue) {
            queue.clear();
            queue.addAll(newQueue);
            preShuffleQueue.clear();
            preShuffleQueue.addAll(newQueue);
            int safe = Math.max(0, Math.min(startIndex, newQueue.size() - 1));
            if (shuffle) {
                VideoItem chosen = newQueue.get(safe);
                Collections.shuffle(queue, random);
                queue.remove(chosen);
                queue.add(0, chosen);
                index = 0;
            } else {
                index = safe;
            }
        }
        notifyQueueChanged();
        startTrack(index, Math.max(0L, startPosMs), playNow);
    }

    public void setQueue(List<VideoItem> newQueue, int startIndex, boolean playNow) {
        setQueue(newQueue, startIndex, 0L, playNow);
    }

    public void skipToQueueIndex(int pos) {
        synchronized (queue) {
            if (pos < 0 || pos >= queue.size()) return;
            index = pos;
        }
        startTrack(index, 0L, true);
    }

    /** Removes a track from the shared queue cleanly so deleting a song never breaks Music Share playback. */
    public boolean removeQueueItem(int pos) {
        boolean removedCurrent = false;
        boolean wasPlaying = isPlaying();
        int nextIndex;
        synchronized (queue) {
            if (pos < 0 || pos >= queue.size()) return false;
            VideoItem removed = queue.remove(pos);
            preShuffleQueue.remove(removed);
            if (queue.isEmpty()) {
                index = -1;
                mainHandler.post(this::stopAll);
                notifyQueueChanged();
                PartySyncController.notifyMiniBar();
                return true;
            }
            if (pos < index) {
                index--;
                nextIndex = -1;
            } else if (pos == index) {
                removedCurrent = true;
                if (index >= queue.size()) index = 0;
                nextIndex = index;
            } else {
                nextIndex = -1;
            }
        }
        notifyQueueChanged();
        if (removedCurrent) {
            final int target = nextIndex;
            mainHandler.post(() -> startTrack(target, 0L, wasPlaying));
        }
        PartySyncController.notifyMiniBar();
        return true;
    }

    public void playPause() {
        if (!hasTrack()) return;
        if (isPlaying()) pause(); else resume();
    }

    public void pause() {
        if (!playing || paused) return;
        paused = true;
        // Snapshot exact current frame before stopping clock
        long snap = getPositionFrame();
        trackStartPts = snap;
        wallClockActive = false;
        try { if (audioTrack != null) audioTrack.pause(); } catch (Exception ignored) {}
        abandonHostAudioFocus();
        broadcastPlayState();
        notifyPlayState();
        PartySyncService.updateNotification(ctx);
    }

    public void resume() {
        if (!hasTrack()) return;
        long posMs = playing ? getPositionMs() : Math.max(0L, (long) (trackStartPts / 44.1));
        paused = false;
        startTrack(index, posMs, true);
    }

    public void seekTo(long ms) {
        if (!hasTrack()) return;
        long dur = getDurationMs();
        if (dur > 0) ms = Math.max(0L, Math.min(ms, Math.max(0L, dur - 500L)));
        else ms = Math.max(0L, ms);
        startTrack(index, ms, isPlaying());
    }

    public void next() {
        int nextIdx;
        synchronized (queue) {
            if (queue.isEmpty()) return;
            nextIdx = index + 1;
            if (nextIdx >= queue.size()) {
                if (repeatMode == 1 || isHosting()) nextIdx = 0;
                else {
                    pause();
                    seekTo(0);
                    return;
                }
            }
            index = nextIdx;
        }
        startTrack(nextIdx, 0L, true);
    }

    public void previous() {
        synchronized (queue) {
            if (queue.isEmpty()) return;
        }
        if (getPositionMs() > 3000 || index <= 0) {
            seekTo(0);
        } else {
            int prevIdx;
            synchronized (queue) {
                index = Math.max(0, index - 1);
                prevIdx = index;
            }
            startTrack(prevIdx, 0L, true);
        }
    }

    public void toggleShuffle() {
        shuffle = !shuffle;
        synchronized (queue) {
            if (shuffle) {
                if (preShuffleQueue.isEmpty()) preShuffleQueue.addAll(queue);
                VideoItem cur = getCurrentSong();
                Collections.shuffle(queue, random);
                if (cur != null) {
                    queue.remove(cur);
                    queue.add(0, cur);
                }
                index = 0;
            } else {
                VideoItem cur = getCurrentSong();
                queue.clear();
                queue.addAll(preShuffleQueue);
                index = cur != null ? Math.max(0, queue.indexOf(cur)) : 0;
            }
        }
        prefs.edit().putBoolean("shuffle", shuffle).apply();
        notifyRepeatShuffle();
        notifyQueueChanged();
    }

    public void cycleRepeat() {
        repeatMode = (repeatMode + 1) % 3;
        prefs.edit().putInt("repeat", repeatMode).apply();
        notifyRepeatShuffle();
    }

    public void setLocalVolume(float v) {
        localVolume = Math.max(0f, Math.min(1f, v));
        try { if (audioTrack != null) audioTrack.setVolume(localVolume); } catch (Exception ignored) {}
        prefs.edit().putFloat("local_vol", localVolume).apply();
    }

    private boolean isHosting() {
        return partyServer != null && partyServer.isRunning();
    }

    private void handleTrackEnded() {
        if (!hasTrack()) return;
        if (repeatMode == 2) { startTrack(index, 0L, true); return; }
        int nextIdx;
        synchronized (queue) {
            nextIdx = index + 1;
            if (nextIdx >= queue.size()) {
                if (repeatMode == 1 || isHosting()) nextIdx = 0;
                else {
                    stopAtEndOfQueue();
                    return;
                }
            }
            index = nextIdx;
        }
        startTrack(nextIdx, 0L, true);
    }

    private void stopAtEndOfQueue() {
        generation++;
        playing = false;
        paused = false;
        wallClockActive = false;
        try { if (audioTrack != null) { audioTrack.pause(); audioTrack.flush(); } } catch (Exception ignored) {}
        abandonHostAudioFocus();
        broadcastPlayState();
        notifyPlayState();
        PartySyncController.notifyMiniBar();
    }

    public void stopAll() {
        generation++;
        playing = false;
        paused = false;
        wallClockActive = false;
        AudioTrack old;
        synchronized (trackLock) {
            old = audioTrack;
            audioTrack = null;
        }
        if (old != null) {
            // Only pause here; owning playbackThread releases cleanly in its finally block (zero race crash!)
            try { old.pause(); } catch (Throwable ignored) {}
        }
        abandonHostAudioFocus();
        broadcastPlayState();
        notifyPlayState();
        PartySyncController.notifyMiniBar();
    }

    private void resolveMissingDurationAsync(final VideoItem item, final int myGen) {
        if (item == null || item.durationMs > 0 || item.uriString == null || item.uriString.isEmpty()) return;
        new Thread(() -> {
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            try {
                if (item.uriString.startsWith("/")) mmr.setDataSource(item.uriString);
                else mmr.setDataSource(ctx, Uri.parse(item.uriString));
                String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (d != null) {
                    long ms = Long.parseLong(d);
                    if (ms > 0) {
                        item.durationMs = ms;
                        if (myGen == generation) {
                            mainHandler.post(() -> {
                                if (myGen == generation) {
                                    for (Listener l : listeners) l.onTrackChanged(item);
                                }
                            });
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                try { mmr.release(); } catch (Throwable ignored) {}
            }
        }, "iPlaySync-Meta").start();
    }

    private void startTrack(final int trackIndex, final long startMs, final boolean playNow) {
        final VideoItem item;
        synchronized (queue) {
            if (trackIndex < 0 || trackIndex >= queue.size()) return;
            index = trackIndex;
            item = queue.get(trackIndex);
        }

        final int myGen = ++generation;
        currentToken = ++tokenCounter;
        final int myToken = currentToken;
        final long startPts = (startMs * Protocol.SAMPLE_RATE) / 1000L;
        trackStartPts = startPts;
        lastDecodedPts = startPts;
        lastDecodedFrames = 0;

        AudioTrack old;
        synchronized (trackLock) {
            old = audioTrack;
            audioTrack = null;
        }
        if (old != null) {
            // Only pause here; owning playbackThread releases cleanly in its finally block (zero race crash!)
            try { old.pause(); } catch (Throwable ignored) {}
        }

        playing = true;
        paused = !playNow;
        eq.resetState();
        resolveMissingDurationAsync(item, myGen);
        if (playNow) requestHostAudioFocus();

        int minBuf = AudioTrack.getMinBufferSize(Protocol.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        // Generous standard media buffer (~1.0s) for silky zero-stutter playback on ALL phones
        int bufBytes = Math.max(minBuf * 3, Protocol.SAMPLE_RATE * 2 * 2);

        final AudioTrack myTrack;
        AudioTrack built = null;
        try {
            AudioTrack.Builder tb = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(Protocol.SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build())
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM);
            built = tb.build();
            if (built.getState() != AudioTrack.STATE_INITIALIZED) {
                try { built.release(); } catch (Exception ignored) {}
                built = null;
            } else {
                built.setVolume(localVolume);
            }
        } catch (Exception ignored) {}
        myTrack = built;
        synchronized (trackLock) {
            audioTrack = myTrack;
        }

        wallAnchorPts = startPts;
        wallAnchorNs = System.nanoTime();
        wallClockActive = playNow;

        broadcastTrack(item, myToken, startPts, playNow);
        broadcastPlayState();
        broadcastSyncNow();

        final int[] stepState = new int[2];
        playbackThread = new Thread(() -> {
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            } catch (Throwable ignored) {}
            final boolean[] startedPlay = {false};
            final long[] paceStartNs = {0L};
            final long[] paceStartPts = {startPts};
            boolean trackHealthy = (myTrack != null);

            boolean completed = false;
            final com.buddyapps.iplay.DolbyAudioEngine soundLab = new com.buddyapps.iplay.DolbyAudioEngine(ctx);
            final long[] lastSlSyncMs = {0L};
            final boolean[] slActive = {false};
            try {
                completed = AudioDecoder.decode(ctx, item, startMs, chunk -> {
                    if (myGen != generation) return false;
                    while (paused && myGen == generation) {
                        paceStartNs[0] = 0L;
                        try { Thread.sleep(25); } catch (InterruptedException e) { return false; }
                    }
                    if (myGen != generation) return false;

                    if (paceStartNs[0] == 0L) {
                        paceStartNs[0] = System.nanoTime();
                        paceStartPts[0] = chunk.ptsFrame;
                        wallAnchorNs = paceStartNs[0];
                        wallAnchorPts = chunk.ptsFrame;
                        wallClockActive = true;
                    }

                    // HARD REAL-TIME PACER: never decode/broadcast faster than 1.000x real time
                    long emittedFrames = Math.max(0L, chunk.ptsFrame - paceStartPts[0]);
                    long dueNs = paceStartNs[0] + (emittedFrames * 1_000_000_000L) / Protocol.SAMPLE_RATE - 180_000_000L;
                    long waitNs = dueNs - System.nanoTime();
                    while (waitNs > 2_000_000L && myGen == generation && !paused) {
                        long ms = Math.min(20L, waitNs / 1_000_000L);
                        try { Thread.sleep(Math.max(1L, ms)); } catch (InterruptedException e) { return false; }
                        waitNs = dueNs - System.nanoTime();
                    }
                    if (myGen != generation) return false;

                    // Sync host's Sound Lab (DolbyAudioEngine) EQ, bass & 7.1 spatial width into the shared stream!
                    long nowMs = System.currentTimeMillis();
                    if (!eq.enabled && (nowMs - lastSlSyncMs[0]) > 1500L) {
                        lastSlSyncMs[0] = nowMs;
                        slActive[0] = eq.syncFromSoundLab(soundLab);
                    }
                    if (eq.enabled || slActive[0]) {
                        boolean prevEn = eq.enabled;
                        eq.enabled = true;
                        eq.process(chunk.pcm, chunk.frames);
                        eq.enabled = prevEn;
                    }

                    lastDecodedPts = chunk.ptsFrame;
                    lastDecodedFrames = chunk.frames;

                    // Broadcast paced chunk FIRST so host AudioTrack backpressure never starves receivers!
                    PartyServer ps = partyServer;
                    if (ps != null && ps.isRunning() && myGen == generation) {
                        ps.broadcastAudio(chunk.ptsFrame, chunk.frames, chunk.pcm, stepState, myToken);
                    }

                    // Write cleanly to host AudioTrack (solely owned by this thread!)
                    if (myTrack != null && myGen == generation) {
                        try {
                            int written = 0;
                            int totalShorts = chunk.frames * 2;
                            int tries = 0;
                            while (written < totalShorts && myGen == generation && tries++ < 80) {
                                if (paused) {
                                    Thread.sleep(25);
                                    continue;
                                }
                                int w = myTrack.write(chunk.pcm, written, totalShorts - written, AudioTrack.WRITE_NON_BLOCKING);
                                if (w < 0) break;
                                if (w == 0) {
                                    if (!startedPlay[0] && playNow) {
                                        try { myTrack.play(); startedPlay[0] = true; } catch (Throwable ignored) {}
                                    }
                                    Thread.sleep(6);
                                    continue;
                                }
                                written += w;
                                if (!startedPlay[0] && playNow) {
                                    try { myTrack.play(); startedPlay[0] = true; } catch (Throwable ignored) {}
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                    return myGen == generation;
                });
            } finally {
                // Sole safe owner: release myTrack only after decode loop exits completely!
                synchronized (trackLock) {
                    if (audioTrack == myTrack) audioTrack = null;
                }
                if (myTrack != null) {
                    try { myTrack.pause(); } catch (Throwable ignored) {}
                    try { myTrack.flush(); } catch (Throwable ignored) {}
                    try { myTrack.release(); } catch (Throwable ignored) {}
                }
            }

            if (completed && myGen == generation) {
                try { Thread.sleep(600); } catch (InterruptedException ignored) {}
                if (myGen == generation) {
                    mainHandler.post(() -> {
                        if (myGen == generation) handleTrackEnded();
                    });
                }
            }
        }, "iPlaySync-Playback");
        playbackThread.start();

        mainHandler.post(() -> {
            for (Listener l : listeners) l.onTrackChanged(item);
            for (Listener l : listeners) l.onPlayStateChanged(isPlaying());
        });
        PartySyncService.updateNotification(ctx);
        PartySyncController.notifyMiniBar();
    }

    private void broadcastSyncNow() {
        PartyServer ps = partyServer;
        if (ps != null && ps.isRunning()) {
            try {
                VideoItem cur = getCurrentSong();
                JSONObject o = new JSONObject();
                o.put("t", "sync");
                o.put("token", currentToken);
                o.put("hostPts", getPositionFrame());
                o.put("posMs", getPositionMs());
                o.put("durationMs", cur != null ? cur.durationMs : 0);
                o.put("clients", ps.getPeerCount());
                o.put("max", PartyServer.MAX_DEVICES);
                o.put("h", System.currentTimeMillis());
                o.put("playing", isPlaying());
                ps.broadcastJson(o);
            } catch (Exception ignored) {}
        }
    }

    public void attachPartyServer(PartyServer server) {
        this.partyServer = server;
        server.stateBridge = new PartyServer.StateBridge() {
            @Override
            public JSONObject getPartyState() {
                JSONObject o = new JSONObject();
                try {
                    VideoItem s = getCurrentSong();
                    o.put("t", "track");
                    o.put("token", currentToken);
                    o.put("title", s != null ? safeTitle(s) : "");
                    o.put("artist", s != null ? safeArtist(s) : "");
                    o.put("album", s != null && s.album != null ? s.album : "");
                    o.put("durationMs", s != null ? s.durationMs : 0);
                    o.put("ptsFrame", getPositionFrame());
                    o.put("playing", isPlaying());
                } catch (Exception ignored) {}
                return o;
            }

            @Override
            public void onClientCommand(int peerId, JSONObject msg) {
                // Host controls playback; speakers control only their own volume.
            }
        };
        mainHandler.removeCallbacks(syncBroadcaster);
        mainHandler.post(syncBroadcaster);
        broadcastPlayState();
    }

    public void detachPartyServer() {
        this.partyServer = null;
        mainHandler.removeCallbacks(syncBroadcaster);
    }

    private static String safeTitle(VideoItem s) {
        if (s.title != null && !s.title.trim().isEmpty()) return s.title.trim();
        if (s.displayName != null && !s.displayName.trim().isEmpty()) return s.displayName.trim();
        return "Music";
    }

    private static String safeArtist(VideoItem s) {
        return (s.artist != null && !s.artist.trim().isEmpty()) ? s.artist.trim() : "iPlay Music";
    }

    private void broadcastTrack(VideoItem s, int token, long ptsFrame, boolean playNow) {
        PartyServer ps = partyServer;
        if (ps != null && ps.isRunning()) {
            try {
                JSONObject o = new JSONObject();
                o.put("t", "track");
                o.put("token", token);
                o.put("title", safeTitle(s));
                o.put("artist", safeArtist(s));
                o.put("album", s.album != null ? s.album : "");
                o.put("durationMs", s.durationMs);
                o.put("ptsFrame", ptsFrame);
                o.put("playing", playNow);
                ps.broadcastJson(o);
            } catch (Exception ignored) {}
        }
    }

    private void broadcastPlayState() {
        PartyServer ps = partyServer;
        if (ps != null && ps.isRunning()) {
            try {
                VideoItem s = getCurrentSong();
                JSONObject o = new JSONObject();
                o.put("t", "playstate");
                o.put("playing", isPlaying());
                o.put("token", currentToken);
                o.put("title", s != null ? safeTitle(s) : "");
                o.put("artist", s != null ? safeArtist(s) : "");
                o.put("ptsFrame", getPositionFrame());
                ps.broadcastJson(o);
            } catch (Exception ignored) {}
        }
    }

    public void setEqEnabled(boolean enabled) {
        eq.enabled = enabled;
        prefs.edit().putBoolean("eq_enabled", enabled).apply();
    }

    public void setEqPreset(int presetIndex) {
        eq.setPreset(presetIndex);
        prefs.edit().putInt("eq_preset", presetIndex).apply();
        saveBands();
    }

    public void setEqBand(int band, float db) {
        eq.setBand(band, db);
        saveBands();
    }

    private void saveBands() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            if (i > 0) sb.append(",");
            sb.append(eq.getBand(i));
        }
        prefs.edit().putString("eq_bands", sb.toString()).apply();
    }

    public boolean startMic() {
        synchronized (micLock) {
            if (micActive) return true;
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            try {
                int rate = 22050;
                int minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                int bufSize = Math.max(minBuf * 2, 8192);
                AudioRecord rec = new AudioRecord(MediaRecorder.AudioSource.MIC, rate,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize);
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    rec.release();
                    return false;
                }
                micRecord = rec;
                micActive = true;
                rec.startRecording();
                PartyServer ps = partyServer;
                if (ps != null && ps.isRunning()) {
                    try { ps.broadcastJson(new JSONObject().put("t", "mic_start")); } catch (Exception ignored) {}
                }
                PartySyncService.updateNotification(ctx);
                micThread = new Thread(() -> {
                    byte[] buf = new byte[2048];
                    while (micActive) {
                        try {
                            int n = rec.read(buf, 0, buf.length);
                            if (n > 0) {
                                PartyServer p = partyServer;
                                if (p != null && p.isRunning()) p.broadcastMic(buf, n);
                            }
                        } catch (Exception e) { break; }
                    }
                }, "iPlaySync-Mic");
                micThread.start();
                mainHandler.post(() -> {
                    for (Listener l : listeners) l.onMicChanged(true);
                });
                return true;
            } catch (Exception e) {
                micActive = false;
                return false;
            }
        }
    }

    public void stopMic() {
        synchronized (micLock) {
            if (!micActive) return;
            micActive = false;
            try { if (micRecord != null) micRecord.stop(); } catch (Exception ignored) {}
            try { if (micRecord != null) micRecord.release(); } catch (Exception ignored) {}
            micRecord = null;
            PartyServer ps = partyServer;
            if (ps != null && ps.isRunning()) {
                try { ps.broadcastJson(new JSONObject().put("t", "mic_stop")); } catch (Exception ignored) {}
            }
            PartySyncService.updateNotification(ctx);
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onMicChanged(false);
            });
        }
    }

    private void notifyPlayState() {
        mainHandler.post(() -> {
            for (Listener l : listeners) l.onPlayStateChanged(isPlaying());
        });
        PartySyncController.notifyMiniBar();
    }

    private void notifyQueueChanged() {
        mainHandler.post(() -> { for (Listener l : listeners) l.onQueueChanged(); });
    }

    private void notifyRepeatShuffle() {
        mainHandler.post(() -> { for (Listener l : listeners) l.onRepeatShuffleChanged(); });
    }
}
