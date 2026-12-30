package com.buddyapps.iplay.sync;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.PlaybackParams;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.DataInputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.LinkedBlockingQueue;

public class PartyClient {
    public static final int DISCONNECTED = 0;
    public static final int CONNECTING = 1;
    public static final int CONNECTED = 2;

    public static class DiscoveredHost {
        public String name;
        public String ip;
        public int port;
        public int clients;
        public int maxClients = Protocol.MAX_CLIENTS;
        public long lastSeen;
    }

    public interface Listener {
        void onDiscoveryChanged(List<DiscoveredHost> hosts);
        void onConnectionChanged();
        void onTrackInfoChanged();
        void onToast(String msg);
    }

    private final Context ctx;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile int state = DISCONNECTED;
    public String connectedHostIp = "";
    public String hostName = "";
    public String title = "";
    public String artist = "";
    public String album = "";
    public long durationMs = 0;
    public volatile boolean playing = false;
    public volatile boolean micDucking = false;

    private int localUserVol = 100;
    private int hostVol = 85;
    private boolean hostMuted = false;

    public volatile double syncErrorMs = 0;
    public volatile int bufferedPackets = 0;
    public volatile boolean locked = false;

    private Socket socket;
    private final Object sendLock = new Object();
    private volatile int connGen = 0;
    private final Object lifeLock = new Object();
    private final Object trackLock = new Object();
    private volatile boolean autoReconnect = true;
    private String lastConnectIp = "";
    private int lastConnectPort = Protocol.TCP_PORT;
    private int reconnectAttempts = 0;

    private volatile AudioTrack musicTrack;
    private AudioTrack micTrack;
    private volatile long pausedPtsFrame = -1;
    private volatile long trackStartPtsFrame = -1;
    private volatile long trackArrivalLocalMs = 0;
    private final Object packetLock = new Object();
    private final TreeMap<Long, Protocol.AudioMsg> packetMap = new TreeMap<>();
    private final LinkedBlockingQueue<short[]> micQueue = new LinkedBlockingQueue<>(40);
    private volatile int currentToken = 0;
    private volatile long nextWritePts = -1;
    private long estNextWritePts = 0, estWrittenFrames = 0, estHeadBase = 0;
    private long anchorPts = 0;
    private long lastSyncHostPts = 0;
    private long lastSyncHostTime = 0;
    private volatile boolean lastSyncPlaying = false;
    private volatile long clockOffsetMs = 0;
    private final List<long[]> rttSamples = new ArrayList<>();
    private long lastMicAt = 0;
    private volatile long lastHardJumpAt = 0;

    private DatagramSocket udpSocket;
    private Thread udpRecvThread, probeSendThread;
    private WifiManager.MulticastLock multicastLock;
    private WifiManager.WifiLock rxWifiLock;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private android.content.BroadcastReceiver volReceiver;
    private volatile boolean volReceiverRegistered = false;
    private volatile long lastHostVolAppliedMs = 0L;
    private final Map<String, DiscoveredHost> discovered = new HashMap<>();
    private final Object discLock = new Object();
    private volatile boolean discoveryRunning = false;
    private long lastDiscoveryNotify = 0;

    public PartyClient(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
    }

    public int getState() { return state; }
    public boolean isConnected() { return state == CONNECTED; }

