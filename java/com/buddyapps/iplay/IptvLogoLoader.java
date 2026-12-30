package com.buddyapps.iplay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight asynchronous channel logo loader with byte-bounded memory LruCache,
 * SHA-256 atomic disk cache, safe downsampling, WeakReference view targets, fling pause,
 * and clean 2-letter monogram fallback.
 */
public final class IptvLogoLoader {

    private static final int MAX_DIM_PX = 180;
    private static final long FAILED_URL_RETRY_MS = 60_000L;
    private static final int MEM_CACHE_BYTES = 8 * 1024 * 1024;
    private static final LruCache<String, Bitmap> MEM_CACHE = new LruCache<String, Bitmap>(MEM_CACHE_BYTES) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value != null ? value.getAllocationByteCount() : 0;
        }
    };
    private static final Map<String, Long> FAILED_URLS =
            Collections.synchronizedMap(new HashMap<String, Long>());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean flinging = false;

    public static void setFlinging(boolean f) {
        flinging = f;
    }

    public static void clearCaches() {
        MEM_CACHE.evictAll();
        FAILED_URLS.clear();
    }

    /** Enforces SettingsStore.getDiskCacheLimitMb() by evicting oldest cache files first (skips asset_* and vault_play). */
    public static void enforceDiskCacheLimit(Context ctx) {
        if (ctx == null) return;
        try {
            long limitBytes = Math.max(100L, new SettingsStore(ctx).getDiskCacheLimitMb()) * 1024L * 1024L;
            File root = ctx.getCacheDir();
            if (root == null || !root.exists()) return;
            java.util.ArrayList<File> all = new java.util.ArrayList<>();
            long total = collectEvictableFiles(root, all);
            if (total <= limitBytes) return;
            java.util.Collections.sort(all, new java.util.Comparator<File>() {
                @Override public int compare(File a, File b) {
                    return Long.compare(a.lastModified(), b.lastModified());
                }
            });
            for (File f : all) {
                if (total <= limitBytes) break;
                long len = f.length();
                if (f.delete()) total -= len;
            }
        } catch (Throwable ignored) {}
    }

    private static long collectEvictableFiles(File dir, java.util.List<File> out) {
        long sum = 0L;
        File[] files = dir.listFiles();
        if (files == null) return 0L;
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith("asset_") || "vault_play".equals(n)) continue;
            if (f.isDirectory()) {
                sum += collectEvictableFiles(f, out);
            } else if (f.isFile()) {
                out.add(f);
                sum += f.length();
            }
        }
        return sum;
    }

    public static void trimMemory(int level) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
                || level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            MEM_CACHE.evictAll();
        } else if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            MEM_CACHE.trimToSize(MEM_CACHE_BYTES / 2);
        }
    }

    private static final int[] MONO_COLORS = {
            Color.parseColor("#0284C7"), Color.parseColor("#6D28D9"),
            Color.parseColor("#059669"), Color.parseColor("#D97706"),
            Color.parseColor("#E11D48"), Color.parseColor("#2563EB")
    };

    private IptvLogoLoader() {}

    public static void loadLogo(Context ctx, String channelName, String logoUrl,
                                final ImageView iv, final TextView monoTv) {
        if (ctx == null || iv == null || monoTv == null) return;
        final String cleanUrl = logoUrl != null ? logoUrl.trim() : "";
        final String lo = cleanUrl.toLowerCase(Locale.US);
        iv.setTag(cleanUrl);
        monoTv.setText(buildMonogram(channelName));
        int idx = Math.abs((channelName != null ? channelName : "").hashCode()) % MONO_COLORS.length;
        monoTv.setTextColor(MONO_COLORS[idx]);

        if (cleanUrl.isEmpty() || (!lo.startsWith("http://") && !lo.startsWith("https://"))) {
            iv.setImageDrawable(null);
            iv.setVisibility(View.GONE);
            monoTv.setVisibility(View.VISIBLE);
            return;
        }

        Bitmap mem = MEM_CACHE.get(cleanUrl);
        if (mem != null && !mem.isRecycled()) {
            iv.setImageBitmap(mem);
            iv.setVisibility(View.VISIBLE);
            monoTv.setVisibility(View.GONE);
            return;
        }

        iv.setImageDrawable(null);
        iv.setVisibility(View.GONE);
        monoTv.setVisibility(View.VISIBLE);
        if (flinging || isInFailureBackoff(cleanUrl)) return;

        final Context appCtx = ctx.getApplicationContext();
        final WeakReference<ImageView> ivRef = new WeakReference<>(iv);
        final WeakReference<TextView> monoRef = new WeakReference<>(monoTv);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                if (flinging || ivRef.get() == null) return;
                final Bitmap bmp = fetchOrLoadCachedBitmap(appCtx, cleanUrl);
                if (bmp != null) {
                    MEM_CACHE.put(cleanUrl, bmp);
                    FAILED_URLS.remove(cleanUrl);
                } else {
                    rememberFailure(cleanUrl);
                }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        ImageView target = ivRef.get();
                        TextView mono = monoRef.get();
                        if (target == null || mono == null) return;
                        Object curTag = target.getTag();
                        if (!(curTag instanceof String) || !cleanUrl.equals(curTag)) return;
                        if (bmp != null && !bmp.isRecycled()) {
                            target.setImageBitmap(bmp);
                            target.setVisibility(View.VISIBLE);
                            mono.setVisibility(View.GONE);
                        }
                    }
                });
            }
        });
    }

    private static boolean isInFailureBackoff(String url) {
        Long failedAt = FAILED_URLS.get(url);
        if (failedAt == null) return false;
        if (System.currentTimeMillis() - failedAt < FAILED_URL_RETRY_MS) return true;
        FAILED_URLS.remove(url);
        return false;
    }

    private static void rememberFailure(String url) {
        synchronized (FAILED_URLS) {
            long now = System.currentTimeMillis();
            if (FAILED_URLS.size() > 500) {
                java.util.Iterator<Map.Entry<String, Long>> it = FAILED_URLS.entrySet().iterator();
                while (it.hasNext()) {
                    if (now - it.next().getValue() >= FAILED_URL_RETRY_MS) it.remove();
                }
            }
            FAILED_URLS.put(url, now);
        }
    }

    private static String buildMonogram(String name) {
        if (name == null || name.trim().isEmpty()) return "TV";
        String clean = name.replaceAll("\\([^)]*\\)", "").trim();
        String[] parts = clean.split("\\s+");
        if (parts.length >= 2) {
            String a = parts[0].replaceAll("[^a-zA-Z0-9]", "");
            String b = parts[1].replaceAll("[^a-zA-Z0-9]", "");
            if (!a.isEmpty() && !b.isEmpty()) {
                return ("" + a.charAt(0) + b.charAt(0)).toUpperCase(Locale.US);
            }
        }
        String alnum = clean.replaceAll("[^a-zA-Z0-9]", "");
        if (alnum.length() >= 2) return alnum.substring(0, 2).toUpperCase(Locale.US);
        if (alnum.length() == 1) return alnum.toUpperCase(Locale.US);
        return "TV";
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(32);
            for (int i = 0; i < 16 && i < dig.length; i++) {
                sb.append(String.format(Locale.US, "%02x", dig[i] & 0xff));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return Integer.toHexString(input.hashCode());
        }
    }

    private static Bitmap fetchOrLoadCachedBitmap(Context ctx, String urlStr) {
        File dir = new File(ctx.getCacheDir(), "iptv_logos");
        if (!dir.exists()) dir.mkdirs();
        String key = sha256Hex(urlStr);
        File diskFile = new File(dir, "logo_" + key + ".img");
        if (diskFile.exists() && diskFile.length() > 16) {
            Bitmap b = decodeBoundedFile(diskFile.getAbsolutePath());
            if (b != null) return b;
        }
        HttpURLConnection conn = null;
        try {
            String current = urlStr;
            int code = -1;
            for (int hop = 0; hop < 3; hop++) {
                String lo = current.toLowerCase(Locale.US);
                if (!lo.startsWith("http://") && !lo.startsWith("https://")) return null;
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                String ref = lo.contains("lyngsat") ? "https://www.lyngsat.com/"
                        : (lo.contains("wikimedia") ? "https://commons.wikimedia.org/"
                        : ((lo.contains("wikia") || lo.contains("fandom")) ? "https://www.fandom.com/"
                        : "https://google.com/"));
                conn.setRequestProperty("Referer", ref);
                code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    conn = null;
                    if (loc == null || loc.isEmpty()) return null;
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                break;
            }
            if (conn == null || code < 200 || code >= 300) return null;

            ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            try (InputStream in = conn.getInputStream()) {
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                    total += n;
                    if (total > 2 * 1024 * 1024) return null; // safety cap 2MB per logo
                }
            }
            byte[] bytes = bos.toByteArray();
            Bitmap bmp = decodeBoundedBytes(bytes);
            if (bmp != null) {
                File tmp = new File(dir, "logo_" + key + "." + Thread.currentThread().getId() + ".tmp");
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    fos.write(bytes);
                    fos.flush();
                } catch (Throwable ignored) {}
                if (!tmp.renameTo(diskFile)) {
                    tmp.delete();
                }
            }
            return bmp;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private static Bitmap decodeBoundedFile(String path) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            opts.inSampleSize = calcSample(opts.outWidth, opts.outHeight);
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeBoundedBytes(byte[] bytes) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            opts.inSampleSize = calcSample(opts.outWidth, opts.outHeight);
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int calcSample(int w, int h) {
        int sample = 1;
        while ((w / sample) > MAX_DIM_PX || (h / sample) > MAX_DIM_PX) {
            sample *= 2;
        }
        return sample;
    }
}
