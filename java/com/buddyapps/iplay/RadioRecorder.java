package com.buddyapps.iplay;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Captures live HTTP/ICY radio streams directly into Music/iPlay Radio
 * via MediaStore (Android 10+) or external Music directory.
 */
public class RadioRecorder {
    public interface Listener {
        void onProgress(long elapsedMs, long bytes);
        void onStopped(boolean saved, String fileName, String error);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean recording = false;
    private volatile boolean stopRequested = false;
    private volatile long startMs = 0L;
    private volatile long recordedBytes = 0L;
    private volatile String currentFileName = "";
    private volatile String stopReason = "";
    private volatile HttpURLConnection activeConn;
    private volatile Listener activeListener;
    private Thread worker;

    private static RadioRecorder instance;

    public static synchronized RadioRecorder getInstance() {
        if (instance == null) {
            instance = new RadioRecorder();
        }
        return instance;
    }

    public void setListener(Listener listener) {
        this.activeListener = listener;
    }

    public String getCurrentFileName() {
        return currentFileName;
    }

    public boolean isRecording() {
        return recording;
    }

    public long getElapsedMs() {
        return recording ? Math.max(0L, System.currentTimeMillis() - startMs) : 0L;
    }

    public long getRecordedBytes() {
        return recordedBytes;
    }