    public void startDiscovery() {
        if (discoveryRunning) return;
        try {
            WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                multicastLock = wm.createMulticastLock("iplay_sync_rx");
                multicastLock.setReferenceCounted(false);
                multicastLock.acquire();
            }
            try {
                udpSocket = new DatagramSocket(null);
                udpSocket.setReuseAddress(true);
                udpSocket.setBroadcast(true);
                udpSocket.bind(new InetSocketAddress(Protocol.UDP_PORT));
            } catch (Exception busyEx) {
                // Port 45872 busy (e.g. SyncBeat running or local host on same phone):
                // bind ephemeral UDP port — host probeLoop replies directly to our source port!
                if (udpSocket != null) try { udpSocket.close(); } catch (Exception ignored) {}
                udpSocket = new DatagramSocket(0);
                udpSocket.setBroadcast(true);
            }
            discoveryRunning = true;

            udpRecvThread = new Thread(() -> {
                byte[] buf = new byte[2048];
                while (discoveryRunning) {
                    try {
                        DatagramPacket dp = new DatagramPacket(buf, buf.length);
                        udpSocket.receive(dp);
                        String s = new String(dp.getData(), 0, dp.getLength(), StandardCharsets.UTF_8);
                        if (s.startsWith("SB20|")) {
                            String[] parts = s.split("\\|");
                            if (parts.length >= 5) {
                                String name = parts[2];
                                int port = Integer.parseInt(parts[1]);
                                int cnt = Integer.parseInt(parts[3]);
                                int max = Integer.parseInt(parts[4]);
                                String ip = dp.getAddress().getHostAddress();
                                synchronized (discLock) {
                                    DiscoveredHost h = discovered.get(ip);
                                    if (h == null) { h = new DiscoveredHost(); h.ip = ip; discovered.put(ip, h); }
                                    h.name = name;
                                    h.port = port;
                                    h.clients = cnt;
                                    h.maxClients = max;
                                    h.lastSeen = System.currentTimeMillis();
                                }
                                notifyDiscovery(false);
                            }
                        }
                    } catch (Exception e) {
                        if (!discoveryRunning) break;
                    }
                }
            }, "iPlaySync-UdpRx");
            udpRecvThread.start();

            probeSendThread = new Thread(() -> {
                while (discoveryRunning) {
                    try {
                        if (state != CONNECTED) sendProbe();
                        long now = System.currentTimeMillis();
                        synchronized (discLock) {
                            Iterator<Map.Entry<String, DiscoveredHost>> it = discovered.entrySet().iterator();
                            while (it.hasNext()) {
                                if (now - it.next().getValue().lastSeen > 6500) it.remove();
                            }
                        }
                        notifyDiscovery(true);
                    } catch (Exception ignored) {}
                    try { Thread.sleep(2200); } catch (InterruptedException e) { break; }
                }
            }, "iPlaySync-ProbeTx");
            probeSendThread.start();

            new Thread(this::sendProbe).start();
        } catch (Exception e) {
            stopDiscovery();
        }
    }

    private void sendProbe() {
        try {
            if (udpSocket == null) return;
            byte[] data = "SB20_PROBE".getBytes(StandardCharsets.UTF_8);
            for (InetAddress target : NetUtil.getBroadcastTargets(ctx)) {
                try { udpSocket.send(new DatagramPacket(data, data.length, target, Protocol.UDP_PORT)); } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    public void stopDiscovery() {
        discoveryRunning = false;
        try { if (udpSocket != null) udpSocket.close(); } catch (Exception ignored) {}
        if (multicastLock != null) { try { multicastLock.release(); } catch (Exception ignored) {} multicastLock = null; }
    }

    public void refreshDiscoveryNow() {
        new Thread(this::sendProbe).start();
    }

    private void notifyDiscovery(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastDiscoveryNotify < 800) return;
        lastDiscoveryNotify = now;
        mainHandler.post(() -> {
            if (listener == null) return;
            List<DiscoveredHost> list;
            synchronized (discLock) { list = new ArrayList<>(discovered.values()); }
            Collections.sort(list, (a, b) -> a.name.compareToIgnoreCase(b.name));
            listener.onDiscoveryChanged(list);
        });
    }

    public void connectTo(String ip, int port) {
        connectInternal(ip, port, false);
    }

    private void connectInternal(final String ip, final int port, boolean isRetry) {
        final int myGen;
        synchronized (lifeLock) {
            disconnectInternalLocked();
            autoReconnect = true;
            lastConnectIp = ip;
            lastConnectPort = port;
            if (!isRetry) reconnectAttempts = 0;
            myGen = connGen;
            state = CONNECTING;
            connectedHostIp = ip;
        }
        notifyConn();

        new Thread(() -> {
            Socket mySocket = null;
            try {
                Socket s = new Socket();
                s.setTcpNoDelay(true);
                s.setKeepAlive(true);
                NetUtil.bindSocketToWifi(ctx, s, ip);
                s.connect(new InetSocketAddress(ip, port), 6000);
                if (connGen != myGen) { try { s.close(); } catch (Exception ignored) {} return; }
                mySocket = s;
                synchronized (lifeLock) {
                    if (connGen != myGen) { try { s.close(); } catch (Exception ignored) {} return; }
                    socket = s;
                }
                DataInputStream myDis = new DataInputStream(s.getInputStream());
                sendJsonOn(s, new JSONObject().put("t", "hello").put("name", NetUtil.getDeviceName(ctx)));
                sendJsonOn(s, new JSONObject().put("t", "ping").put("c", System.currentTimeMillis()));

                new Thread(() -> audioLoop(myGen), "iPlaySync-RxAudio").start();

                final Socket pingSock = s;
                new Thread(() -> {
                    int fast = 0;
                    while (connGen == myGen) {
                        try {
                            sendJsonOn(pingSock, new JSONObject().put("t", "ping").put("c", System.currentTimeMillis()));
                            Thread.sleep(fast++ < 5 ? 180 : 750);
                        } catch (Exception e) { break; }
                    }
                }, "iPlaySync-Ping").start();

                while (connGen == myGen) {
                    Protocol.Frame f = Protocol.readFrame(myDis);
                    if (f == null || connGen != myGen) break;
                    handleFrame(f);
                }
            } catch (Exception ignored) {
            } finally {
                try { if (mySocket != null) mySocket.close(); } catch (Exception ignored) {}
                boolean shouldToast = false;
                synchronized (lifeLock) {
                    if (connGen == myGen) {
                        boolean wasConnected = (state == CONNECTED);
                        boolean failedInitial = (state == CONNECTING) && autoReconnect;
                        disconnectInternalLocked();
                        if (autoReconnect && wasConnected && reconnectAttempts < 4 && !lastConnectIp.isEmpty()) {
                            final int attempt = ++reconnectAttempts;
                            final int delay = 1500 * attempt;
                            final int afterGen = connGen;
                            mainHandler.postDelayed(() -> {
                                synchronized (lifeLock) {
                                    if (autoReconnect && connGen == afterGen && state == DISCONNECTED) {
                                        connectInternal(lastConnectIp, lastConnectPort, true);
                                    }
                                }
                            }, delay);
                        } else if (failedInitial) {
                            shouldToast = true;
                        }
                    }
                }
                if (shouldToast) notifyToast("Could not connect to " + ip + ". Check same Wi-Fi/hotspot and IP.");
            }
        }, "iPlaySync-RxConn").start();
    }

    public void disconnect() {
        synchronized (lifeLock) {
            autoReconnect = false;
            disconnectInternalLocked();
        }
    }

    private void disconnectInternalLocked() {
        connGen++;
        playing = false;
        micDucking = false;
        micQueue.clear();
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        socket = null;
        pausedPtsFrame = -1;
        trackStartPtsFrame = -1;
        synchronized (packetLock) {
            packetMap.clear();
            currentToken = 0;
        }
        bufferedPackets = 0;
        nextWritePts = -1;
        state = DISCONNECTED;
        locked = false;
        try { if (rxWifiLock != null && rxWifiLock.isHeld()) rxWifiLock.release(); } catch (Throwable ignored) {}
        try {
            if (volReceiverRegistered && volReceiver != null) {
                ctx.unregisterReceiver(volReceiver);
                volReceiverRegistered = false;
            }
        } catch (Throwable ignored) {}
        try {
            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= 26 && focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
            }
        } catch (Throwable ignored) {}
        notifyConn();
    }

    private void sendJson(JSONObject o) { sendJsonOn(socket, o); }

    private void sendJsonOn(Socket s, JSONObject o) {
        try {
            byte[] frame = Protocol.jsonFrame(o);
            synchronized (sendLock) {
                if (s != null && s.isConnected() && !s.isClosed()) {
                    s.getOutputStream().write(frame);
                    s.getOutputStream().flush();
                }
            }
        } catch (Exception ignored) {}
    }

    private void handleFrame(Protocol.Frame f) {
        if (f.type == Protocol.T_JSON) {
            try {
                JSONObject o = new JSONObject(new String(f.data, StandardCharsets.UTF_8));
                String t = o.optString("t", "");
                switch (t) {
                    case "welcome":
                        reconnectAttempts = 0;
                        hostName = o.optString("host", "Host");
                        state = CONNECTED;
                        synchronized (packetLock) {
                            currentToken = 0;
                            packetMap.clear();
                            nextWritePts = -1;
                        }
                        JSONObject st = o.optJSONObject("state");
                        if (st != null) applyTrackJson(st);
                        notifyConn();
                        break;
                    case "track":
                        applyTrackJson(o);
                        notifyTrack();
                        break;
                    case "playstate": {
                        if (state != CONNECTED) { state = CONNECTED; hostName = o.optString("host", hostName); }
                        boolean p = o.optBoolean("playing", true);
                        int tk = o.optInt("token", currentToken);
                        if (tk != currentToken) {
                            synchronized (packetLock) {
                                currentToken = tk;
                                packetMap.clear();
                                nextWritePts = -1;
                            }
                        }
                        boolean wasPlaying = playing;
                        playing = p;
                        if (!p) {
                            if (o.has("ptsFrame")) pausedPtsFrame = o.optLong("ptsFrame", -1);
                            syncErrorMs = 0;
                            locked = false;
                        } else {
                            pausedPtsFrame = -1;
                            if (!wasPlaying && o.has("ptsFrame") && nextWritePts >= 0) {
                                long hp = o.optLong("ptsFrame", -1);
                                if (hp >= 0 && Math.abs(nextWritePts - hp) > 88200) nextWritePts = hp;
                            }
                        }
                        if (o.has("title")) title = o.optString("title", title);
                        if (o.has("artist")) artist = o.optString("artist", artist);
                        notifyTrack();
                        break;
                    }
                    case "setvol": {
                        int hv = Math.max(0, Math.min(100, o.optInt("vol", hostVol)));
                        hostVol = hv;
                        hostMuted = o.optBoolean("muted", false);
                        if (!hostMuted) {
                            localUserVol = hv;
                            lastHostVolAppliedMs = System.currentTimeMillis();
                            applyDeviceStreamVolume(hv);
                        }
                        notifyTrack();
                        break;
                    }
                    case "pong":
                        updateClockOffset(o.optLong("c", 0), o.optLong("h", 0));
                        break;
                    case "sync":
                        lastSyncHostPts = o.optLong("hostPts", 0);
                        lastSyncHostTime = o.optLong("h", 0);
                        lastSyncPlaying = o.optBoolean("playing", false);
                        break;
                    case "mic_start":
                        lastMicAt = System.currentTimeMillis();
                        micDucking = true;
                        break;
                    case "mic_stop":
                        lastMicAt = 0;
                        micDucking = false;
                        break;
                    case "full":
                        autoReconnect = false;
                        notifyToast("Party host is full (20/20 devices connected)");
                        disconnect();
                        break;
                    case "bye":
                        autoReconnect = false;
                        notifyToast("Disconnected by host");
                        disconnect();
                        break;
                    default:
                        break;
                }
                if (state == CONNECTING) { state = CONNECTED; notifyConn(); }
            } catch (Exception ignored) {}
        } else if (f.type == Protocol.T_AUDIO) {
            Protocol.AudioMsg m = Protocol.parseAudio(f.data);
            if (m == null) return;
            synchronized (packetLock) {
                if (m.token < currentToken) return;
                if (m.token > currentToken) {
                    currentToken = m.token;
                    packetMap.clear();
                    nextWritePts = -1;
                }
                packetMap.put(m.ptsFrame, m);
                if (packetMap.size() > 480) {
                    Iterator<Long> it = packetMap.keySet().iterator();
                    int excess = packetMap.size() - 450;
                    for (int i = 0; i < excess && it.hasNext(); i++) { it.next(); it.remove(); }
                }
                bufferedPackets = packetMap.size();
            }
        } else if (f.type == Protocol.T_MIC) {
            if (f.data.length > 4) {
                int samples = (f.data.length - 4) / 2;
                short[] pcm = new short[samples];
                for (int i = 0; i < samples; i++) {
                    int lo = f.data[4 + i * 2] & 0xFF;
                    int hi = f.data[4 + i * 2 + 1] & 0xFF;
                    pcm[i] = (short) ((hi << 8) | lo);
                }
                if (micQueue.size() > 25) micQueue.poll();
                micQueue.offer(pcm);
                lastMicAt = System.currentTimeMillis();
                micDucking = true;
            }
        }
    }

    private void applyTrackJson(JSONObject o) {
        int tk = o.optInt("token", currentToken);
        if (tk != currentToken) {
            synchronized (packetLock) {
                currentToken = tk;
                packetMap.clear();
                nextWritePts = -1;
            }
        }
        title = o.optString("title", title);
        artist = o.optString("artist", artist);
        album = o.optString("album", album);
        durationMs = o.optLong("durationMs", durationMs);
        playing = o.optBoolean("playing", playing);
        if (o.has("ptsFrame")) {
            trackStartPtsFrame = o.optLong("ptsFrame", 0);
            trackArrivalLocalMs = System.currentTimeMillis();
            if (!playing) pausedPtsFrame = trackStartPtsFrame;
            else pausedPtsFrame = -1;
        }
        if (state == CONNECTED) notifyConn();
    }

    private void updateClockOffset(long c, long h) {
        if (c == 0) return;
        long now = System.currentTimeMillis();
        long rtt = now - c;
        long offset = h - (c + rtt / 2);
        synchronized (rttSamples) {
            rttSamples.add(new long[]{rtt, offset});
            if (rttSamples.size() > 6) rttSamples.remove(0);
            long bestRtt = Long.MAX_VALUE, bestOff = clockOffsetMs;
            for (long[] s : rttSamples) {
                if (s[0] < bestRtt) { bestRtt = s[0]; bestOff = s[1]; }
            }
            clockOffsetMs = bestOff;
        }
    }

    private float computeMusicVolume() {
        if (hostMuted) return 0f;
        // Two-way synced volume: keep software track at full when device STREAM_MUSIC matches target,
        // scaling cleanly so both host slider and client phone buttons control the real loudness smoothly.
        float v = Math.max(0f, Math.min(1f, hostVol / 100f));
        if (micDucking) v *= 0.14f;
        return v;
    }

    private void applyDeviceStreamVolume(int pct) {
        try {
            if (audioManager == null) audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            if (max <= 0) return;
            int target = Math.max(0, Math.min(max, Math.round((pct / 100f) * max)));
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
        } catch (Throwable ignored) {}
    }

    private int readDeviceStreamVolumePct() {
        try {
            if (audioManager == null) audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return localUserVol;
            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (max <= 0) return localUserVol;
            return Math.max(0, Math.min(100, Math.round((cur * 100f) / max)));
        } catch (Throwable ignored) {
            return localUserVol;
        }
    }

    public void setLocalVolumePercent(int v) {
        int clamped = Math.max(0, Math.min(100, v));
        localUserVol = clamped;
        hostVol = clamped;
        if (clamped > 0) hostMuted = false;
        lastHostVolAppliedMs = System.currentTimeMillis();
        applyDeviceStreamVolume(clamped);
        try {
            sendJson(new JSONObject().put("t", "myvol").put("vol", clamped).put("muted", clamped == 0));
        } catch (Exception ignored) {}
    }

    public int getLocalVolumePercent() { return localUserVol; }

    public long getEstimatedPositionMs() {
        if (!playing && pausedPtsFrame >= 0) return Math.max(0, (long) (pausedPtsFrame / 44.1));
        return Math.max(0, (long) (estimateCurrentPts() / 44.1));
    }

    private AudioTrack buildMusicTrack(int rate, int bufBytes, boolean ultraLow) {
        AudioTrack.Builder tb = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM);
        if (ultraLow && Build.VERSION.SDK_INT >= 26) {
            tb.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY);
        }
        AudioTrack t = tb.build();
        try { t.setPlaybackParams(new PlaybackParams().setSpeed(1.0f).setPitch(1.0f)); } catch (Exception ignored) {}
        return t;
    }

    private long estimateHostPtsNow() {
        if (lastSyncHostTime > 0) {
            long nowHostMs = System.currentTimeMillis() + clockOffsetMs;
            if (lastSyncPlaying) return lastSyncHostPts + (long) ((nowHostMs - lastSyncHostTime) * 44.1);
            return lastSyncHostPts;
        }
        if (trackStartPtsFrame >= 0 && trackArrivalLocalMs > 0 && playing) {
            long elapsed = System.currentTimeMillis() - trackArrivalLocalMs;
            return trackStartPtsFrame + (elapsed * 441L) / 10L;
        }
        if (trackStartPtsFrame >= 0) return trackStartPtsFrame;
        return -1;
    }

    private void audioLoop(final int myGen) {
        final int rate = Protocol.SAMPLE_RATE;
        int mode = 0; // 0 = Smooth (Zero Buffering), 1 = Balanced, 2 = Ultra-Low (20-40ms)
        try { mode = new com.buddyapps.iplay.SettingsStore(ctx).getMusicShareBufferMode(); } catch (Throwable ignored) {}
        final boolean ultraLow = false; // Standard media AudioTrack avoids HyperOS/Android crackle & silence bugs
        int minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        final int bufBytes = Math.max(minBuf * 3, rate * 2 * 2); // ~1.0s rock-solid smooth ring buffer
        final long TARGET_LATENCY_FRAMES = (mode == 2) ? 3528L : (mode == 1 ? 6174L : 11025L); // 80ms / 140ms / 250ms
        final long PREBUFFER_FRAMES = TARGET_LATENCY_FRAMES;
        final double HARD_JUMP_MS = (mode == 2) ? 450.0 : (mode == 1 ? 650.0 : 900.0);
        final long JUMP_COOLDOWN_MS = 3500L;
        final int MIN_PKTS = (mode == 2) ? 3 : (mode == 1 ? 5 : 6);
        final long MAX_WAIT_MS = (mode == 2) ? 450L : 950L;
        double filteredErrMs = 0.0;
        boolean hasErrFilter = false;

        AudioTrack localMusic = null;
        AudioTrack localMic = null;
        int playedToken = -1;
        int lastVolKey = -1;
        int lastSpeed100 = 100;
        boolean streamStarted = false;
        long writtenFrames = 0;
        long headAtReset = 0;
        short[] silence = new short[4096];

        try {
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO); } catch (Throwable ignored) {}
            while (connGen == myGen) {
                if (micDucking && System.currentTimeMillis() - lastMicAt > 850) {
                    micDucking = false;
                    lastMicAt = 0;
                }
                short[] mChunk = micQueue.poll();
                if (mChunk != null) {
                    if (localMic == null) {
                        int mBuf = AudioTrack.getMinBufferSize(22050, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                        localMic = new AudioTrack.Builder()
                                .setAudioAttributes(new AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                                .setAudioFormat(new AudioFormat.Builder()
                                        .setSampleRate(22050).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                                .setBufferSizeInBytes(Math.max(mBuf * 2, 22050 * 2))
                                .setTransferMode(AudioTrack.MODE_STREAM).build();
                        micTrack = localMic;
                    }
                    int off = 0;
                    while (off < mChunk.length) {
                        int w = localMic.write(mChunk, off, mChunk.length - off, AudioTrack.WRITE_NON_BLOCKING);
                        if (w <= 0) break;
                        off += w;
                    }
                    if (localMic.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) localMic.play();
                }

                if (localMusic == null || playedToken != currentToken) {
                    if (localMusic != null) {
                        try { localMusic.pause(); localMusic.flush(); localMusic.release(); } catch (Exception ignored) {}
                    }
                    playedToken = currentToken;
                    localMusic = buildMusicTrack(rate, bufBytes, ultraLow);
                    synchronized (trackLock) {
                        musicTrack = localMusic;
                        estNextWritePts = 0;
                        estWrittenFrames = 0;
                        estHeadBase = 0;
                    }
                    nextWritePts = -1;
                    writtenFrames = 0;
                    headAtReset = 0;
                    lastSpeed100 = 100;
                    streamStarted = false;
                    lastVolKey = -1;
                }

                float volNow = computeMusicVolume();
                int volKey = ((hostMuted ? 1 : 0) << 20) | (((int) (volNow * 1000)) & 0xFFFFF) | (micDucking ? (1 << 22) : 0);
                if (volKey != lastVolKey) {
                    try { localMusic.setVolume(volNow); } catch (Exception ignored) {}
                    lastVolKey = volKey;
                }

                if (!playing) {
                    if (streamStarted || localMusic.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                        try { localMusic.pause(); } catch (Exception ignored) {}
                        streamStarted = false;
                    }
                    locked = false;
                    syncErrorMs = 0;
                    Thread.sleep(25);
                    continue;
                }

                if (nextWritePts < 0) {
                    Long firstKey;
                    long lastEndPts = 0;
                    int totalPkts, contiguousFrames = 0;
                    synchronized (packetLock) {
                        firstKey = packetMap.isEmpty() ? null : packetMap.firstKey();
                        totalPkts = packetMap.size();
                        if (firstKey != null) {
                            lastEndPts = packetMap.lastKey() + 2048;
                            long expected = firstKey;
                            for (Protocol.AudioMsg m : packetMap.values()) {
                                if (m.ptsFrame > expected + 4096) break;
                                contiguousFrames += m.frames;
                                expected = Math.max(expected, m.ptsFrame + m.frames);
                            }
                        }
                    }
                    long waited = System.currentTimeMillis() - Math.max(trackArrivalLocalMs, 0);
                    if (firstKey != null && (contiguousFrames >= PREBUFFER_FRAMES || totalPkts >= MIN_PKTS || (trackArrivalLocalMs > 0 && waited > MAX_WAIT_MS))) {
                        long startAt = firstKey;
                        long estHostNowPts = estimateHostPtsNow();
                        if (estHostNowPts > firstKey && lastEndPts > estHostNowPts + TARGET_LATENCY_FRAMES) {
                            startAt = estHostNowPts + TARGET_LATENCY_FRAMES;
                        }
                        synchronized (packetLock) {
                            Iterator<Map.Entry<Long, Protocol.AudioMsg>> it = packetMap.entrySet().iterator();
                            while (it.hasNext()) {
                                Map.Entry<Long, Protocol.AudioMsg> en = it.next();
                                if (en.getKey() + en.getValue().frames <= startAt) it.remove();
                                else break;
                            }
                        }
                        nextWritePts = startAt;
                        try { localMusic.play(); } catch (Exception ignored) {}
                        headAtReset = localMusic.getPlaybackHeadPosition() & 0xFFFFFFFFL;
                        writtenFrames = 0;
                        synchronized (trackLock) {
                            estNextWritePts = nextWritePts;
                            estWrittenFrames = 0;
                            estHeadBase = headAtReset;
                        }
                        streamStarted = true;
                        lastHardJumpAt = System.currentTimeMillis();
                    } else {
                        Thread.sleep(15);
                        continue;
                    }
                }

                if (!streamStarted || localMusic.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                    try { localMusic.play(); } catch (Exception ignored) {}
                    streamStarted = true;
                }

                long nowMs = System.currentTimeMillis();
                long expectedHostPts = estimateHostPtsNow();
                if (nowMs - lastHardJumpAt > 450 && lastSyncHostTime > 0 && expectedHostPts > 0) {
                    long myPts = estimateCurrentPts();
                    double rawErrMs = (myPts - expectedHostPts) / 44.1;
                    // Exponentially smooth jitter spikes so Wi-Fi bursts never cause choppy speed wobble
                    if (!hasErrFilter) { filteredErrMs = rawErrMs; hasErrFilter = true; }
                    else { filteredErrMs = filteredErrMs * 0.65 + rawErrMs * 0.35; }
                    double errMs = filteredErrMs;
                    syncErrorMs = errMs;

                    if (Math.abs(rawErrMs) > HARD_JUMP_MS && nowMs - lastHardJumpAt > JUMP_COOLDOWN_MS) {
                        lastHardJumpAt = nowMs;
                        try { localMusic.pause(); localMusic.flush(); } catch (Exception ignored) {}
                        long jumpPts = expectedHostPts + TARGET_LATENCY_FRAMES;
                        nextWritePts = jumpPts;
                        try { localMusic.play(); } catch (Exception ignored) {}
                        headAtReset = localMusic.getPlaybackHeadPosition() & 0xFFFFFFFFL;
                        writtenFrames = 0;
                        synchronized (trackLock) {
                            estNextWritePts = nextWritePts;
                            estWrittenFrames = 0;
                            estHeadBase = headAtReset;
                        }
                        streamStarted = true;
                        lastSpeed100 = 100;
                        hasErrFilter = false;
                        try { localMusic.setPlaybackParams(new PlaybackParams().setSpeed(1.0f).setPitch(1.0f)); } catch (Exception ignored) {}
                        synchronized (packetLock) {
                            Iterator<Long> it = packetMap.keySet().iterator();
                            while (it.hasNext()) {
                                Long k = it.next();
                                if (k + 2048 <= jumpPts) it.remove(); else break;
                            }
                        }
                        Thread.sleep(4);
                        continue;
                    } else {
                        // Ultra-gentle inaudible speed lock (NO fast/chipmunk distortion!)
                        int speed100;
                        if (errMs > 120) speed100 = 98;
                        else if (errMs > 45) speed100 = 99;
                        else if (errMs < -120) speed100 = 102;
                        else if (errMs < -45) speed100 = 101;
                        else speed100 = 100;
                        if (speed100 != lastSpeed100) {
                            try {
                                localMusic.setPlaybackParams(new PlaybackParams().setSpeed(speed100 / 100f).setPitch(1.0f));
                            } catch (Exception ignored) {}
                            lastSpeed100 = speed100;
                        }
                        locked = Math.abs(errMs) <= 120.0;
                    }
                }

                boolean wroteAny = false;
                int guard = 0;
                while (guard++ < 16) {
                    Protocol.AudioMsg m;
                    int mapSize;
                    synchronized (packetLock) {
                        while (!packetMap.isEmpty()) {
                            Protocol.AudioMsg first = packetMap.firstEntry().getValue();
                            if (first.ptsFrame + first.frames <= nextWritePts) packetMap.pollFirstEntry();
                            else break;
                        }
                        mapSize = packetMap.size();
                        m = packetMap.isEmpty() ? null : packetMap.firstEntry().getValue();
                    }
                    bufferedPackets = mapSize;
                    if (m == null) break;
                    long pStart = m.ptsFrame;

                    if (pStart > nextWritePts) {
                        long gap = pStart - nextWritePts;
                        if (gap > 8820) {
                            nextWritePts = pStart;
                        } else {
                            int toWriteFrames = (int) Math.min(gap, silence.length / 2);
                            int w = localMusic.write(silence, 0, toWriteFrames * 2, AudioTrack.WRITE_NON_BLOCKING);
                            if (w > 0) {
                                nextWritePts += (w / 2);
                                writtenFrames += (w / 2);
                                wroteAny = true;
                                continue;
                            } else break;
                        }
                    }

                    int skipFrames = (int) Math.max(0, nextWritePts - pStart);
                    int availFrames = m.frames - skipFrames;
                    if (availFrames <= 0) continue;

                    int w = localMusic.write(m.pcm, skipFrames * 2, availFrames * 2, AudioTrack.WRITE_NON_BLOCKING);
                    if (w > 0) {
                        nextWritePts += (w / 2);
                        writtenFrames += (w / 2);
                        wroteAny = true;
                        if (w < availFrames * 2) break;
                    } else break;
                }
                synchronized (trackLock) {
                    estNextWritePts = nextWritePts;
                    estWrittenFrames = writtenFrames;
                    estHeadBase = headAtReset;
                }

                Thread.sleep(wroteAny ? 5 : 10);
            }
        } catch (Exception ignored) {
        } finally {
            synchronized (trackLock) {
                if (musicTrack == localMusic) musicTrack = null;
                if (micTrack == localMic) micTrack = null;
            }
            try { if (localMusic != null) { localMusic.pause(); localMusic.flush(); localMusic.release(); } } catch (Exception ignored) {}
            try { if (localMic != null) { localMic.pause(); localMic.flush(); localMic.release(); } } catch (Exception ignored) {}
        }
    }

    private long estimateCurrentPts() {
        AudioTrack mt = musicTrack;
        if (mt == null) return anchorPts;
        synchronized (trackLock) {
            try {
                long head = mt.getPlaybackHeadPosition() & 0xFFFFFFFFL;
                long played = Math.max(0, head - estHeadBase);
                long unplayed = estWrittenFrames - played;
                if (unplayed < 0) unplayed = 0;
                long pts = estNextWritePts - unplayed;
                anchorPts = pts;
                return Math.max(0, pts);
            } catch (Exception e) {
                return anchorPts;
            }
        }
    }

    private void notifyConn() {
        try {
            if (state == CONNECTED) {
                if (audioManager == null) audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (audioManager != null) {
                    if (Build.VERSION.SDK_INT >= 26) {
                        if (focusRequest == null) {
                            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                                    .setAudioAttributes(new AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_MEDIA)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                                    .build();
                        }
                        audioManager.requestAudioFocus(focusRequest);
                    } else {
                        audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                    }
                }
                WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
                if (wm != null && rxWifiLock == null) {
                    rxWifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "iplay_sync_rx_wifi");
                    rxWifiLock.setReferenceCounted(false);
                }
                if (rxWifiLock != null && !rxWifiLock.isHeld()) rxWifiLock.acquire();
                if (!volReceiverRegistered) {
                    if (volReceiver == null) {
                        volReceiver = new android.content.BroadcastReceiver() {
                            @Override public void onReceive(Context c, android.content.Intent intent) {
                                if (state != CONNECTED || intent == null) return;
                                if (!"android.media.VOLUME_CHANGED_ACTION".equals(intent.getAction())) return;
                                if (System.currentTimeMillis() - lastHostVolAppliedMs < 350L) return;
                                int streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1);
                                if (streamType != AudioManager.STREAM_MUSIC) return;
                                int pct = readDeviceStreamVolumePct();
                                if (pct != localUserVol) {
                                    localUserVol = pct;
                                    hostVol = pct;
                                    if (pct > 0) hostMuted = false;
                                    try {
                                        sendJson(new JSONObject().put("t", "myvol").put("vol", pct).put("muted", pct == 0));
                                    } catch (Exception ignored) {}
                                    notifyTrack();
                                }
                            }
                        };
                    }
                    android.content.IntentFilter vf = new android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION");
                    if (Build.VERSION.SDK_INT >= 33) {
                        ctx.registerReceiver(volReceiver, vf, Context.RECEIVER_EXPORTED);
                    } else {
                        ctx.registerReceiver(volReceiver, vf);
                    }
                    volReceiverRegistered = true;
                }
                int devPct = readDeviceStreamVolumePct();
                localUserVol = devPct;
                hostVol = devPct;
                try {
                    sendJson(new JSONObject().put("t", "myvol").put("vol", devPct).put("muted", devPct == 0));
                } catch (Exception ignored) {}
            }
        } catch (Throwable ignored) {}
        PartySyncService.updateNotification(ctx);
        mainHandler.post(() -> { if (listener != null) listener.onConnectionChanged(); });
    }

    private void notifyTrack() {
        mainHandler.post(() -> { if (listener != null) listener.onTrackInfoChanged(); });
    }

    private void notifyToast(String s) {
        mainHandler.post(() -> { if (listener != null) listener.onToast(s); });
    }
}
