package com.buddyapps.iplay.sync;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class PartyServer {
    public static final int MAX_DEVICES = Protocol.MAX_CLIENTS; // 20 speakers max

    public static class PeerInfo {
        public int id;
        public String name;
        public String ip;
        public boolean web;
        public int volume;
        public boolean muted;
        public long connectedAt;
        public long droppedPackets;
        public long lastActive;
    }

    public interface Listener {
        void onPeersChanged(List<PeerInfo> peers);
        void onPeerMessage(int peerId, JSONObject msg);
        void onServerLog(String msg);
    }

    public interface StateBridge {
        JSONObject getPartyState();
        void onClientCommand(int peerId, JSONObject msg);
    }

    private static class Peer {
        int id;
        String name = "Speaker";
        String ip = "";
        boolean web;
        int volume = 85;
        boolean muted = false;
        long connectedAt = System.currentTimeMillis();
        long droppedPackets = 0;
        long lastActive = System.currentTimeMillis();
        Socket socket;
        OutputStream out;
        volatile boolean running = true;
        final ArrayBlockingQueue<byte[]> audioQ = new ArrayBlockingQueue<>(6); // tight low-latency cap (~278ms max)
        final LinkedBlockingQueue<byte[]> ctrlQ = new LinkedBlockingQueue<>(256);
        Thread writerThread;
        Thread readerThread;

        void close() {
            running = false;
            try { socket.close(); } catch (Exception ignored) {}
        }
    }

    private final Context ctx;
    private volatile String hostName;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, Peer> peers = new LinkedHashMap<>();
    private final Object peersLock = new Object();
    private int nextPeerId = 1;
    private final AtomicInteger micSeq = new AtomicInteger(1);

    private volatile boolean running = false;
    private volatile int activePort = Protocol.TCP_PORT;
    private volatile String lastError = "";
    private byte[] cachedLogoPng;
    private ServerSocket serverSocket;
    private DatagramSocket beaconSendSocket;
    private DatagramSocket probeRecvSocket;
    private WifiManager.MulticastLock multicastLock;
    private WifiManager.WifiLock wifiLock;
    private Thread acceptThread, beaconThread, probeThread;

    public StateBridge stateBridge;

    public PartyServer(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
        this.hostName = NetUtil.getDeviceName(ctx);
    }

    public boolean isRunning() { return running; }
    public int getActivePort() { return activePort; }
    public String getLastError() { return lastError; }

    public void setHostName(String n) {
        if (n != null && !n.trim().isEmpty()) this.hostName = n.trim();
    }

    public boolean start() {
        if (running) return true;
        try {
            WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                try {
                    multicastLock = wm.createMulticastLock("iplay_sync_host");
                    multicastLock.setReferenceCounted(false);
                    multicastLock.acquire();
                } catch (Exception ignored) {}
                try {
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "iplay_sync_host_wifi");
                    wifiLock.acquire();
                } catch (Exception ignored) {}
            }
            int[] candidates = {Protocol.TCP_PORT, Protocol.TCP_PORT + 2, Protocol.TCP_PORT + 4, Protocol.TCP_PORT + 6};
            java.net.BindException lastBind = null;
            ServerSocket bound = null;
            int boundPort = Protocol.TCP_PORT;
            for (int port : candidates) {
                ServerSocket ss = null;
                try {
                    ss = new ServerSocket();
                    ss.setReuseAddress(true);
                    ss.setReceiveBufferSize(256 * 1024);
                    ss.bind(new InetSocketAddress(port));
                    bound = ss;
                    boundPort = port;
                    break;
                } catch (java.net.BindException be) {
                    lastBind = be;
                    if (ss != null) try { ss.close(); } catch (Exception ignored) {}
                }
            }
            if (bound == null) {
                throw (lastBind != null ? lastBind : new IOException("No free TCP port"));
            }
            serverSocket = bound;
            activePort = boundPort;

            beaconSendSocket = new DatagramSocket();
            beaconSendSocket.setBroadcast(true);

            try {
                probeRecvSocket = new DatagramSocket(null);
                probeRecvSocket.setReuseAddress(true);
                probeRecvSocket.setBroadcast(true);
                probeRecvSocket.bind(new InetSocketAddress(Protocol.UDP_PORT));
            } catch (Exception e) {
                probeRecvSocket = null;
            }

            running = true;
            lastError = "";
            acceptThread = new Thread(this::acceptLoop, "iPlaySync-Accept");
            acceptThread.start();
            beaconThread = new Thread(this::beaconLoop, "iPlaySync-Beacon");
            beaconThread.start();
            if (probeRecvSocket != null) {
                probeThread = new Thread(this::probeLoop, "iPlaySync-Probe");
                probeThread.start();
            }
            notifyPeers();
            log("Hosting live on port " + activePort);
            return true;
        } catch (java.net.BindException be) {
            lastError = "Ports " + Protocol.TCP_PORT + "-" + (Protocol.TCP_PORT + 6) + " busy — try restarting phone or closing other music share apps.";
            stop();
            return false;
        } catch (Exception e) {
            lastError = "Could not start host: " + (e.getMessage() != null ? e.getMessage() : "check Wi-Fi/Hotspot");
            stop();
            return false;
        }
    }

    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        synchronized (peersLock) {
            for (Peer p : peers.values()) p.close();
            peers.clear();
        }
        try { if (beaconSendSocket != null) beaconSendSocket.close(); } catch (Exception ignored) {}
        try { if (probeRecvSocket != null) probeRecvSocket.close(); } catch (Exception ignored) {}
        if (multicastLock != null) { try { multicastLock.release(); } catch (Exception ignored) {} multicastLock = null; }
        if (wifiLock != null) { try { wifiLock.release(); } catch (Exception ignored) {} wifiLock = null; }
        notifyPeers();
    }

    public int getPeerCount() {
        synchronized (peersLock) { return peers.size(); }
    }

    public List<PeerInfo> getPeersSnapshot() {
        List<PeerInfo> out = new ArrayList<>();
        synchronized (peersLock) {
            for (Peer p : peers.values()) out.add(toInfo(p));
        }
        return out;
    }

    private PeerInfo toInfo(Peer p) {
        PeerInfo i = new PeerInfo();
        i.id = p.id;
        i.name = p.name;
        i.ip = p.ip;
        i.web = p.web;
        i.volume = p.volume;
        i.muted = p.muted;
        i.connectedAt = p.connectedAt;
        i.droppedPackets = p.droppedPackets;
        i.lastActive = p.lastActive;
        return i;
    }

    public void setPeerVolume(int peerId, int vol, boolean muted) {
        Peer p;
        synchronized (peersLock) { p = peers.get(peerId); }
        if (p != null) {
            p.volume = Math.max(0, Math.min(100, vol));
            p.muted = muted;
            try {
                JSONObject o = new JSONObject();
                o.put("t", "setvol");
                o.put("vol", p.muted ? 0 : p.volume);
                o.put("muted", p.muted);
                byte[] frame = p.web
                        ? Protocol.wsBinary(Protocol.T_JSON, o.toString().getBytes(StandardCharsets.UTF_8))
                        : Protocol.jsonFrame(o);
                p.ctrlQ.offer(frame);
            } catch (Exception ignored) {}
            notifyPeers();
        }
    }

    public void disconnectPeer(int peerId) {
        Peer p;
        synchronized (peersLock) { p = peers.remove(peerId); }
        if (p != null) {
            try {
                JSONObject o = new JSONObject();
                o.put("t", "bye");
                byte[] raw = p.web
                        ? Protocol.wsBinary(Protocol.T_JSON, o.toString().getBytes(StandardCharsets.UTF_8))
                        : Protocol.jsonFrame(o);
                synchronized (p) {
                    if (p.out != null) { p.out.write(raw); p.out.flush(); }
                }
            } catch (Exception ignored) {}
            p.close();
            notifyPeers();
        }
    }

    private static void offerFresh(ArrayBlockingQueue<byte[]> q, byte[] b, Peer p) {
        if (!q.offer(b)) {
            q.poll();
            q.offer(b);
            p.droppedPackets++;
        }
    }

    private void removePeer(Peer p) {
        boolean removed = false;
        synchronized (peersLock) {
            if (peers.get(p.id) == p) {
                peers.remove(p.id);
                removed = true;
            }
        }
        p.close();
        if (removed) notifyPeers();
    }

    private void notifyPeers() {
        mainHandler.post(() -> {
            if (listener != null) listener.onPeersChanged(getPeersSnapshot());
        });
    }

    private void log(String s) {
        mainHandler.post(() -> { if (listener != null) listener.onServerLog(s); });
    }

    private void acceptLoop() {
        while (running) {
            try {
                final Socket s = serverSocket.accept();
                s.setTcpNoDelay(true);
                s.setSendBufferSize(64 * 1024);
                s.setKeepAlive(true);
                s.setSoTimeout(10000);
                new Thread(() -> handleNewSocket(s), "iPlaySync-PeerSetup").start();
            } catch (IOException e) {
                if (!running) break;
            }
        }
    }

    private void handleNewSocket(Socket s) {
        try {
            BufferedInputStream bis = new BufferedInputStream(s.getInputStream(), 8192);
            bis.mark(16);
            int b0 = bis.read();
            if (b0 < 0) { s.close(); return; }
            bis.reset();
            if (b0 == 'G') handleHttpOrWebSocket(s, bis);
            else handleNativeClient(s, bis);
        } catch (Exception e) {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    private boolean tryAddPeer(Peer p) {
        synchronized (peersLock) {
            if (peers.size() >= MAX_DEVICES) return false;
            p.id = nextPeerId++;
            peers.put(p.id, p);
        }
        return true;
    }

    private void handleNativeClient(Socket s, BufferedInputStream bis) throws Exception {
        DataInputStream dis = new DataInputStream(bis);
        Protocol.Frame first = Protocol.readFrame(dis);
        if (first == null || first.type != Protocol.T_JSON) { s.close(); return; }
        JSONObject hello = new JSONObject(new String(first.data, StandardCharsets.UTF_8));
        if (!"hello".equals(hello.optString("t", ""))) { s.close(); return; }

        Peer p = new Peer();
        p.socket = s;
        p.out = s.getOutputStream();
        p.web = false;
        p.name = hello.optString("name", "Android Speaker");
        p.ip = s.getInetAddress().getHostAddress();

        if (!tryAddPeer(p)) {
            JSONObject full = new JSONObject();
            full.put("t", "full");
            full.put("max", MAX_DEVICES);
            s.getOutputStream().write(Protocol.jsonFrame(full));
            s.getOutputStream().flush();
            s.close();
            log("Rejected " + p.ip + " (20/20 limit reached)");
            return;
        }

        s.setSoTimeout(0);
        sendWelcome(p);
        startPeerLoops(p, dis, null);
        log("Connected (app): " + p.name);
    }

    private static String readHttpLine(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(128);
        while (bos.size() < 8192) {
            int c = in.read();
            if (c < 0) return bos.size() == 0 ? null : bos.toString("ISO-8859-1");
            if (c == '\n') {
                byte[] b = bos.toByteArray();
                int len = b.length;
                if (len > 0 && b[len - 1] == '\r') len--;
                return new String(b, 0, len, StandardCharsets.ISO_8859_1);
            }
            bos.write(c);
        }
        return bos.toString("ISO-8859-1");
    }

    private void handleHttpOrWebSocket(Socket s, BufferedInputStream bis) throws Exception {
        String line = readHttpLine(bis);
        if (line == null) { s.close(); return; }
        String path = "/";
        String[] parts = line.split(" ");
        if (parts.length >= 2) path = parts[1];

        Map<String, String> headers = new LinkedHashMap<>();
        String h;
        while ((h = readHttpLine(bis)) != null && !h.isEmpty()) {
            int colon = h.indexOf(':');
            if (colon > 0) headers.put(h.substring(0, colon).trim().toLowerCase(Locale.US), h.substring(colon + 1).trim());
        }

        if (path.startsWith("/ws") && "websocket".equalsIgnoreCase(headers.get("upgrade"))) {
            String key = headers.get("sec-websocket-key");
            String accept = Protocol.wsAccept(key == null ? "" : key);
            String resp = "HTTP/1.1 101 Switching Protocols\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n";
            s.getOutputStream().write(resp.getBytes(StandardCharsets.ISO_8859_1));
            s.getOutputStream().flush();

            Peer p = new Peer();
            p.socket = s;
            p.out = s.getOutputStream();
            p.web = true;
            p.name = "Browser Speaker";
            p.ip = s.getInetAddress().getHostAddress();

            if (!tryAddPeer(p)) {
                try {
                    byte[] f = Protocol.wsBinary(Protocol.T_JSON, "{\"t\":\"full\",\"max\":20}".getBytes(StandardCharsets.UTF_8));
                    s.getOutputStream().write(f);
                    s.getOutputStream().flush();
                } catch (Exception ignored) {}
                Thread.sleep(100);
                p.close();
                log("Rejected browser " + p.ip + " (20/20 limit)");
                return;
            }
            s.setSoTimeout(0);
            sendWelcome(p);
            startPeerLoops(p, null, bis);
            log("Connected (browser): " + p.ip);
            return;
        }

        if (path.startsWith("/logo.png") || path.startsWith("/favicon.ico")) {
            byte[] logo = getLogoPng();
            if (logo != null && logo.length > 0) {
                String hdr = "HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: " + logo.length
                        + "\r\nCache-Control: public, max-age=86400\r\nConnection: close\r\n\r\n";
                s.getOutputStream().write(hdr.getBytes(StandardCharsets.ISO_8859_1));
                s.getOutputStream().write(logo);
                s.getOutputStream().flush();
            } else {
                String hdr = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                s.getOutputStream().write(hdr.getBytes(StandardCharsets.ISO_8859_1));
                s.getOutputStream().flush();
            }
            s.close();
            return;
        }

        byte[] html = WebPage.HTML.getBytes(StandardCharsets.UTF_8);
        String hdr = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + html.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n";
        s.getOutputStream().write(hdr.getBytes(StandardCharsets.ISO_8859_1));
        s.getOutputStream().write(html);
        s.getOutputStream().flush();
        s.close();
    }

    private void startPeerLoops(final Peer p, final DataInputStream nativeDis, final InputStream wsIn) {
        p.writerThread = new Thread(() -> {
            try {
                while (p.running && running) {
                    byte[] b = p.ctrlQ.poll();
                    if (b == null) {
                        try { b = p.audioQ.poll(200, TimeUnit.MILLISECONDS); }
                        catch (InterruptedException e) { break; }
                    }
                    if (b == null) continue;
                    synchronized (p) {
                        if (!p.running) break;
                        p.out.write(b);
                        p.out.flush();
                    }
                }
            } catch (Exception ignored) {
            } finally {
                removePeer(p);
            }
        }, "iPlaySync-W-" + p.id);
        p.writerThread.start();

        p.readerThread = new Thread(() -> {
            try {
                if (!p.web) {
                    while (p.running && running) {
                        Protocol.Frame f = Protocol.readFrame(nativeDis);
                        if (f == null) break;
                        p.lastActive = System.currentTimeMillis();
                        onPeerFrame(p, f.type, f.data);
                    }
                } else {
                    while (p.running && running) {
                        int[] op = new int[1];
                        byte[] payload = Protocol.readWsFrame(wsIn, op);
                        if (payload == null) break;
                        p.lastActive = System.currentTimeMillis();
                        if (op[0] == 8) break;
                        if (op[0] == 9) {
                            byte[] pong = new byte[2 + payload.length];
                            pong[0] = (byte) 0x8A;
                            pong[1] = (byte) payload.length;
                            System.arraycopy(payload, 0, pong, 2, payload.length);
                            p.ctrlQ.offer(pong);
                            continue;
                        }
                        if (op[0] == 1) {
                            onPeerFrame(p, Protocol.T_JSON, payload);
                        } else if (op[0] == 2 && payload.length > 1) {
                            int type = payload[0] & 0xFF;
                            byte[] inner = new byte[payload.length - 1];
                            System.arraycopy(payload, 1, inner, 0, inner.length);
                            onPeerFrame(p, type, inner);
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                removePeer(p);
            }
        }, "iPlaySync-R-" + p.id);
        p.readerThread.start();
    }

    private void onPeerFrame(Peer p, int type, byte[] data) {
        if (type == Protocol.T_JSON) {
            try {
                JSONObject o = new JSONObject(new String(data, StandardCharsets.UTF_8));
                String t = o.optString("t", "");
                if ("hello".equals(t)) {
                    String n = o.optString("name", "").trim();
                    if (!n.isEmpty()) p.name = n.length() > 60 ? n.substring(0, 60) : n;
                    notifyPeers();
                    return;
                }
                if ("ping".equals(t)) {
                    JSONObject pong = new JSONObject();
                    pong.put("t", "pong");
                    pong.put("c", o.optLong("c", 0));
                    pong.put("h", System.currentTimeMillis());
                    byte[] pongFrame = p.web
                            ? Protocol.wsBinary(Protocol.T_JSON, pong.toString().getBytes(StandardCharsets.UTF_8))
                            : Protocol.jsonFrame(pong);
                    p.ctrlQ.offer(pongFrame);
                    return;
                }
                if ("myvol".equals(t)) {
                    int v = o.optInt("vol", p.volume);
                    boolean m = o.optBoolean("muted", false);
                    p.volume = Math.max(0, Math.min(100, v));
                    p.muted = m;
                    notifyPeers();
                    return;
                }
                if (listener != null) {
                    final int pid = p.id;
                    mainHandler.post(() -> {
                        if (stateBridge != null) stateBridge.onClientCommand(pid, o);
                        listener.onPeerMessage(pid, o);
                    });
                }
            } catch (Exception ignored) {}
        }
    }

    private byte[] getLogoPng() {
        if (cachedLogoPng != null) return cachedLogoPng;
        try (InputStream is = ctx.getAssets().open("iplay_logo.png")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(40960);
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) >= 0) bos.write(buf, 0, n);
            cachedLogoPng = bos.toByteArray();
            return cachedLogoPng;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void sendWelcome(Peer p) {
        try {
            JSONObject w = new JSONObject();
            w.put("t", "welcome");
            w.put("id", p.id);
            w.put("clients", getPeerCount());
            w.put("max", MAX_DEVICES);
            w.put("host", hostName);
            w.put("h", System.currentTimeMillis());
            JSONObject state = stateBridge != null ? stateBridge.getPartyState() : new JSONObject();
            w.put("state", state);
            if (p.web) p.ctrlQ.offer(Protocol.wsBinary(Protocol.T_JSON, w.toString().getBytes(StandardCharsets.UTF_8)));
            else p.ctrlQ.offer(Protocol.jsonFrame(w));

            JSONObject v = new JSONObject();
            v.put("t", "setvol");
            v.put("vol", p.muted ? 0 : p.volume);
            v.put("muted", p.muted);
            p.ctrlQ.offer(p.web
                    ? Protocol.wsBinary(Protocol.T_JSON, v.toString().getBytes(StandardCharsets.UTF_8))
                    : Protocol.jsonFrame(v));
        } catch (Exception ignored) {}
    }

    public void broadcastAudio(long ptsFrame, int frames, short[] pcm, int[] stepState, int token) {
        synchronized (peersLock) {
            if (peers.isEmpty()) return;
        }
        byte[] nativeFrame = Protocol.audioFrame(token, ptsFrame, frames, pcm, stepState);
        byte[] webFrame = null;
        List<Peer> snapshot;
        synchronized (peersLock) { snapshot = new ArrayList<>(peers.values()); }
        for (Peer p : snapshot) {
            if (!p.running) continue;
            if (p.web) {
                if (webFrame == null) {
                    byte[] inner = new byte[nativeFrame.length - 4];
                    inner[0] = (byte) Protocol.T_AUDIO;
                    System.arraycopy(nativeFrame, 5, inner, 1, nativeFrame.length - 5);
                    webFrame = Protocol.wsFrame(2, inner);
                }
                offerFresh(p.audioQ, webFrame, p);
            } else {
                offerFresh(p.audioQ, nativeFrame, p);
            }
        }
    }

    public void broadcastMic(byte[] pcmBytes, int len) {
        byte[] payload = new byte[len + 4];
        int seq = micSeq.getAndIncrement();
        payload[0] = (byte) ((seq >> 24) & 0xFF);
        payload[1] = (byte) ((seq >> 16) & 0xFF);
        payload[2] = (byte) ((seq >> 8) & 0xFF);
        payload[3] = (byte) (seq & 0xFF);
        System.arraycopy(pcmBytes, 0, payload, 4, len);
        byte[] nativeFrame = Protocol.frame(Protocol.T_MIC, payload);
        byte[] webFrame = null;
        List<Peer> snapshot;
        synchronized (peersLock) { snapshot = new ArrayList<>(peers.values()); }
        for (Peer p : snapshot) {
            if (!p.running) continue;
            byte[] f = nativeFrame;
            if (p.web) {
                if (webFrame == null) webFrame = Protocol.wsBinary(Protocol.T_MIC, payload);
                f = webFrame;
            }
            offerFresh(p.audioQ, f, p);
        }
    }

    public void broadcastJson(JSONObject o) {
        byte[] nativeFrame = Protocol.jsonFrame(o);
        byte[] webFrame = Protocol.wsBinary(Protocol.T_JSON, o.toString().getBytes(StandardCharsets.UTF_8));
        List<Peer> snapshot;
        synchronized (peersLock) { snapshot = new ArrayList<>(peers.values()); }
        for (Peer p : snapshot) {
            if (!p.running) continue;
            p.ctrlQ.offer(p.web ? webFrame : nativeFrame);
        }
    }

    private void beaconLoop() {
        while (running) {
            try { sendBeaconsToAll(); } catch (Exception ignored) {}
            try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
        }
    }

    private void sendBeaconsToAll() throws Exception {
        String msg = "SB20|" + activePort + "|" + hostName.replace("|", " ") + "|" + getPeerCount() + "|" + MAX_DEVICES;
        byte[] data = msg.getBytes(StandardCharsets.UTF_8);
        for (InetAddress t : NetUtil.getBroadcastTargets(ctx)) {
            try { beaconSendSocket.send(new DatagramPacket(data, data.length, t, Protocol.UDP_PORT)); } catch (Exception ignored) {}
        }
    }

    private void probeLoop() {
        byte[] buf = new byte[1024];
        while (running) {
            try {
                DatagramPacket dp = new DatagramPacket(buf, buf.length);
                probeRecvSocket.receive(dp);
                String s = new String(dp.getData(), 0, dp.getLength(), StandardCharsets.UTF_8);
                if (s.startsWith("SB20_PROBE")) {
                    String msg = "SB20|" + activePort + "|" + hostName.replace("|", " ") + "|" + getPeerCount() + "|" + MAX_DEVICES;
                    byte[] data = msg.getBytes(StandardCharsets.UTF_8);
                    beaconSendSocket.send(new DatagramPacket(data, data.length, dp.getAddress(), dp.getPort()));
                    beaconSendSocket.send(new DatagramPacket(data, data.length, dp.getAddress(), Protocol.UDP_PORT));
                }
            } catch (Exception e) {
                if (!running) break;
            }
        }
    }
}
