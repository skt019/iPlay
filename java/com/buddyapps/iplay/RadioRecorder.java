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
                            if (loc == null || loc.isEmpty()) break;
                            current = new URL(new URL(current), loc).toString();
                            continue;
                        }
                        break;
                    }
                    if (!recording || stopRequested) return;
                    if (conn == null || conn.getResponseCode() < 200 || conn.getResponseCode() >= 400) {
                        throw new Exception("Stream unavailable for recording");
                    }
                    String ct = conn.getContentType();
                    String ext = ".mp3";
                    String mime = "audio/mpeg";
                    if (ct != null) {
                        String lct = ct.toLowerCase(Locale.US);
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
                    if (Build.VERSION.SDK_INT >= 29) {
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
                                final long el = now - startMs;
                                final long by = recordedBytes;
                                final Listener cb = activeListener;
                                if (cb != null) {
                                    mainHandler.post(new Runnable() {
                                        @Override public void run() { cb.onProgress(el, by); }
                                    });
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

                    boolean hasData = recordedBytes > 0 && errMsg == null;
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
                    final String finalReason = stopReason;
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
