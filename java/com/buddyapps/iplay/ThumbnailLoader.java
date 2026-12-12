package com.buddyapps.iplay;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Loads and caches video thumbnails and music album artwork asynchronously.
 */
public class ThumbnailLoader {
    private static final int MAX_CACHE_KB = Math.max(16 * 1024,
            Math.min(36 * 1024, (int) (Runtime.getRuntime().maxMemory() / 1024L / 8L)));
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(MAX_CACHE_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };
    private static final Set<String> NO_ART = Collections.synchronizedSet(new HashSet<String>());
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(
            3, 3, 10L, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
    static {
        EXECUTOR.allowCoreThreadTimeOut(true);
    }
    private static volatile boolean paused = false;
    private static volatile boolean flinging = false;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void setPaused(boolean p) {
        paused = p;
    }

    public static void setFlinging(boolean f) {
        flinging = f;
    }

    public static void load(final Context context, final VideoItem item, final ImageView target) {
        loadInternal(context, item, target, null, false);
    }

    public interface ArtLoadedCallback {
        void onArtLoaded(Bitmap bitmap);
    }

    public static void loadFullArt(final Context context, final VideoItem item, final ImageView target) {
        loadInternal(context, item, target, null, true, null);
    }

    public static void loadFullArt(
            final Context context,
            final VideoItem item,
            final ImageView target,
            final ImageView secondaryTarget) {
        loadInternal(context, item, target, secondaryTarget, true, null);
    }

    public static void loadFullArt(
            final Context context,
            final VideoItem item,
            final ImageView target,
            final ImageView secondaryTarget,
            final ArtLoadedCallback callback) {
        loadInternal(context, item, target, secondaryTarget, true, callback);
    }

    private static void loadInternal(
            final Context context,
            final VideoItem item,
            final ImageView target,
            final ImageView secondaryTarget,
            final boolean fullRes) {
        loadInternal(context, item, target, secondaryTarget, fullRes, null);
    }

    private static void loadInternal(
            final Context context,
            final VideoItem item,
            final ImageView target,
            final ImageView secondaryTarget,
            final boolean fullRes,
            final ArtLoadedCallback callback) {
        final String key = (fullRes ? "full:" : "") + item.uriString;
        target.setTag(key);
        if (secondaryTarget != null) secondaryTarget.setTag(key);
        Bitmap cached = CACHE.get(key);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            if (secondaryTarget != null) secondaryTarget.setImageBitmap(cached);
            if (callback != null) callback.onArtLoaded(cached);
            return;
        }
        if (fullRes) {
            // Show fast list thumbnail immediately while full-res loads if available
            Bitmap small = CACHE.get(item.uriString);
            if (small != null && !small.isRecycled()) {
                target.setImageBitmap(small);
                if (secondaryTarget != null) secondaryTarget.setImageBitmap(small);
                if (callback != null) callback.onArtLoaded(small);
            } else {
                target.setImageDrawable(null);
                if (secondaryTarget != null) secondaryTarget.setImageDrawable(null);
                if (callback != null) callback.onArtLoaded(null);
            }
        } else {
            target.setImageDrawable(null);
            if (secondaryTarget != null) secondaryTarget.setImageDrawable(null);
        }
        if ((!fullRes && (paused || flinging)) || NO_ART.contains(key)) return;

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if ((!fullRes && (paused || flinging)) || !key.equals(target.getTag())) return;
                    Bitmap bmp = item.isAudio
                            ? fetchAlbumArt(context.getApplicationContext(), item, fullRes ? 720 : 240)
                            : fetchVideoBitmap(context.getApplicationContext(), item);
                    if (bmp != null && !bmp.isRecycled()) {
                        CACHE.put(key, bmp);
                        final Bitmap finalBmp = bmp;
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!finalBmp.isRecycled()) {
                                    if (key.equals(target.getTag())) {
                                        target.setImageBitmap(finalBmp);
                                        if (callback != null) callback.onArtLoaded(finalBmp);
                                    }
                                    if (secondaryTarget != null && key.equals(secondaryTarget.getTag())) {
                                        secondaryTarget.setImageBitmap(finalBmp);
                                    }
                                }
                            }
                        });
                    } else if (!fullRes) {
                        if (NO_ART.size() > 500) NO_ART.clear();
                        NO_ART.add(key);
                    } else if (callback != null) {
                        MAIN.post(new Runnable() {
                            @Override public void run() {
                                if (key.equals(target.getTag())) callback.onArtLoaded(null);
                            }
                        });
                    }
                } catch (Throwable ignored) {}
            }
        });
    }

    private static int calcSampleSize(int width, int height, int maxDim) {
        int sample = 1;
        if (width <= 0 || height <= 0 || maxDim <= 0) return sample;
        while (width / (sample * 2) >= maxDim && height / (sample * 2) >= maxDim) {
            sample *= 2;
        }
        return sample;
    }

    private static Bitmap scaleBitmapDown(Bitmap src, int maxDim) {
        if (src == null) return null;
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxDim && h <= maxDim) return src;
        try {
            float scale = maxDim / (float) Math.max(w, h);
            Bitmap scaled = Bitmap.createScaledBitmap(
                    src,
                    Math.max(1, Math.round(w * scale)),
                    Math.max(1, Math.round(h * scale)),
                    true);
            if (scaled != src) src.recycle();
            return scaled;
        } catch (Throwable t) {
            return src;
        }
    }

    private static Bitmap decodeBoundedBytes(byte[] data, int maxDim) {
        if (data == null || data.length == 0) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = calcSampleSize(bounds.outWidth, bounds.outHeight, maxDim);
            opts.inPreferredConfig = maxDim <= 360 ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            return scaleBitmapDown(BitmapFactory.decodeByteArray(data, 0, data.length, opts), maxDim);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeBoundedUriStream(ContentResolver cr, Uri uri, int maxDim) {
        InputStream is = null;
        try {
            is = cr.openInputStream(uri);
            if (is == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream(16384);
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
                total += n;
                if (total > 12 * 1024 * 1024) break;
            }
            return decodeBoundedBytes(bos.toByteArray(), maxDim);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (is != null) {
                try { is.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static Bitmap fetchAlbumArt(Context context, VideoItem item, int targetDim) {
        ContentResolver cr = context.getContentResolver();
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            mmr.setDataSource(context, item.getUri());
            byte[] pic = mmr.getEmbeddedPicture();
            if (pic != null && pic.length > 0) {
                Bitmap b = decodeBoundedBytes(pic, targetDim);
                if (b != null) return b;
            }
        } catch (Throwable ignored) {
        } finally {
            try { mmr.release(); } catch (Throwable ignored) {}
        }

        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Bitmap b = cr.loadThumbnail(item.getUri(), new Size(targetDim, targetDim), null);
                if (b != null) return scaleBitmapDown(b, targetDim);
            } catch (Throwable ignored) {}
        }

        long albumId = item.albumId;
        if (albumId <= 0) {
            Cursor c = null;
            try {
                c = cr.query(item.getUri(), new String[]{MediaStore.Audio.Media.ALBUM_ID}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    albumId = c.getLong(0);
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) try { c.close(); } catch (Throwable ignored) {}
            }
        }

        if (albumId > 0) {
            Uri albumArtUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"), albumId);
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    Bitmap b = cr.loadThumbnail(albumArtUri, new Size(targetDim, targetDim), null);
                    if (b != null) return scaleBitmapDown(b, targetDim);
                } catch (Throwable ignored) {}
            }
            Bitmap b = decodeBoundedUriStream(cr, albumArtUri, targetDim);
            if (b != null) return b;
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private static Bitmap fetchVideoBitmap(Context context, VideoItem item) {
        Uri uri = item.getUri();
        boolean isFileUri = "file".equalsIgnoreCase(uri.getScheme());
        ContentResolver cr = context.getContentResolver();
        if (!isFileUri && Build.VERSION.SDK_INT >= 29) {
            try {
                Bitmap b = cr.loadThumbnail(uri, new Size(360, 220), null);
                if (b != null) return scaleBitmapDown(b, 480);
            } catch (Throwable ignored) {}
        }
        try {
            if (!isFileUri && item.id > 0) {
                Bitmap b = MediaStore.Video.Thumbnails.getThumbnail(
                        cr, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null);
                if (b != null) return scaleBitmapDown(b, 480);
            }
        } catch (Throwable ignored) {}
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            if (isFileUri && item.path != null && !item.path.isEmpty()) {
                mmr.setDataSource(item.path);
            } else {
                mmr.setDataSource(context, uri);
            }
            Bitmap raw;
            if (Build.VERSION.SDK_INT >= 27) {
                raw = mmr.getScaledFrameAtTime(
                        1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 320);
            } else {
                raw = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            }
            return scaleBitmapDown(raw, 480);
        } catch (Throwable ignored) {
            return null;
        } finally {
            try { mmr.release(); } catch (Throwable ignored) {}
        }
    }
}
