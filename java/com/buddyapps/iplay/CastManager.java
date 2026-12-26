package com.buddyapps.iplay;

import android.content.Context;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java Wi-Fi DLNA / UPnP Smart TV Casting manager:
 * 1) SSDP discovery of MediaRenderer receivers on the local Wi-Fi network
 * 2) Local HTTP range media server for local file:// and content:// videos & audio
 * 3) SOAP AVTransport + RenderingControl commands (SetAVTransportURI, Play, Pause, Seek, Volume, Stop)
 */
public class CastManager {
    public static final class CastDevice {
        public final String usn;
        public final String name;
        public final String avTransportUrl;
        public final String renderingControlUrl;

        CastDevice(String usn, String name, String avUrl, String rcUrl) {
            this.usn = usn;
            this.name = name;
            this.avTransportUrl = avUrl;
            this.renderingControlUrl = rcUrl;
        }
    }

    public interface DiscoveryCallback {
        void onDevicesFound(List<CastDevice> devices);
    }

    public interface ActionCallback {
        void onResult(boolean ok, String message);
    }

    private final Context appCtx;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService ioExec = Executors.newFixedThreadPool(6);

    private ServerSocket httpServer;
    private volatile boolean serverRunning = false;
    private volatile String hostedUriStr = "";
    private volatile String hostedMime = "video/mp4";
    private int serverPort = 0;

    private volatile CastDevice connectedDevice;

    public CastManager(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
    }

    public CastDevice getConnectedDevice() {
        return connectedDevice;
    }

    public boolean isConnected() {
        return connectedDevice != null;
    }

