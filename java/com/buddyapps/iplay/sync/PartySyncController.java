package com.buddyapps.iplay.sync;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import com.buddyapps.iplay.MusicPlaybackService;
import com.buddyapps.iplay.VideoItem;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Process-wide owner of iPlay's offline multi-speaker Party Sync engine (up to 20 speakers).
 */
public class PartySyncController {
    public static final String EXTRA_AUTO_SYNC = "auto_sync";

    private static volatile PartySyncController instance;
    private static volatile List<VideoItem> cachedLibrarySongs = new ArrayList<>();
    private static volatile Runnable miniBarCallback;
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile String lastStartError = "";
    private static volatile boolean suppressAutoIntercept = false;

    public static void setUiRefreshCallback(Runnable r) {
        miniBarCallback = r;
    }

    public static void notifyMiniBar() {
        final Runnable r = miniBarCallback;
        if (r != null) mainHandler.post(r);
    }

    /**
     * Called by MusicPlaybackService.playQueue(...) so whenever the user is hosting a Party,
     * tapping any local song in iPlay's Music tab immediately plays & syncs it to all 20 speakers
     * with ZERO double audio!
     */
    public static boolean tryInterceptQueue(
            Context ctx,
            List<String> uris,
            List<String> titles,
            List<String> artists,
            List<Long> albumIds,
            int startIndex,
            int resumePosMs,
            boolean autoPlay) {
        PartySyncController pc = instance;
        if (suppressAutoIntercept) return false;
        if (uris == null || uris.isEmpty()) return false;
        int safeIdx = Math.max(0, Math.min(startIndex, uris.size() - 1));
        String selUri = uris.get(safeIdx);
        // Disconnect speaker-receiver mode cleanly when user chooses their own song
        if (pc != null && pc.isReceiving()) {
            pc.disconnectReceivingQuietly();
        }
        // Let live HTTP radio/streams continue playing through MusicPlaybackService
        if (selUri == null || selUri.isEmpty()
                || selUri.startsWith("http://") || selUri.startsWith("https://")) {
            return false;
        }
        // If user enabled "Auto-Sync When Music Plays" in Settings, automatically start hosting!
        if (pc == null || !pc.isHosting()) {
            try {
                boolean autoStart = new com.buddyapps.iplay.SettingsStore(ctx).isMusicShareAutoStart();
                if (autoStart && (pc == null || !pc.isReceiving())) {
                    pc = get(ctx);
                    if (!pc.startHosting()) return false;
                } else {
                    return false;
                }
            } catch (Throwable ignored) {
                return false;
            }
        }
        List<VideoItem> items = new ArrayList<>();
        for (int i = 0; i < uris.size(); i++) {
            String u = uris.get(i);
            if (u == null || u.isEmpty()) continue;
            VideoItem vi = new VideoItem();
            vi.isAudio = true;
            vi.uriString = u;
            vi.title = (titles != null && i < titles.size() && titles.get(i) != null) ? titles.get(i) : "Music";
            vi.displayName = vi.title;
            vi.artist = (artists != null && i < artists.size() && artists.get(i) != null) ? artists.get(i) : "iPlay Music";
            vi.albumId = (albumIds != null && i < albumIds.size() && albumIds.get(i) != null) ? albumIds.get(i) : 0L;
            for (VideoItem lib : cachedLibrarySongs) {
                if (u.equals(lib.uriString)) {
                    vi.durationMs = lib.durationMs;
                    vi.album = lib.album;
                    if (vi.albumId == 0L) vi.albumId = lib.albumId;
                    break;
                }
            }
            items.add(vi);
        }
        if (items.isEmpty()) return false;
        try {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc != null) svc.stopSelfCleanly(false);
        } catch (Throwable ignored) {}
        int mappedIdx = Math.max(0, Math.min(safeIdx, items.size() - 1));
        pc.player.setQueue(items, mappedIdx, Math.max(0L, resumePosMs), autoPlay);
        final int cnt = pc.getConnectedCount();
        final Context app = ctx.getApplicationContext();
        mainHandler.post(() -> Toast.makeText(app,
                "Syncing to " + cnt + "/20 speakers", Toast.LENGTH_SHORT).show());
        notifyMiniBar();
        return true;
    }

    public static boolean hasLocalMusicInService() {
        try {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc == null || !svc.hasQueue()) return false;
            String cur = svc.getCurrentTrackUri();
            return cur != null && !cur.isEmpty() && !cur.startsWith("http://") && !cur.startsWith("https://");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void seedLibrarySongs(List<VideoItem> songs) {
        if (songs != null) {
            cachedLibrarySongs = new ArrayList<>(songs);
        }
    }

    public static List<VideoItem> getLibrarySongs() {
        return new ArrayList<>(cachedLibrarySongs);
    }

    public static boolean isSessionActive() {
        PartySyncController pc = instance;
        return pc != null && (pc.isHosting() || pc.isReceiving());
    }

    /** Stops any active Party Sync hosting or speaker-receiving session cleanly (e.g., when opening a video/file). */
    public static void stopIfActive() {
        PartySyncController pc = instance;
        if (pc != null) {
            try { pc.stopAllPartyModes(); } catch (Throwable ignored) {}
        }
    }

    /** Leaves Music Share but keeps the current song playing in iPlay's normal Music Player. */
    public static void stopPartyKeepLocalMusic() {
        PartySyncController pc = instance;
        if (pc != null) {
            try { pc.stopAllPartyModesWithHandoff(); } catch (Throwable ignored) {}
        }
    }

    /** Disconnects speaker-receiving mode if active so the user can open their own audio file. */
    public static void disconnectReceivingIfActive() {
        PartySyncController pc = instance;
        if (pc != null && pc.isReceiving()) {
            try { pc.disconnectReceivingQuietly(); } catch (Throwable ignored) {}
        }
    }

    public static PartySyncController get(Context ctx) {
        if (instance == null) {
            synchronized (PartySyncController.class) {
                if (instance == null) instance = new PartySyncController(ctx.getApplicationContext());
            }
        }
        return instance;
    }

    public abstract static class Callbacks {
        public void onHostStateChanged(boolean hosting) {}
        public void onPeersChanged(List<PartyServer.PeerInfo> peers) {}
        public void onClientStateChanged() {}
        public void onDiscoveredHosts(List<PartyClient.DiscoveredHost> hosts) {}
        public void onClientTrackChanged() {}
        public void onMicChanged(boolean active) {}
        public void onMessage(String msg) {}
    }

    private final Context ctx;
    public final PartySyncEngine player;
    private PartyServer server;
    private PartyClient client;
    private final CopyOnWriteArrayList<Callbacks> callbacks = new CopyOnWriteArrayList<>();
    private volatile boolean hosting = false;
    private volatile boolean resumeLocalAfterDisconnect = false;
    private final CopyOnWriteArrayList<PartyClient.DiscoveredHost> latestHosts = new CopyOnWriteArrayList<>();

    private PartySyncController(Context ctx) {
        this.ctx = ctx;
        this.player = PartySyncEngine.get(ctx);
        this.player.addListener(new PartySyncEngine.Listener() {
            @Override public void onTrackChanged(VideoItem item) {}
            @Override public void onPlayStateChanged(boolean playing) {
                PartySyncService.updateNotification(PartySyncController.this.ctx);
            }
            @Override public void onQueueChanged() {}
            @Override public void onRepeatShuffleChanged() {}
            @Override public void onMicChanged(boolean active) {
                for (Callbacks c : callbacks) c.onMicChanged(active);
                PartySyncService.updateNotification(PartySyncController.this.ctx);
            }
        });
    }

    public void register(Callbacks cb) {
        if (cb != null && !callbacks.contains(cb)) callbacks.add(cb);
    }

    public void unregister(Callbacks cb) { callbacks.remove(cb); }

    public PartyServer serverRef() { return server; }
    public boolean isHosting() { return hosting && server != null && server.isRunning(); }
    public String getLastStartError() { return lastStartError; }
    public int getConnectedCount() { return server != null ? server.getPeerCount() : 0; }
    public List<PartyClient.DiscoveredHost> getLatestHosts() { return new ArrayList<>(latestHosts); }

    public void updateHostName(String name) {
        ctx.getSharedPreferences("iplay_sync_prefs", Context.MODE_PRIVATE).edit().putString("device_name", name).apply();
        if (server != null) server.setHostName(name);
    }

    public boolean startHosting() {
        if (isHosting()) return true;
        if (server == null) {
            server = new PartyServer(ctx, new PartyServer.Listener() {
                @Override public void onPeersChanged(List<PartyServer.PeerInfo> peers) {
                    for (Callbacks c : callbacks) c.onPeersChanged(peers);
                    PartySyncService.updateNotification(PartySyncController.this.ctx);
                }
                @Override public void onPeerMessage(int peerId, JSONObject msg) {}
                @Override public void onServerLog(String msg) {}
            });
        }
        boolean ok = server.start();
        if (ok) {
            lastStartError = "";
            if (client != null) client.disconnect();
            hosting = true;
            player.attachPartyServer(server);
            adoptCurrentMusicPlaybackIfNeeded();
            PartySyncService.updateNotification(ctx);
        } else {
            hosting = false;
            lastStartError = server.getLastError() != null && !server.getLastError().isEmpty()
                    ? server.getLastError() : "Could not start hosting. Check Wi-Fi or Hotspot.";
            for (Callbacks c : callbacks) c.onMessage(lastStartError);
        }
        for (Callbacks c : callbacks) c.onHostStateChanged(isHosting());
        notifyMiniBar();
        return ok;
    }

    /** If iPlay's MusicPlaybackService is currently playing, hand off its queue & timestamp to PartySyncEngine cleanly. */
    private void adoptCurrentMusicPlaybackIfNeeded() {
        try {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc != null && svc.hasQueue()) {
                List<String> uris = svc.getQueueUris();
                List<String> titles = svc.getQueueTitles();
                List<String> artists = svc.getQueueArtists();
                if (uris != null && !uris.isEmpty()) {
                    List<VideoItem> items = new ArrayList<>();
                    for (int i = 0; i < uris.size(); i++) {
                        String u = uris.get(i);
                        if (u == null || u.isEmpty()) continue;
                        VideoItem vi = new VideoItem();
                        vi.isAudio = true;
                        vi.uriString = u;
                        vi.title = (titles != null && i < titles.size() && titles.get(i) != null) ? titles.get(i) : "Music";
                        vi.displayName = vi.title;
                        vi.artist = (artists != null && i < artists.size() && artists.get(i) != null) ? artists.get(i) : "iPlay Music";
                        // Match duration from cached library if available
                        for (VideoItem lib : cachedLibrarySongs) {
                            if (u.equals(lib.uriString)) {
                                vi.durationMs = lib.durationMs;
                                vi.album = lib.album;
                                vi.albumId = lib.albumId;
                                break;
                            }
                        }
                        items.add(vi);
                    }
                    if (!items.isEmpty()) {
                        int idx = Math.max(0, Math.min(svc.getCurrentIndex(), items.size() - 1));
                        long pos = Math.max(0L, svc.getCurrentPosition());
                        long svcDur = Math.max(0L, svc.getDuration());
                        if (items.get(idx).durationMs <= 0 && svcDur > 0) {
                            items.get(idx).durationMs = svcDur;
                        }
                        boolean wasPlaying = svc.isPlaying();
                        String curUri = items.get(idx).uriString;
                        // Avoid handing off live HTTP radio streams to local MediaCodec decoder
                        if (curUri != null && !curUri.startsWith("http://") && !curUri.startsWith("https://")) {
                            svc.stopSelfCleanly(false);
                            player.setQueue(items, idx, pos, wasPlaying);
                            return;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        if (!player.hasTrack() && !cachedLibrarySongs.isEmpty()) {
            player.setQueue(cachedLibrarySongs, 0, 0L, false);
        }
    }

    /** Stops hosting and seamlessly resumes the same song in iPlay's normal Music Player. */
    public void stopHosting() {
        stopHosting(true);
    }

    public void stopHosting(boolean handoffToLocalMusic) {
        final boolean wasHosting = isHosting();
        final boolean shouldHandoff = handoffToLocalMusic && wasHosting && player.hasTrack();
        final boolean wasPlaying = shouldHandoff && player.isPlaying();
        final int handoffPosMs = shouldHandoff
                ? (int) Math.max(0L, Math.min(player.getPositionMs(), Integer.MAX_VALUE)) : 0;
        player.stopMic();
        player.stopAll();
        hosting = false;
        if (server != null) server.stop();
        player.detachPartyServer();
        if (shouldHandoff) handoffToLocalMusic(wasPlaying, handoffPosMs);
        for (Callbacks c : callbacks) c.onPeersChanged(new ArrayList<PartyServer.PeerInfo>());
        for (Callbacks c : callbacks) c.onHostStateChanged(false);
        PartySyncService.updateNotification(ctx);
        notifyMiniBar();
    }

    /**
     * When the user removes a song from Music Share / stops hosting, hand the queue and exact
     * position back to iPlay's MusicPlaybackService so the normal music player keeps working.
     */
    private void handoffToLocalMusic(boolean wasPlaying, int posMs) {
        try {
            List<VideoItem> q;
            int idx;
            synchronized (player.queue) {
                q = new ArrayList<>(player.queue);
                idx = player.index;
            }
            if (q.isEmpty() || idx < 0 || idx >= q.size()) return;
            VideoItem cur = q.get(idx);
            if (cur == null || cur.uriString == null || cur.uriString.isEmpty()
                    || cur.uriString.startsWith("http://") || cur.uriString.startsWith("https://")) return;
            List<String> uris = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            List<String> artists = new ArrayList<>();
            List<Boolean> flags = new ArrayList<>();
            List<Long> albumIds = new ArrayList<>();
            for (VideoItem v : q) {
                if (v == null || v.uriString == null || v.uriString.isEmpty()) continue;
                uris.add(v.uriString);
                titles.add(v.title != null && !v.title.isEmpty() ? v.title : (v.displayName != null ? v.displayName : "Music"));
                artists.add(v.artist != null ? v.artist : "iPlay Music");
                flags.add(Boolean.TRUE);
                albumIds.add(v.albumId);
            }
            if (uris.isEmpty()) return;
            int safeIdx = Math.max(0, Math.min(idx, uris.size() - 1));
            suppressAutoIntercept = true;
            try {
                MusicPlaybackService.playQueue(ctx, uris, titles, artists, flags, albumIds, null,
                        safeIdx, 1f, posMs, wasPlaying);
            } finally {
                suppressAutoIntercept = false;
            }
        } catch (Throwable ignored) {}
    }

    public PartyClient ensureClient() {
        if (client == null) {
            client = new PartyClient(ctx, new PartyClient.Listener() {
                @Override public void onDiscoveryChanged(List<PartyClient.DiscoveredHost> hosts) {
                    latestHosts.clear();
                    latestHosts.addAll(hosts);
                    for (Callbacks c : callbacks) c.onDiscoveredHosts(hosts);
                }
                @Override public void onConnectionChanged() {
                    for (Callbacks c : callbacks) c.onClientStateChanged();
                    PartySyncService.updateNotification(PartySyncController.this.ctx);
                }
                @Override public void onTrackInfoChanged() {
                    for (Callbacks c : callbacks) c.onClientTrackChanged();
                }
                @Override public void onToast(String msg) {
                    for (Callbacks c : callbacks) c.onMessage(msg);
                }
            });
        }
        client.startDiscovery();
        return client;
    }

    public PartyClient getClient() { return client; }
    public boolean isReceiving() { return client != null && client.isConnected(); }

    public void connectTo(String ip, int port) {
        PartyClient c = ensureClient();
        if (isHosting()) stopHosting(false);
        try {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            resumeLocalAfterDisconnect = svc != null && svc.hasQueue() && svc.isPlaying();
            if (resumeLocalAfterDisconnect) svc.togglePlayPause();
        } catch (Throwable ignored) {}
        if (player.isPlaying()) player.pause();
        c.connectTo(ip, port);
    }

    /** Explicit user disconnect from speaker mode: resumes local music if it was playing before. */
    public void disconnectReceiving() {
        disconnectReceiving(true);
    }

    /** Programmatic disconnect when the user chooses another song/video; never starts local playback. */
    public void disconnectReceivingQuietly() {
        disconnectReceiving(false);
    }

    private void disconnectReceiving(boolean handoffToLocalMusic) {
        if (handoffToLocalMusic && resumeLocalAfterDisconnect) {
            resumeLocalAfterDisconnect = false;
            try {
                MusicPlaybackService svc = MusicPlaybackService.getInstance();
                if (svc != null && svc.hasQueue() && !svc.isPlaying()) svc.togglePlayPause();
            } catch (Throwable ignored) {}
        }
        if (client != null) {
            client.disconnect();
            for (Callbacks c : callbacks) c.onClientStateChanged();
        }
        PartySyncService.updateNotification(ctx);
        notifyMiniBar();
    }

    public void stopAllPartyModes() {
        if (isHosting()) stopHosting(false);
        disconnectReceivingQuietly();
    }

    /** Leaves all Party Sync modes while restoring normal local music playback. */
    public void stopAllPartyModesWithHandoff() {
        if (isHosting()) stopHosting(true);
        else disconnectReceiving(true);
    }

    public void setPeerVolume(int id, int vol, boolean muted) {
        if (server != null) server.setPeerVolume(id, vol, muted);
    }

    public void disconnectPeer(int id) {
        if (server != null) server.disconnectPeer(id);
    }

    public static void openHotspotSettings(Activity act) {
        try { act.startActivity(new Intent("android.settings.HOTSPOT_SETTINGS")); return; } catch (Exception ignored) {}
        try { act.startActivity(new Intent("android.settings.TETHER_SETTINGS")); return; } catch (Exception ignored) {}
        try { act.startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (Exception ignored) {}
    }

    public static void openWifiSettings(Activity act) {
        try { act.startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (Exception ignored) {}
    }

    public boolean needsKeepAlive() {
        return isHosting() || player.isPlaying() || isReceiving();
    }
}
