package com.buddyapps.iplay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Resolves live ICY stream metadata (current track / artist) and track artwork
 * with bounded caching and station-logo fallback for live radio playback.
 */
public final class RadioMetadataHelper {
    private static final Pattern STREAM_TITLE_PAT = Pattern.compile("StreamTitle='(.*?)';");
    private static final Pattern STREAM_URL_PAT = Pattern.compile("StreamUrl='(.*?)';");
    private static final LruCache<String, String> ART_URL_CACHE = new LruCache<>(120);
    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<String, Bitmap>(8 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };

    public static final class TrackMeta {
        public String trackTitle = "";
        public String artist = "";
        public String artworkUrl = "";
    }

    private RadioMetadataHelper() {}

    /** Performs a quick non-disruptive ICY metadata probe on a live audio stream. */
    public static TrackMeta probeIcyMetadata(String streamUrl) {
        if (streamUrl == null || (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://"))) {
            return null;
        }
        String lo = streamUrl.toLowerCase(Locale.US);
        if (lo.contains(".m3u8")) return null;

        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            String current = streamUrl;
            for (int hop = 0; hop < 3; hop++) {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(4500);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                conn.setRequestProperty("Icy-MetaData", "1");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.isEmpty()) return null;
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                break;
            }
            if (conn == null || conn.getResponseCode() < 200 || conn.getResponseCode() >= 400) {
                return null;
            }
            String metaIntHeader = conn.getHeaderField("icy-metaint");
            if (metaIntHeader == null || metaIntHeader.trim().isEmpty()) {
                return null;
            }
            int metaInt = Integer.parseInt(metaIntHeader.trim());
            if (metaInt <= 0 || metaInt > 1024 * 1024) return null;

            in = conn.getInputStream();
            byte[] skipBuf = new byte[4096];
            int remaining = metaInt;
            while (remaining > 0) {
                int r = in.read(skipBuf, 0, Math.min(skipBuf.length, remaining));
                if (r < 0) return null;
                remaining -= r;
            }
            int lenByte = in.read();
            if (lenByte <= 0) return null;
            int metaLen = lenByte * 16;
            byte[] metaBytes = new byte[metaLen];
            int off = 0;
            while (off < metaLen) {
                int r = in.read(metaBytes, off, metaLen - off);
                if (r < 0) break;
                off += r;
            }
            String rawMeta = new String(metaBytes, 0, off, StandardCharsets.UTF_8).replace("\0", "").trim();
            if (rawMeta.isEmpty()) return null;

            String streamTitle = "";
            String streamArt = "";
            Matcher mTitle = STREAM_TITLE_PAT.matcher(rawMeta);
            if (mTitle.find()) streamTitle = mTitle.group(1) != null ? mTitle.group(1).trim() : "";
            Matcher mUrl = STREAM_URL_PAT.matcher(rawMeta);
            if (mUrl.find()) streamArt = mUrl.group(1) != null ? mUrl.group(1).trim() : "";

            if (streamTitle.isEmpty()) return null;
            TrackMeta out = parseNowPlaying(streamTitle);
            if (isImageUrl(streamArt)) out.artworkUrl = streamArt;
            return out;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    public static TrackMeta parseNowPlaying(String rawNowPlaying) {
        TrackMeta out = new TrackMeta();
        if (rawNowPlaying == null) return out;
        String clean = rawNowPlaying.trim();
        if (clean.isEmpty()) return out;
        int sep = clean.indexOf(" - ");
        if (sep > 0 && sep + 3 < clean.length()) {
            out.artist = clean.substring(0, sep).trim();
            out.trackTitle = clean.substring(sep + 3).trim();
        } else {
            out.trackTitle = clean;
        }
        return out;
    }

    public static boolean isImageUrl(String url) {
        if (url == null) return false;
        String lo = url.trim().toLowerCase(Locale.US);
        if (!lo.startsWith("http://") && !lo.startsWith("https://")) return false;
        return lo.contains(".jpg") || lo.contains(".jpeg") || lo.contains(".png")
                || lo.contains(".webp") || lo.contains("artwork") || lo.contains("cover");
    }

    /** Looks up track artwork URL (stream artwork -> iTunes Search cache -> empty). */
    public static String lookupArtworkUrl(String streamArtworkUrl, String artist, String trackTitle) {
        if (streamArtworkUrl != null && !streamArtworkUrl.trim().isEmpty()) {
            return streamArtworkUrl.trim();
        }
        String qArtist = artist != null ? artist.trim() : "";
        String qTrack = trackTitle != null ? trackTitle.trim() : "";
        if (qTrack.isEmpty() || qTrack.length() < 2) return "";
        String queryKey = (qArtist + "|" + qTrack).toLowerCase(Locale.US);
        String cached = ART_URL_CACHE.get(queryKey);
        if (cached != null) return cached;

        String term = qArtist.isEmpty() ? qTrack : (qArtist + " " + qTrack);
        HttpURLConnection conn = null;
        try {
            String api = "https://itunes.apple.com/search?term="
                    + URLEncoder.encode(term, "UTF-8")
                    + "&media=music&entity=song&limit=1";
            conn = (HttpURLConnection) new URL(api).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("User-Agent", "iPlay-Android/10.08");
            if (conn.getResponseCode() == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String ln;
                    while ((ln = br.readLine()) != null) {
                        sb.append(ln);
                        if (sb.length() > 128 * 1024) break;
                    }
                }
                JSONObject root = new JSONObject(sb.toString());
                JSONArray results = root.optJSONArray("results");
                if (results != null && results.length() > 0) {
                    JSONObject item = results.optJSONObject(0);
                    if (item != null) {
                        String art = item.optString("artworkUrl100", "").trim();
                        if (!art.isEmpty()) {
                            art = art.replace("100x100bb", "512x512bb");
                            ART_URL_CACHE.put(queryKey, art);
                            return art;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        ART_URL_CACHE.put(queryKey, "");
        return "";
    }

    public static Bitmap fetchBitmapBounded(String urlStr, int maxPx) {
        if (urlStr == null || urlStr.trim().isEmpty()) return null;
        String cleanUrl = urlStr.trim();
        String lo = cleanUrl.toLowerCase(java.util.Locale.US);
        if (!lo.startsWith("http://") && !lo.startsWith("https://")) return null;
        String cacheKey = maxPx + "|" + cleanUrl;
        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) return cached;

        HttpURLConnection conn = null;
        InputStream is = null;
        try {
            conn = (HttpURLConnection) new URL(cleanUrl).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "iPlay-Android/11.6");
            if (conn.getResponseCode() != 200) return null;
            is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream(16384);
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
                total += n;
                if (total > 4 * 1024 * 1024) return null;
            }
            byte[] data = bos.toByteArray();
            if (data.length == 0) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = maxPx <= 256 ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            if (bmp == null) return null;
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w > maxPx || h > maxPx) {
                float s = maxPx / (float) Math.max(w, h);
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.max(1, Math.round(w * s)),
                        Math.max(1, Math.round(h * s)), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            BITMAP_CACHE.put(cacheKey, bmp);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (is != null) try { is.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