    public void discoverDevicesAsync(final DiscoveryCallback cb) {
        ioExec.execute(new Runnable() {
            @Override public void run() {
                final List<CastDevice> found = discoverSsdpRenderers();
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.onDevicesFound(found);
                    }
                });
            }
        });
    }

    public void castMediaAsync(final CastDevice device, final String uriStr, final String title,
                               final boolean isAudio, final ActionCallback cb) {
        ioExec.execute(new Runnable() {
            @Override public void run() {
                try {
                    String castUrl;
                    String mime = guessMime(uriStr, isAudio);
                    if (UniversalPlayer.isHttpStream(uriStr)) {
                        castUrl = uriStr;
                    } else {
                        castUrl = startHttpMediaServer(uriStr, mime);
                        if (castUrl == null) {
                            postResult(cb, false, "Connect to Wi-Fi to cast local files");
                            return;
                        }
                    }
                    boolean setOk = sendAvTransportSoap(device.avTransportUrl, "SetAVTransportURI",
                            "<InstanceID>0</InstanceID>"
                                    + "<CurrentURI>" + escapeXml(castUrl) + "</CurrentURI>"
                                    + "<CurrentURIMetaData>" + escapeXml(buildDidlLite(title, castUrl, mime, isAudio))
                                    + "</CurrentURIMetaData>");
                    if (!setOk) {
                        postResult(cb, false, "TV rejected media URI");
                        return;
                    }
                    boolean playOk = sendAvTransportSoap(device.avTransportUrl, "Play",
                            "<InstanceID>0</InstanceID><Speed>1</Speed>");
                    connectedDevice = device;
                    postResult(cb, playOk, playOk ? ("Casting to " + device.name) : "Sent to TV");
                } catch (Throwable t) {
                    postResult(cb, false, "Cast failed: " + t.getMessage());
                }
            }
        });
    }

    public void sendPlay(final ActionCallback cb) {
        sendSimpleTransport("Play", "<InstanceID>0</InstanceID><Speed>1</Speed>", cb);
    }

    public void sendPause(final ActionCallback cb) {
        sendSimpleTransport("Pause", "<InstanceID>0</InstanceID>", cb);
    }

    public void sendStopAndDisconnect(final ActionCallback cb) {
        final CastDevice dev = connectedDevice;
        connectedDevice = null;
        ioExec.execute(new Runnable() {
            @Override public void run() {
                if (dev != null) {
                    sendAvTransportSoap(dev.avTransportUrl, "Stop", "<InstanceID>0</InstanceID>");
                }
                stopHttpServer();
                postResult(cb, true, "Cast disconnected");
            }
        });
    }

    public void sendSeekMs(final int posMs, final ActionCallback cb) {
        int sec = Math.max(0, posMs / 1000);
        String target = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60);
        sendSimpleTransport("Seek",
                "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>" + target + "</Target>", cb);
    }

    public void sendVolume(final int vol0to100, final ActionCallback cb) {
        final CastDevice dev = connectedDevice;
        if (dev == null || dev.renderingControlUrl == null || dev.renderingControlUrl.isEmpty()) {
            postResult(cb, false, "Volume control unavailable");
            return;
        }
        final int v = Math.max(0, Math.min(100, vol0to100));
        ioExec.execute(new Runnable() {
            @Override public void run() {
                boolean ok = sendSoap(dev.renderingControlUrl,
                        "urn:schemas-upnp-org:service:RenderingControl:1", "SetVolume",
                        "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>" + v + "</DesiredVolume>");
                postResult(cb, ok, "TV Volume " + v + "%");
            }
        });
    }

    private void sendSimpleTransport(final String action, final String argsXml, final ActionCallback cb) {
        final CastDevice dev = connectedDevice;
        if (dev == null) {
            postResult(cb, false, "No TV connected");
            return;
        }
        ioExec.execute(new Runnable() {
            @Override public void run() {
                boolean ok = sendAvTransportSoap(dev.avTransportUrl, action, argsXml);
                postResult(cb, ok, ok ? (action + " sent") : (action + " failed"));
            }
        });
    }

    private void postResult(final ActionCallback cb, final boolean ok, final String msg) {
        if (cb == null) return;
        mainHandler.post(new Runnable() {
            @Override public void run() { cb.onResult(ok, msg); }
        });
    }

    public void release() {
        connectedDevice = null;
        stopHttpServer();
        ioExec.shutdownNow();
    }

    private List<CastDevice> discoverSsdpRenderers() {
        Map<String, CastDevice> byLocation = new LinkedHashMap<>();
        WifiManager.MulticastLock lock = null;
        DatagramSocket socket = null;
        try {
            WifiManager wm = (WifiManager) appCtx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                lock = wm.createMulticastLock("iPlayCastLock");
                lock.setReferenceCounted(false);
                lock.acquire();
            }
            socket = new DatagramSocket();
            socket.setSoTimeout(2200);
            socket.setBroadcast(true);
            String query = "M-SEARCH * HTTP/1.1\r\n"
                    + "HOST: 239.255.255.250:1900\r\n"
                    + "MAN: \"ssdp:discover\"\r\n"
                    + "MX: 2\r\n"
                    + "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n";
            byte[] data = query.getBytes("UTF-8");
            InetAddress group = InetAddress.getByName("239.255.255.250");
            socket.send(new DatagramPacket(data, data.length, group, 1900));

            byte[] buf = new byte[4096];
            long deadline = System.currentTimeMillis() + 2400L;
            while (System.currentTimeMillis() < deadline) {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                try {
                    socket.receive(pkt);
                } catch (Throwable timeout) {
                    break;
                }
                String resp = new String(pkt.getData(), 0, pkt.getLength(), "UTF-8");
                String loc = extractHeader(resp, "LOCATION");
                if (loc != null && !loc.isEmpty() && !byLocation.containsKey(loc)) {
                    CastDevice dev = fetchDeviceDescription(loc);
                    if (dev != null) byLocation.put(loc, dev);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (socket != null) try { socket.close(); } catch (Throwable ignored) {}
            if (lock != null && lock.isHeld()) try { lock.release(); } catch (Throwable ignored) {}
        }
        return new ArrayList<>(byLocation.values());
    }

    private CastDevice fetchDeviceDescription(String locationUrl) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(locationUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String ln;
            while ((ln = br.readLine()) != null) sb.append(ln).append('\n');
            br.close();
            String xml = sb.toString();
            String name = extractXmlTag(xml, "friendlyName");
            if (name.isEmpty()) name = "Smart TV";
            String avCtrl = extractServiceControlUrl(xml, "AVTransport");
            if (avCtrl.isEmpty()) return null;
            String rcCtrl = extractServiceControlUrl(xml, "RenderingControl");
            String base = url.getProtocol() + "://" + url.getHost() + (url.getPort() > 0 ? ":" + url.getPort() : "");
            String avAbs = avCtrl.startsWith("http") ? avCtrl : (avCtrl.startsWith("/") ? base + avCtrl : base + "/" + avCtrl);
            String rcAbs = rcCtrl.isEmpty() ? "" : (rcCtrl.startsWith("http") ? rcCtrl : (rcCtrl.startsWith("/") ? base + rcCtrl : base + "/" + rcCtrl));
            return new CastDevice(locationUrl, name, avAbs, rcAbs);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String extractServiceControlUrl(String xml, String serviceKey) {
        Pattern p = Pattern.compile("<service>(.*?)</service>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        while (m.find()) {
            String block = m.group(1);
            if (block != null && block.contains(serviceKey)) {
                String ctrl = extractXmlTag(block, "controlURL");
                if (!ctrl.isEmpty()) return ctrl;
            }
        }
        return "";
    }

    private static String extractXmlTag(String xml, String tag) {
        Matcher m = Pattern.compile("<" + tag + ">(.*?)</" + tag + ">", Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(xml);
        return m.find() && m.group(1) != null ? m.group(1).trim() : "";
    }

    private static String extractHeader(String resp, String name) {
        for (String line : resp.split("[\\r\\n]+")) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase(name)) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }

    private boolean sendAvTransportSoap(String ctrlUrl, String action, String bodyInner) {
        return sendSoap(ctrlUrl, "urn:schemas-upnp-org:service:AVTransport:1", action, bodyInner);
    }

    private boolean sendSoap(String ctrlUrl, String serviceType, String action, String bodyInner) {
        HttpURLConnection conn = null;
        try {
            String envelope = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                    + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                    + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                    + "<s:Body><u:" + action + " xmlns:u=\"" + serviceType + "\">"
                    + bodyInner
                    + "</u:" + action + "></s:Body></s:Envelope>";
            byte[] bytes = envelope.getBytes("UTF-8");
            conn = (HttpURLConnection) new URL(ctrlUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
            conn.setRequestProperty("SOAPACTION", "\"" + serviceType + "#" + action + "\"");
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private synchronized String startHttpMediaServer(String uriStr, String mime) {
        String ip = getLocalWifiIpv4();
        if (ip == null) return null;
        hostedUriStr = uriStr;
        hostedMime = mime;
        if (!serverRunning) {
            try {
                httpServer = new ServerSocket(0);
                serverPort = httpServer.getLocalPort();
                serverRunning = true;
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        while (serverRunning && httpServer != null && !httpServer.isClosed()) {
                            try {
                                final Socket client = httpServer.accept();
                                ioExec.execute(new Runnable() {
                                    @Override public void run() { handleHttpClient(client); }
                                });
                            } catch (Throwable ignored) {}
                        }
                    }
                }, "iPlayCastHttp");
                t.setDaemon(true);
                t.start();
            } catch (Throwable t) {
                serverRunning = false;
                return null;
            }
        }
        String ext = MediaRepository.getExtensionLower(uriStr);
        if (ext.isEmpty()) ext = ".mp4";
        return "http://" + ip + ":" + serverPort + "/stream" + ext;
    }

    private synchronized void stopHttpServer() {
        serverRunning = false;
        if (httpServer != null) {
            try { httpServer.close(); } catch (Throwable ignored) {}
            httpServer = null;
        }
    }

    private void handleHttpClient(Socket client) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(client.getInputStream()));
             OutputStream out = client.getOutputStream()) {
            client.setSoTimeout(15000);
            String reqLine = br.readLine();
            if (reqLine == null) return;
            boolean isHead = reqLine.startsWith("HEAD");
            long rangeStart = 0;
            long rangeEnd = -1;
            boolean hasRange = false;
            String ln;
            int headerCount = 0;
            while ((ln = br.readLine()) != null && !ln.isEmpty() && headerCount++ < 100) {
                if (ln.toLowerCase(Locale.US).startsWith("range: bytes=")) {
                    hasRange = true;
                    String r = ln.substring(13).trim();
                    int comma = r.indexOf(',');
                    if (comma >= 0) r = r.substring(0, comma).trim();
                    int dash = r.indexOf('-');
                    if (dash >= 0) {
                        String s = r.substring(0, dash).trim();
                        String e = r.substring(dash + 1).trim();
                        try {
                            if (!s.isEmpty()) rangeStart = Math.max(0L, Long.parseLong(s));
                            if (!e.isEmpty()) rangeEnd = Math.max(0L, Long.parseLong(e));
                        } catch (NumberFormatException ignored) {
                            hasRange = false;
                            rangeStart = 0;
                            rangeEnd = -1;
                        }
                    }
                }
            }
            Uri u = Uri.parse(hostedUriStr);
            if ("file".equalsIgnoreCase(u.getScheme()) || hostedUriStr.startsWith("/")) {
                String path = hostedUriStr.startsWith("/") ? hostedUriStr : u.getPath();
                File f = path != null ? new File(path) : null;
                if (f == null || !f.isFile() || !f.canRead()) {
                    out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".getBytes("UTF-8"));
                    return;
                }
                long total = f.length();
                if (hasRange && rangeStart >= total) {
                    out.write(("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */" + total
                            + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                    return;
                }
                if (rangeEnd < 0 || rangeEnd >= total) rangeEnd = Math.max(0L, total - 1);
                long len = Math.max(0L, rangeEnd - rangeStart + 1);
                String hdr = (hasRange ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n")
                        + "Content-Type: " + hostedMime + "\r\n"
                        + "Accept-Ranges: bytes\r\n"
                        + "Content-Length: " + len + "\r\n"
                        + (hasRange ? ("Content-Range: bytes " + rangeStart + "-" + rangeEnd + "/" + total + "\r\n") : "")
                        + "Connection: close\r\n\r\n";
                out.write(hdr.getBytes("UTF-8"));
                if (!isHead && len > 0) {
                    try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
                        raf.seek(rangeStart);
                        byte[] buf = new byte[32768];
                        long rem = len;
                        while (rem > 0) {
                            int r = raf.read(buf, 0, (int) Math.min(buf.length, rem));
                            if (r <= 0) break;
                            out.write(buf, 0, r);
                            rem -= r;
                        }
                    }
                }
                out.flush();
            } else {
                long total = -1L;
                try (android.content.res.AssetFileDescriptor afd =
                             appCtx.getContentResolver().openAssetFileDescriptor(u, "r")) {
                    if (afd != null && afd.getLength() > 0) total = afd.getLength();
                } catch (Throwable ignored) {}
                StringBuilder hdr = new StringBuilder();
                hdr.append("HTTP/1.1 200 OK\r\nContent-Type: ").append(hostedMime).append("\r\n");
                if (total > 0) hdr.append("Content-Length: ").append(total).append("\r\n");
                hdr.append("Connection: close\r\n\r\n");
                out.write(hdr.toString().getBytes("UTF-8"));
                if (!isHead) {
                    try (InputStream is = appCtx.getContentResolver().openInputStream(u)) {
                        if (is == null) return;
                        byte[] buf = new byte[32768];
                        int r;
                        while ((r = is.read(buf)) > 0) out.write(buf, 0, r);
                    }
                }
                out.flush();
            }
        } catch (Throwable ignored) {
        } finally {
            try { client.close(); } catch (Throwable ignored) {}
        }
    }

    private static String getLocalWifiIpv4() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            for (NetworkInterface nif : Collections.list(ifaces)) {
                if (nif.isLoopback() || !nif.isUp()) continue;
                String name = nif.getName().toLowerCase(Locale.US);
                if (name.startsWith("tun") || name.startsWith("ppp")
                        || name.startsWith("clat") || name.startsWith("v4-")
                        || name.startsWith("dummy")) continue;
                if (name.contains("rmnet") || name.contains("ccmni")) continue;
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String guessMime(String uri, boolean isAudio) {
        String ext = MediaRepository.getExtensionLower(uri);
        if (".mkv".equals(ext)) return "video/x-matroska";
        if (".avi".equals(ext)) return "video/x-msvideo";
        if (".rmvb".equals(ext) || ".rm".equals(ext)) return "application/vnd.rn-realmedia-vbr";
        if (".mp3".equals(ext)) return "audio/mpeg";
        if (".flac".equals(ext)) return "audio/flac";
        if (".m4a".equals(ext) || ".aac".equals(ext)) return "audio/mp4";
        return isAudio ? "audio/mpeg" : "video/mp4";
    }

    private static String buildDidlLite(String title, String url, String mime, boolean isAudio) {
        String cls = isAudio ? "object.item.audioItem.musicTrack" : "object.item.videoItem.movie";
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" "
                + "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">"
                + "<item id=\"0\" parentID=\"-1\" restricted=\"1\">"
                + "<dc:title>" + escapeXml(title != null ? title : "iPlay Media") + "</dc:title>"
                + "<upnp:class>" + cls + "</upnp:class>"
                + "<res protocolInfo=\"http-get:*:" + mime + ":*\">" + escapeXml(url) + "</res>"
                + "</item></DIDL-Lite>";
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