    public synchronized void startRecording(final Context ctx, final String streamUrl, final String stationTitle, final Listener listener) {
        if (recording || ctx == null || streamUrl == null || !UniversalPlayer.isHttpStream(streamUrl)) return;
        final Context appCtx = ctx.getApplicationContext();
        this.activeListener = listener;
        this.stopReason = "";
        this.stopRequested = false;
        recording = true;
        startMs = System.currentTimeMillis();
        recordedBytes = 0L;

        worker = new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                InputStream in = null;
                OutputStream out = null;
                Uri pendingUri = null;
                File fallbackFile = null;
                String finalMime = "audio/mpeg";
                boolean saved = false;
                String errMsg = null;

                try {
                    String current = streamUrl;
                    for (int hop = 0; hop < 4 && !stopRequested; hop++) {
                        conn = (HttpURLConnection) new URL(current).openConnection();
                        activeConn = conn;
                        conn.setInstanceFollowRedirects(false);
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(12000);
                        conn.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                        conn.setRequestProperty("Icy-MetaData", "0");
                        int code = conn.getResponseCode();
                        if (code == 301 || code == 302 || code == 307 || code == 308) {
                            String loc = conn.getHeaderField("Location");
                            conn.disconnect();
                            conn = null;
                            if (loc == null || loc.isEmpty()) break;
                            current = new URL(new URL(current), loc).toString();
                            continue;
                        }
                        break;
                    }
                    if (!recording || stopRequested) return;
                    int initialCode = conn != null ? conn.getResponseCode() : -1;
                    if (conn == null || initialCode < 200 || initialCode >= 300) {
                        throw new Exception("Stream unavailable for recording");
                    }
                    String ct = conn.getContentType();
                    String lowerUrl = current.toLowerCase(Locale.US);
                    String lct = ct != null ? ct.toLowerCase(Locale.US) : "";
                    boolean isHls = lowerUrl.contains(".m3u8")
                            || lct.contains("mpegurl")
                            || lct.contains("vnd.apple");

                    String ext = ".mp3";
                    String mime = "audio/mpeg";
                    String initialHlsUrl = current;
                    String initialHlsBody = null;
                    java.util.List<String> firstSegments = null;
                    long hlsTargetSec = 4L;

                    if (isHls) {
                        initialHlsBody = readHttpText(conn.getInputStream());
                        conn.disconnect();
                        conn = null;
                        activeConn = null;
                        checkHlsEncryptionOrThrow(initialHlsBody);

                        // Resolve master playlist -> media variant playlist
                        String variantUrl = pickHlsVariantUrl(initialHlsUrl, initialHlsBody);
                        if (variantUrl != null && !variantUrl.isEmpty()) {
                            initialHlsUrl = variantUrl;
                            initialHlsBody = fetchHttpTextWithRedirects(variantUrl);
                            checkHlsEncryptionOrThrow(initialHlsBody);
                        }
                        if (!recording || stopRequested) return;
                        hlsTargetSec = parseHlsTargetDurationSec(initialHlsBody);
                        firstSegments = parseHlsSegmentUrls(initialHlsUrl, initialHlsBody);
                        if (firstSegments.isEmpty()) {
                            throw new Exception("HLS playlist has no playable audio segments");
                        }
                        String firstSegLower = firstSegments.get(0).toLowerCase(Locale.US);
                        if (firstSegLower.contains(".mp3")) {
                            ext = ".mp3";
                            mime = "audio/mpeg";
                        } else if (firstSegLower.contains(".aac")) {
                            ext = ".aac";
                            mime = "audio/aac";
                        } else if (firstSegLower.contains(".m4a") || firstSegLower.contains(".mp4")) {
                            ext = ".m4a";
                            mime = "audio/mp4";
                        } else if (firstSegLower.contains(".ogg") || firstSegLower.contains(".opus")) {
                            ext = ".ogg";
                            mime = "audio/ogg";
                        } else {
                            ext = ".ts";
                            mime = "video/mp2t";
                        }
                    } else if (!lct.isEmpty()) {
                        if (lct.contains("aac") || lct.contains("mp4")) {
                            ext = ".aac";
                            mime = "audio/aac";
                        } else if (lct.contains("ogg") || lct.contains("opus")) {
                            ext = ".ogg";
                            mime = "audio/ogg";
                        }
                    }
                    finalMime = mime;

                    String safeTitle = (stationTitle != null ? stationTitle : "Radio")
                            .replaceAll("[^a-zA-Z0-9._-]+", "_");
                    if (safeTitle.length() > 36) safeTitle = safeTitle.substring(0, 36);
                    if (safeTitle.isEmpty()) safeTitle = "Radio";
                    String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                    currentFileName = safeTitle + "_" + stamp + ext;

                    ContentResolver cr = appCtx.getContentResolver();
                    if (Build.VERSION.SDK_INT >= 29 && !".ts".equals(ext)) {
                        try {
                            ContentValues cv = new ContentValues();
                            cv.put(MediaStore.Audio.Media.DISPLAY_NAME, currentFileName);
                            cv.put(MediaStore.Audio.Media.TITLE, stationTitle != null ? stationTitle : currentFileName);
                            cv.put(MediaStore.Audio.Media.ARTIST, "iPlay Live Radio");
                            cv.put(MediaStore.Audio.Media.MIME_TYPE, mime);
                            cv.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/iPlay Radio");
                            cv.put(MediaStore.Audio.Media.IS_PENDING, 1);
                            pendingUri = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
                            if (pendingUri != null) {
                                out = cr.openOutputStream(pendingUri);
                                if (out == null) {
                                    try { cr.delete(pendingUri, null, null); } catch (Throwable ignored2) {}
                                    pendingUri = null;
                                }
                            }
                        } catch (Throwable ignored) {
                            if (pendingUri != null) {
                                try { cr.delete(pendingUri, null, null); } catch (Throwable ignored2) {}
                                pendingUri = null;
                            }
                            out = null;
                        }
                    }
                    if (out == null) {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "iPlay Radio");
                        if (!dir.exists()) dir.mkdirs();
                        fallbackFile = new File(dir, currentFileName);
                        out = new FileOutputStream(fallbackFile);
                    }

                    if (isHls) {
                        java.util.LinkedHashSet<String> seenSegs = new java.util.LinkedHashSet<>();
                        java.util.List<String> pendingSegs = firstSegments;
                        long lastNotify = 0L;
                        boolean playlistEnded = initialHlsBody != null && initialHlsBody.contains("#EXT-X-ENDLIST");
                        while (recording && !stopRequested) {
                            if (pendingSegs != null) {
                                for (String segUrl : pendingSegs) {
                                    if (!recording || stopRequested) break;
                                    if (seenSegs.contains(segUrl)) continue;
                                    long wrote = downloadSegmentToStream(segUrl, out);
                                    if (wrote > 0L) {
                                        seenSegs.add(segUrl);
                                        if (seenSegs.size() > 240) {
                                            java.util.Iterator<String> it = seenSegs.iterator();
                                            if (it.hasNext()) { it.next(); it.remove(); }
                                        }
                                        recordedBytes += wrote;
                                        long now = System.currentTimeMillis();
                                        if (now - lastNotify >= 450L) {
                                            lastNotify = now;
                                            notifyProgress(now - startMs, recordedBytes);
                                        }
                                    }
                                }
                            }
                            if (!recording || stopRequested || playlistEnded) break;
                            long waitMs = Math.max(1200L, Math.min(4000L, hlsTargetSec * 500L));
                            long slept = 0L;
                            while (slept < waitMs && recording && !stopRequested) {
                                Thread.sleep(200L);
                                slept += 200L;
                            }
                            if (!recording || stopRequested) break;
                            String refreshed = fetchHttpTextWithRedirects(initialHlsUrl);
                            checkHlsEncryptionOrThrow(refreshed);
                            playlistEnded = refreshed.contains("#EXT-X-ENDLIST");
                            hlsTargetSec = parseHlsTargetDurationSec(refreshed);
                            pendingSegs = parseHlsSegmentUrls(initialHlsUrl, refreshed);
                        }
                    } else {
                        in = conn.getInputStream();
                        byte[] buf = new byte[8192];
                        long lastNotify = 0L;
                        while (recording && !stopRequested) {
                            int n = in.read(buf);
                            if (n < 0) break;
                            if (n > 0) {
                                out.write(buf, 0, n);
                                recordedBytes += n;
                                long now = System.currentTimeMillis();
                                if (now - lastNotify >= 500L) {
                                    lastNotify = now;
                                    notifyProgress(now - startMs, recordedBytes);
                                }
                            }
                        }
                    }
                } catch (Throwable t) {
                    if (!stopRequested) errMsg = t.getMessage();
                } finally {
                    recording = false;
                    stopRequested = true;
                    activeConn = null;
                    if (in != null) try { in.close(); } catch (Throwable ignored) {}
                    if (out != null) {
                        try { out.flush(); } catch (Throwable ignored) {}
                        try { out.close(); } catch (Throwable ignored) {}
                    }
                    if (conn != null) conn.disconnect();

                    // Preserve captured audio even if a trailing network error interrupted the stream.
                    boolean hasData = recordedBytes > 0L;
                    if (pendingUri != null) {
                        try {
                            if (hasData && Build.VERSION.SDK_INT >= 29) {
                                ContentValues done = new ContentValues();
                                done.put(MediaStore.Audio.Media.IS_PENDING, 0);
                                int updated = appCtx.getContentResolver().update(pendingUri, done, null, null);
                                boolean verified = updated > 0 && verifyMediaUriNonEmpty(appCtx, pendingUri, finalMime);
                                saved = verified;
                                if (!saved) {
                                    appCtx.getContentResolver().delete(pendingUri, null, null);
                                }
                            } else {
                                appCtx.getContentResolver().delete(pendingUri, null, null);
                            }
                        } catch (Throwable t) {
                            saved = false;
                            if (errMsg == null) errMsg = t.getMessage();
                        }
                    }
                    if (fallbackFile != null) {
                        if (hasData && fallbackFile.exists() && fallbackFile.length() > 0L) {
                            saved = true;
                            MediaScannerConnection.scanFile(
                                    appCtx,
                                    new String[]{fallbackFile.getAbsolutePath()},
                                    new String[]{finalMime},
                                    null);
                        } else {
                            try { fallbackFile.delete(); } catch (Throwable ignored) {}
                        }
                    }
                    if (saved) {
                        MediaRepository.markLibraryDirty();
                    } else if (errMsg == null || errMsg.isEmpty()) {
                        errMsg = recordedBytes <= 0 ? "No audio captured" : "File could not be finalized";
                    }
                    final boolean finalSaved = saved;
                    final String finalName = currentFileName;
                    final String finalErr = errMsg;
                    final String finalReason = (saved && errMsg != null && !errMsg.isEmpty())
                            ? ("Saved partial recording (" + errMsg + ")")
                            : stopReason;
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            MusicPlaybackService svc = MusicPlaybackService.getInstance();
                            if (svc != null) svc.refreshNotification();
                            Listener cb = activeListener;
                            if (cb != null) {
                                String msg = finalSaved ? finalReason : finalErr;
                                cb.onStopped(finalSaved, finalName, msg);
                            }
                        }
                    });
                }
            }
        }, "iPlayRadioRecorder");
        worker.start();
    }

    private void notifyProgress(final long elapsedMs, final long bytes) {
        final Listener cb = activeListener;
        if (cb != null) {
            mainHandler.post(new Runnable() {
                @Override public void run() { cb.onProgress(elapsedMs, bytes); }
            });
        }
    }

    private static String readHttpText(InputStream in) throws Exception {
        if (in == null) return "";
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            total += n;
            if (total > 512 * 1024) break;
        }
        return new String(bos.toByteArray(), "UTF-8");
    }

    private String fetchHttpTextWithRedirects(String urlStr) throws Exception {
        HttpURLConnection c = null;
        InputStream in = null;
        try {
            String cur = urlStr;
            for (int hop = 0; hop < 4 && !stopRequested; hop++) {
                c = (HttpURLConnection) new URL(cur).openConnection();
                activeConn = c;
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(8000);
                c.setReadTimeout(10000);
                c.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null || loc.isEmpty()) break;
                    cur = new URL(new URL(cur), loc).toString();
                    continue;
                }
                break;
            }
            if (c == null || c.getResponseCode() < 200 || c.getResponseCode() >= 400) {
                throw new Exception("HLS playlist unreachable");
            }
            in = c.getInputStream();
            return readHttpText(in);
        } finally {
            activeConn = null;
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private long downloadSegmentToStream(String segUrl, OutputStream out) {
        HttpURLConnection c = null;
        InputStream in = null;
        long total = 0L;
        try {
            String cur = segUrl;
            for (int hop = 0; hop < 3 && !stopRequested; hop++) {
                c = (HttpURLConnection) new URL(cur).openConnection();
                activeConn = c;
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(6000);
                c.setReadTimeout(9000);
                c.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null || loc.isEmpty()) break;
                    cur = new URL(new URL(cur), loc).toString();
                    continue;
                }
                break;
            }
            if (c == null || c.getResponseCode() < 200 || c.getResponseCode() >= 400) return 0L;
            in = c.getInputStream();
            byte[] buf = new byte[8192];
            int n;
            while (recording && !stopRequested && (n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
        } catch (Throwable ignored) {
        } finally {
            activeConn = null;
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
        return total;
    }

    private static void checkHlsEncryptionOrThrow(String body) throws Exception {
        if (body == null) return;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXT-X-KEY") && !line.contains("METHOD=NONE")) {
                throw new Exception("Encrypted HLS radio stream cannot be recorded");
            }
        }
    }

    private static String pickHlsVariantUrl(String baseUrl, String body) {
        if (body == null || !body.contains("#EXT-X-STREAM-INF")) return null;
        String bestUrl = null;
        long bestBw = -1L;
        long pendingBw = 0L;
        boolean expectUri = false;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                expectUri = true;
                pendingBw = 0L;
                int bwIdx = line.indexOf("BANDWIDTH=");
                if (bwIdx >= 0) {
                    int start = bwIdx + 10;
                    int end = start;
                    while (end < line.length() && Character.isDigit(line.charAt(end))) end++;
                    if (end > start) try { pendingBw = Long.parseLong(line.substring(start, end)); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("#")) {
                continue;
            } else if (expectUri) {
                expectUri = false;
                try {
                    String resolved = new URL(new URL(baseUrl), line).toString();
                    if (bestUrl == null || pendingBw >= bestBw) {
                        bestBw = pendingBw;
                        bestUrl = resolved;
                    }
                } catch (Throwable ignored) {}
            }
        }
        return bestUrl;
    }

    private static long parseHlsTargetDurationSec(String body) {
        if (body == null) return 4L;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXT-X-TARGETDURATION:")) {
                try {
                    return Math.max(2L, Math.min(10L, Long.parseLong(line.substring(22).trim())));
                } catch (Throwable ignored) {}
            }
        }
        return 4L;
    }

    private static java.util.List<String> parseHlsSegmentUrls(String baseUrl, String body) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (body == null) return out;
        boolean nextIsSeg = false;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                nextIsSeg = true;
            } else if (line.startsWith("#")) {
                continue;
            } else if (nextIsSeg) {
                nextIsSeg = false;
                try {
                    out.add(new URL(new URL(baseUrl), line).toString());
                } catch (Throwable ignored) {}
            }
        }
        return out;
    }

    private static boolean verifyMediaUriNonEmpty(Context ctx, Uri uri, String mime) {
        android.database.Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    uri,
                    new String[]{MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATA},
                    null, null, null);
            if (c != null && c.moveToFirst()) {
                long sz = c.getLong(0);
                String path = c.getString(1);
                if (path != null && !path.isEmpty()) {
                    MediaScannerConnection.scanFile(ctx, new String[]{path}, new String[]{mime}, null);
                    File f = new File(path);
                    if (f.exists() && f.length() > 0L) return true;
                }
                if (sz > 0L) return true;
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
        android.content.res.AssetFileDescriptor afd = null;
        try {
            afd = ctx.getContentResolver().openAssetFileDescriptor(uri, "r");
            if (afd != null && afd.getLength() > 0L) return true;
        } catch (Throwable ignored) {
        } finally {
            if (afd != null) try { afd.close(); } catch (Throwable ignored) {}
        }
        return false;
    }

    public void stopRecording() {
        stopRecording("");
    }

    public synchronized void stopRecording(String reason) {
        if (!recording && !stopRequested) return;
        if (stopRequested) return;
        stopRequested = true;
        if (reason != null && !reason.isEmpty()) this.stopReason = reason;
        recording = false;
        final HttpURLConnection c = activeConn;
        if (c != null) {
            new Thread(new Runnable() {
                @Override public void run() {
                    try { c.disconnect(); } catch (Throwable ignored) {}
                }
            }, "iPlayRecDisconnect").start();
        }
        MusicPlaybackService svc = MusicPlaybackService.getInstance();
        if (svc != null) svc.refreshNotification();
    }

    public static void stopIfRecording(String reason) {
        RadioRecorder rr = getInstance();
        if (rr.isRecording()) {
            rr.stopRecording(reason);
        }
    }
}
