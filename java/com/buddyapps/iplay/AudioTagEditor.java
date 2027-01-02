package com.buddyapps.iplay;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.media.MediaMetadataRetriever;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure-Java audio metadata & embedded cover art editor (Issue #65).
 * - Reads & writes real ID3v2.3 tags + APIC cover art directly in writable MP3 files
 *   while preserving unrelated frames (lyrics, year, track #, genre, etc.).
 * - Safely falls back to iPlay's local override store on Android Scoped Storage
 *   read-only paths or non-MP3 containers (M4A/FLAC/OGG/WAV) so edits always
 *   persist cleanly across Now Playing, CoverFlow, Mini Player & Queue.
 * - Provides MediaStore-compatible cover art export to Pictures/iPlay Covers/.
 */
public final class AudioTagEditor {

    private static final String PREFS = "iplay_tag_overrides";
    private static final String COVERS_DIR = "custom_covers";

    private static final Set<String> REPLACED_FRAMES = new HashSet<>(Arrays.asList(
            "TIT2", "TPE1", "TALB", "APIC", "TT2", "TP1", "TAL", "PIC"
    ));

    private AudioTagEditor() {}

    public static final class TagData {
        public String title = "";
        public String artist = "";
        public String album = "";
        public byte[] coverBytes = null;
        public String coverMime = "image/jpeg";
        public boolean coverCleared = false;
        public String filePath = "";
        public String formatLabel = "AUDIO";
        public boolean mp3Writable = false;
        public boolean fromOverride = false;
    }

    public static final class SaveResult {
        public boolean ok;
        public boolean wroteToFile;
        public String message;

        SaveResult(boolean ok, boolean wroteToFile, String message) {
            this.ok = ok;
            this.wroteToFile = wroteToFile;
            this.message = message;
        }
    }

    // ---------- Override helpers (used by ThumbnailLoader / Service / UI) ----------

    private static String uriKey(String uriStr) {
        if (uriStr == null) return "empty";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(uriStr.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
            return sb.toString();
        } catch (Throwable t) {
            return String.valueOf(uriStr.hashCode());
        }
    }

    private static File coverOverrideFile(Context ctx, String uriStr) {
        File dir = new File(ctx.getFilesDir(), COVERS_DIR);
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, uriKey(uriStr) + ".jpg");
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean hasOverride(Context ctx, String uriStr) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return false;
        SharedPreferences p = prefs(ctx);
        String k = uriKey(uriStr);
        return p.contains("t_" + k)
                || p.contains("a_" + k)
                || p.contains("al_" + k)
                || p.contains("c_" + k);
    }

    public static String getOverrideTitle(Context ctx, String uriStr, String fallback) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return fallback;
        String k = "t_" + uriKey(uriStr);
        if (!prefs(ctx).contains(k)) return fallback;
        String v = prefs(ctx).getString(k, null);
        return (v != null && !v.isEmpty()) ? v : fallback;
    }

    public static String getOverrideArtist(Context ctx, String uriStr, String fallback) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return fallback;
        String k = "a_" + uriKey(uriStr);
        if (!prefs(ctx).contains(k)) return fallback;
        String v = prefs(ctx).getString(k, null);
        return (v != null && !v.isEmpty()) ? v : fallback;
    }

    public static String getOverrideAlbum(Context ctx, String uriStr, String fallback) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return fallback;
        String k = "al_" + uriKey(uriStr);
        if (!prefs(ctx).contains(k)) return fallback;
        String v = prefs(ctx).getString(k, null);
        return (v != null) ? v : fallback;
    }

    public static boolean isCoverCleared(Context ctx, String uriStr) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return false;
        return "CLEARED".equals(prefs(ctx).getString("c_" + uriKey(uriStr), ""));
    }

    public static Bitmap loadOverrideCover(Context ctx, String uriStr, int targetDim) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return null;
        if (!"CUSTOM".equals(prefs(ctx).getString("c_" + uriKey(uriStr), ""))) return null;
        File f = coverOverrideFile(ctx, uriStr);
        if (!f.exists() || f.length() == 0) return null;
        try {
            byte[] bytes = readAllFile(f);
            return decodeSampledBytes(bytes, targetDim);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void clearOverride(Context ctx, String uriStr) {
        if (ctx == null || uriStr == null || uriStr.isEmpty()) return;
        String k = uriKey(uriStr);
        prefs(ctx).edit()
                .remove("t_" + k)
                .remove("a_" + k)
                .remove("al_" + k)
                .remove("c_" + k)
                .apply();
        try {
            File f = coverOverrideFile(ctx, uriStr);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}
    }

    private static void saveOverride(Context ctx, String uriStr, String title, String artist, String album,
                                     byte[] coverBytes, boolean coverChanged, boolean coverCleared) {
        String k = uriKey(uriStr);
        SharedPreferences.Editor ed = prefs(ctx).edit();
        ed.putString("t_" + k, title != null ? title : "");
        ed.putString("a_" + k, artist != null ? artist : "");
        ed.putString("al_" + k, album != null ? album : "");
        File f = coverOverrideFile(ctx, uriStr);
        if (coverCleared) {
            ed.putString("c_" + k, "CLEARED");
            if (f.exists()) f.delete();
        } else if (coverChanged && coverBytes != null && coverBytes.length > 0) {
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(coverBytes);
                ed.putString("c_" + k, "CUSTOM");
            } catch (Throwable ignored) {}
        }
        ed.apply();
    }

    // ---------- Path Resolution ----------

    @SuppressWarnings("deprecation")
    public static String resolvePathFromUri(Context ctx, Uri uri) {
        if (uri == null) return "";
        if ("file".equalsIgnoreCase(uri.getScheme())) {
            String p = uri.getPath();
            return p != null ? p : "";
        }
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            Cursor c = null;
            try {
                c = ctx.getContentResolver().query(uri,
                        new String[]{MediaStore.MediaColumns.DATA}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String p = c.getString(0);
                    if (p != null && !p.isEmpty()) return p;
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) try { c.close(); } catch (Throwable ignored) {}
            }
        }
        return "";
    }

    private static String detectFormatLabel(String path, Uri uri) {
        String src = (path != null && !path.isEmpty()) ? path : (uri != null ? uri.toString() : "");
        String low = src.toLowerCase(Locale.US);
        if (low.endsWith(".mp3")) return "MP3";
        if (low.endsWith(".flac")) return "FLAC";
        if (low.endsWith(".m4a") || low.endsWith(".mp4") || low.endsWith(".aac")) return "M4A";
        if (low.endsWith(".ogg") || low.endsWith(".opus")) return "OGG";
        if (low.endsWith(".wav")) return "WAV";
        return "AUDIO";
    }

    // ---------- Reading Tags ----------

    public static TagData readTags(Context ctx, Uri uri, String fallbackTitle, String fallbackArtist) {
        TagData td = new TagData();
        String uriStr = uri != null ? uri.toString() : "";
        td.title = fallbackTitle != null ? fallbackTitle : "";
        td.artist = fallbackArtist != null ? fallbackArtist : "";
        td.filePath = resolvePathFromUri(ctx, uri);
        td.formatLabel = detectFormatLabel(td.filePath, uri);
        if (!td.filePath.isEmpty()) {
            File f = new File(td.filePath);
            td.mp3Writable = f.exists() && f.isFile() && f.canWrite()
                    && td.filePath.toLowerCase(Locale.US).endsWith(".mp3");
        }

        // 1. Try ID3v2 parser directly on MP3 files for cleanest tag & cover extraction
        if (!td.filePath.isEmpty() && td.filePath.toLowerCase(Locale.US).endsWith(".mp3")) {
            File f = new File(td.filePath);
            if (f.exists() && f.canRead()) {
                try {
                    parseId3v2File(f, td);
                } catch (Throwable ignored) {}
            }
        }

        // 2. Supplement missing fields / cover via MediaMetadataRetriever
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            if (!td.filePath.isEmpty() && new File(td.filePath).canRead()) {
                mmr.setDataSource(td.filePath);
            } else if (uri != null) {
                mmr.setDataSource(ctx, uri);
            }
            if (td.title.isEmpty()) {
                String t = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                if (t != null && !t.trim().isEmpty()) td.title = t.trim();
            }
            if (td.artist.isEmpty() || "Unknown Artist".equalsIgnoreCase(td.artist)) {
                String a = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                if (a != null && !a.trim().isEmpty()) td.artist = a.trim();
            }
            if (td.album.isEmpty()) {
                String al = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
                if (al != null && !al.trim().isEmpty()) td.album = al.trim();
            }
            if (td.coverBytes == null) {
                byte[] pic = mmr.getEmbeddedPicture();
                if (pic != null && pic.length > 0) {
                    td.coverBytes = pic;
                    td.coverMime = guessImageMime(pic);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { mmr.release(); } catch (Throwable ignored) {}
        }

        // 3. Apply any saved iPlay override on top
        if (hasOverride(ctx, uriStr)) {
            td.fromOverride = true;
            td.title = getOverrideTitle(ctx, uriStr, td.title);
            td.artist = getOverrideArtist(ctx, uriStr, td.artist);
            td.album = getOverrideAlbum(ctx, uriStr, td.album);
            String cState = prefs(ctx).getString("c_" + uriKey(uriStr), "");
            if ("CLEARED".equals(cState)) {
                td.coverBytes = null;
                td.coverCleared = true;
            } else if ("CUSTOM".equals(cState)) {
                File cf = coverOverrideFile(ctx, uriStr);
                if (cf.exists() && cf.length() > 0) {
                    try {
                        td.coverBytes = readAllFile(cf);
                        td.coverMime = "image/jpeg";
                        td.coverCleared = false;
                    } catch (Throwable ignored) {}
                }
            }
        }
        return td;
    }

    // ---------- Writing Tags ----------

    public static SaveResult saveTags(Context ctx, Uri uri, String title, String artist, String album,
                                      byte[] newCoverJpeg, boolean coverChanged, boolean coverCleared) {
        if (ctx == null || uri == null) {
            return new SaveResult(false, false, "Invalid track URI");
        }
        String uriStr = uri.toString();
        String path = resolvePathFromUri(ctx, uri);
        String cleanTitle = title != null ? title.trim() : "";
        String cleanArtist = artist != null ? artist.trim() : "";
        String cleanAlbum = album != null ? album.trim() : "";

        boolean isMp3 = path.toLowerCase(Locale.US).endsWith(".mp3");
        boolean wroteFile = false;

        if (isMp3) {
            File target = new File(path);
            if (target.exists() && target.isFile() && target.canWrite()) {
                try {
                    wroteFile = writeId3v2ToFile(target, cleanTitle, cleanArtist, cleanAlbum,
                            newCoverJpeg, coverChanged, coverCleared);
                } catch (Throwable ignored) {
                    wroteFile = false;
                }
            }
            if (!wroteFile && "content".equalsIgnoreCase(uri.getScheme())) {
                try {
                    wroteFile = writeId3v2ViaUri(ctx, uri, cleanTitle, cleanArtist, cleanAlbum,
                            newCoverJpeg, coverChanged, coverCleared);
                } catch (Throwable ignored) {
                    wroteFile = false;
                }
            }
        }

        // Always persist local override so edited Title/Artist/Album/Cover stay visible
        // immediately across iPlay even if Android MediaStore caches stale metadata.
        saveOverride(ctx, uriStr, cleanTitle, cleanArtist, cleanAlbum,
                newCoverJpeg, coverChanged, coverCleared);

        if (wroteFile) {
            if ("content".equalsIgnoreCase(uri.getScheme())) {
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Audio.Media.TITLE, cleanTitle);
                    cv.put(MediaStore.Audio.Media.ARTIST, cleanArtist);
                    cv.put(MediaStore.Audio.Media.ALBUM, cleanAlbum);
                    ctx.getContentResolver().update(uri, cv, null, null);
                } catch (Throwable ignored) {}
            }
            if (!path.isEmpty()) {
                try {
                    MediaScannerConnection.scanFile(ctx.getApplicationContext(),
                            new String[]{path}, null, null);
                } catch (Throwable ignored) {}
            }
            return new SaveResult(true, true, "Tags & cover saved to file");
        } else {
            String msg = isMp3
                    ? "Saved in iPlay (file is read-only under Android storage)"
                    : "Saved in iPlay (embedded write is MP3-only)";
            return new SaveResult(true, false, msg);
        }
    }

    // ---------- ID3v2 Reader / Writer (Pure Java) ----------

    private static int readSyncSafe(byte[] b, int off) {
        return ((b[off] & 0x7F) << 21) | ((b[off + 1] & 0x7F) << 14)
                | ((b[off + 2] & 0x7F) << 7) | (b[off + 3] & 0x7F);
    }

    private static int readIntBE(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static void writeSyncSafe(byte[] b, int off, int v) {
        b[off] = (byte) ((v >> 21) & 0x7F);
        b[off + 1] = (byte) ((v >> 14) & 0x7F);
        b[off + 2] = (byte) ((v >> 7) & 0x7F);
        b[off + 3] = (byte) (v & 0x7F);
    }

    private static void writeIntBE(OutputStream os, int v) throws Exception {
        os.write((v >> 24) & 0xFF);
        os.write((v >> 16) & 0xFF);
        os.write((v >> 8) & 0xFF);
        os.write(v & 0xFF);
    }

    private static void parseId3v2File(File f, TagData td) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] hdr = new byte[10];
            if (readExact(fis, hdr, 0, 10) < 10) return;
            if (hdr[0] != 'I' || hdr[1] != 'D' || hdr[2] != '3') return;
            int major = hdr[3] & 0xFF;
            int flags = hdr[5] & 0xFF;
            int tagSize = readSyncSafe(hdr, 6);
            if (tagSize <= 0 || tagSize > 24 * 1024 * 1024) return;
            byte[] tagData = new byte[tagSize];
            if (readExact(fis, tagData, 0, tagSize) < tagSize) return;

            int pos = 0;
            if ((flags & 0x40) != 0 && major >= 3 && tagData.length >= 4) {
                // Skip extended header
                int extSize = (major == 4) ? readSyncSafe(tagData, 0) : readIntBE(tagData, 0) + 4;
                if (extSize > 0 && extSize < tagData.length) pos += extSize;
            }
            if (major == 2) {
                parseId3v22Frames(tagData, pos, td);
                return;
            }
            while (pos + 10 <= tagData.length) {
                if (tagData[pos] == 0) break;
                String id = new String(tagData, pos, 4, StandardCharsets.ISO_8859_1);
                int fSize = (major == 4) ? readSyncSafe(tagData, pos + 4) : readIntBE(tagData, pos + 4);
                pos += 10;
                if (fSize <= 0 || pos + fSize > tagData.length) break;
                if ("TIT2".equals(id)) td.title = decodeTextFrame(tagData, pos, fSize);
                else if ("TPE1".equals(id)) td.artist = decodeTextFrame(tagData, pos, fSize);
                else if ("TALB".equals(id)) td.album = decodeTextFrame(tagData, pos, fSize);
                else if ("APIC".equals(id) && td.coverBytes == null) {
                    byte[] pic = decodeApicFrame(tagData, pos, fSize, td);
                    if (pic != null && pic.length > 0) td.coverBytes = pic;
                }
                pos += fSize;
            }
        }
    }

    private static void parseId3v22Frames(byte[] tagData, int pos, TagData td) {
        while (pos + 6 <= tagData.length) {
            if (tagData[pos] == 0) break;
            String id = new String(tagData, pos, 3, StandardCharsets.ISO_8859_1);
            int fSize = ((tagData[pos + 3] & 0xFF) << 16)
                    | ((tagData[pos + 4] & 0xFF) << 8) | (tagData[pos + 5] & 0xFF);
            pos += 6;
            if (fSize <= 0 || pos + fSize > tagData.length) break;
            if ("TT2".equals(id)) td.title = decodeTextFrame(tagData, pos, fSize);
            else if ("TP1".equals(id)) td.artist = decodeTextFrame(tagData, pos, fSize);
            else if ("TAL".equals(id)) td.album = decodeTextFrame(tagData, pos, fSize);
            pos += fSize;
        }
    }

    private static String decodeTextFrame(byte[] data, int off, int len) {
        if (len <= 1) return "";
        int enc = data[off] & 0xFF;
        int start = off + 1;
        int n = len - 1;
        Charset cs;
        if (enc == 0) cs = StandardCharsets.ISO_8859_1;
        else if (enc == 1) cs = Charset.forName("UTF-16");
        else if (enc == 2) cs = StandardCharsets.UTF_16BE;
        else cs = StandardCharsets.UTF_8;
        String s = new String(data, start, n, cs);
        int z = s.indexOf('\0');
        if (z >= 0) s = s.substring(0, z);
        return s.trim();
    }

    private static byte[] decodeApicFrame(byte[] data, int off, int len, TagData td) {
        if (len < 4) return null;
        int enc = data[off] & 0xFF;
        int p = off + 1;
        int end = off + len;
        int mimeStart = p;
        while (p < end && data[p] != 0) p++;
        String mime = new String(data, mimeStart, p - mimeStart, StandardCharsets.ISO_8859_1);
        if (p >= end) return null;
        p++; // skip null terminator of MIME
        if (p >= end) return null;
        p++; // skip picture type byte
        // skip description (null-terminated)
        if (enc == 1 || enc == 2) {
            while (p + 1 < end && !(data[p] == 0 && data[p + 1] == 0)) p += 2;
            p += 2;
        } else {
            while (p < end && data[p] != 0) p++;
            p++;
        }
        if (p >= end) return null;
        if (mime != null && !mime.isEmpty()) td.coverMime = mime;
        return Arrays.copyOfRange(data, p, end);
    }

    private static byte[] buildId3v23TagBytes(byte[] existingAudioTag, int existingMajor, int existingFlags,
                                              String title, String artist, String album,
                                              byte[] newCoverJpeg, boolean coverChanged, boolean coverCleared) throws Exception {
        ByteArrayOutputStream frames = new ByteArrayOutputStream();
        byte[] preservedApic = null;

        // Preserve unrelated frames from existing ID3v2.3/v2.4 tag (plus existing APIC if cover unchanged)
        if (existingAudioTag != null && existingAudioTag.length > 0 && (existingMajor == 3 || existingMajor == 4)) {
            int pos = 0;
            if ((existingFlags & 0x40) != 0 && existingAudioTag.length >= 4) {
                int extSize = (existingMajor == 4) ? readSyncSafe(existingAudioTag, 0) : readIntBE(existingAudioTag, 0) + 4;
                if (extSize > 0 && extSize < existingAudioTag.length) pos += extSize;
            }
            while (pos + 10 <= existingAudioTag.length) {
                if (existingAudioTag[pos] == 0) break;
                String id = new String(existingAudioTag, pos, 4, StandardCharsets.ISO_8859_1);
                int fSize = (existingMajor == 4) ? readSyncSafe(existingAudioTag, pos + 4) : readIntBE(existingAudioTag, pos + 4);
                int flag1 = existingAudioTag[pos + 8] & 0xFF;
                int flag2 = existingAudioTag[pos + 9] & 0xFF;
                pos += 10;
                if (fSize <= 0 || pos + fSize > existingAudioTag.length) break;
                if ("APIC".equals(id)) {
                    if (!coverChanged && !coverCleared && preservedApic == null) {
                        preservedApic = Arrays.copyOfRange(existingAudioTag, pos, pos + fSize);
                    }
                } else if (!REPLACED_FRAMES.contains(id) && validFrameId(id)) {
                    frames.write(id.getBytes(StandardCharsets.ISO_8859_1));
                    writeIntBE(frames, fSize);
                    frames.write(flag1);
                    frames.write(flag2);
                    frames.write(existingAudioTag, pos, fSize);
                }
                pos += fSize;
            }
        }

        // Write updated text frames in UTF-16LE with BOM (broadest player compatibility)
        if (title != null && !title.isEmpty()) writeTextFrame(frames, "TIT2", title);
        if (artist != null && !artist.isEmpty()) writeTextFrame(frames, "TPE1", artist);
        if (album != null && !album.isEmpty()) writeTextFrame(frames, "TALB", album);

        // Write cover frame
        if (!coverCleared) {
            if (coverChanged && newCoverJpeg != null && newCoverJpeg.length > 0) {
                writeApicFrame(frames, newCoverJpeg);
            } else if (preservedApic != null && preservedApic.length > 0) {
                frames.write("APIC".getBytes(StandardCharsets.ISO_8859_1));
                writeIntBE(frames, preservedApic.length);
                frames.write(0);
                frames.write(0);
                frames.write(preservedApic);
            }
        }

        byte[] body = frames.toByteArray();
        byte[] out = new byte[10 + body.length];
        out[0] = 'I';
        out[1] = 'D';
        out[2] = '3';
        out[3] = 3; // ID3v2.3
        out[4] = 0;
        out[5] = 0;
        writeSyncSafe(out, 6, body.length);
        System.arraycopy(body, 0, out, 10, body.length);
        return out;
    }

    private static boolean validFrameId(String id) {
        if (id.length() != 4) return false;
        for (int i = 0; i < 4; i++) {
            char c = id.charAt(i);
            if (!((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9'))) return false;
        }
        return true;
    }

    private static void writeTextFrame(OutputStream out, String id, String value) throws Exception {
        byte[] strBytes = value.getBytes(StandardCharsets.UTF_16LE);
        int payloadLen = 1 + 2 + strBytes.length; // encoding + BOM + UTF-16LE chars
        out.write(id.getBytes(StandardCharsets.ISO_8859_1));
        writeIntBE(out, payloadLen);
        out.write(0);
        out.write(0);
        out.write(0x01); // UTF-16 with BOM
        out.write(0xFF);
        out.write(0xFE);
        out.write(strBytes);
    }

    private static void writeApicFrame(OutputStream out, byte[] jpegBytes) throws Exception {
        byte[] mime = "image/jpeg".getBytes(StandardCharsets.ISO_8859_1);
        int payloadLen = 1 + mime.length + 1 + 1 + 1 + jpegBytes.length;
        out.write("APIC".getBytes(StandardCharsets.ISO_8859_1));
        writeIntBE(out, payloadLen);
        out.write(0);
        out.write(0);
        out.write(0x00); // ISO-8859-1 description
        out.write(mime);
        out.write(0x00); // null term MIME
        out.write(0x03); // Front cover
        out.write(0x00); // empty description
        out.write(jpegBytes);
    }

    private static boolean writeId3v2ToFile(File target, String title, String artist, String album,
                                             byte[] newCoverJpeg, boolean coverChanged, boolean coverCleared) throws Exception {
        byte[] existingTag = null;
        int major = 0, flags = 0;
        long audioOffset = 0;

        try (FileInputStream fis = new FileInputStream(target)) {
            byte[] hdr = new byte[10];
            if (readExact(fis, hdr, 0, 10) == 10 && hdr[0] == 'I' && hdr[1] == 'D' && hdr[2] == '3') {
                major = hdr[3] & 0xFF;
                flags = hdr[5] & 0xFF;
                int size = readSyncSafe(hdr, 6);
                if (size > 0 && size <= 24 * 1024 * 1024) {
                    existingTag = new byte[size];
                    if (readExact(fis, existingTag, 0, size) == size) {
                        audioOffset = 10L + size;
                    }
                }
            }
        }

        byte[] newHeader = buildId3v23TagBytes(existingTag, major, flags,
                title, artist, album, newCoverJpeg, coverChanged, coverCleared);

        File tmp = new File(target.getParentFile(), "." + target.getName() + ".iplay.tmp");
        try (FileInputStream fis = new FileInputStream(target);
             FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(newHeader);
            if (audioOffset > 0) skipFully(fis, audioOffset);
            byte[] buf = new byte[32768];
            int n;
            while ((n = fis.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
            fos.flush();
        } catch (Exception e) {
            if (tmp.exists()) tmp.delete();
            throw e;
        }

        if (tmp.length() < newHeader.length) {
            tmp.delete();
            return false;
        }
        if (tmp.renameTo(target)) return true;

        // Fallback copy overwrite if renameTo fails across FS quirk
        try (FileInputStream fis = new FileInputStream(tmp);
             FileOutputStream fos = new FileOutputStream(target, false)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        } finally {
            tmp.delete();
        }
        return true;
    }

    private static boolean writeId3v2ViaUri(Context ctx, Uri uri, String title, String artist, String album,
                                            byte[] newCoverJpeg, boolean coverChanged, boolean coverCleared) throws Exception {
        ContentResolver cr = ctx.getContentResolver();
        File tmp = new File(ctx.getCacheDir(), "iplay_tag_rw.tmp");
        try {
            try (InputStream is = cr.openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(tmp)) {
                if (is == null) return false;
                byte[] buf = new byte[32768];
                int n;
                while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
            }
            if (!writeId3v2ToFile(tmp, title, artist, album, newCoverJpeg, coverChanged, coverCleared)) {
                return false;
            }
            try (ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "rwt")) {
                if (pfd == null) return false;
                try (FileInputStream fis = new FileInputStream(tmp);
                     FileOutputStream fos = new FileOutputStream(pfd.getFileDescriptor())) {
                    fos.getChannel().truncate(0);
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.flush();
                }
            }
            return true;
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }

    // ---------- Export Cover Art ----------

    public static String exportCoverToGallery(Context ctx, Bitmap bitmap, String suggestedTitle) {
        if (ctx == null || bitmap == null || bitmap.isRecycled()) return null;
        String safe = (suggestedTitle == null ? "iplay_cover" : suggestedTitle)
                .replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safe.length() > 36) safe = safe.substring(0, 36);
        String fileName = safe + "_" + (System.currentTimeMillis() % 100000) + ".jpg";

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/iPlay Covers");
                cv.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri outUri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (outUri == null) return null;
                try (OutputStream os = ctx.getContentResolver().openOutputStream(outUri)) {
                    if (os == null) return null;
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 94, os);
                }
                cv.clear();
                cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                ctx.getContentResolver().update(outUri, cv, null, null);
                return "Pictures/iPlay Covers/" + fileName;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "iPlay Covers");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 94, fos);
                }
                MediaScannerConnection.scanFile(ctx.getApplicationContext(),
                        new String[]{out.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
                return out.getAbsolutePath();
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ---------- Bitmap / IO Helpers ----------

    public static Bitmap decodeSampledBytes(byte[] bytes, int maxDim) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            int sample = 1;
            int maxSrc = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSrc / sample > maxDim * 2 && sample < 32) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Bitmap decodeSampledUri(Context ctx, Uri uri, int maxDim) {
        if (ctx == null || uri == null) return null;
        // 1. Primary path: read bytes and decode with safe downsampling
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is != null) {
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = is.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                    total += n;
                    if (total > 24 * 1024 * 1024) break;
                }
                Bitmap b = decodeSampledBytes(bos.toByteArray(), maxDim);
                if (b != null) return b;
            }
        } catch (Throwable ignored) {}

        // 2. Fallback on Android 9+: ImageDecoder handles WebP/HEIF/provider quirks cleanly
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                ImageDecoder.Source src = ImageDecoder.createSource(ctx.getContentResolver(), uri);
                final int target = Math.max(256, maxDim);
                return ImageDecoder.decodeBitmap(src, (decoder, info, source) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w = info.getSize().getWidth();
                    int h = info.getSize().getHeight();
                    int mx = Math.max(w, h);
                    if (mx > target) {
                        float sc = (float) target / mx;
                        decoder.setTargetSize(Math.max(1, Math.round(w * sc)), Math.max(1, Math.round(h * sc)));
                    }
                });
            } catch (Throwable ignored) {}
        }

        // 3. Final fallback: direct stream decode
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static byte[] compressBitmapToJpeg(Bitmap bmp, int maxSquareDim, int quality) {
        if (bmp == null || bmp.isRecycled()) return null;
        Bitmap work = bmp;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (maxSquareDim > 0 && Math.max(w, h) > maxSquareDim) {
            float sc = (float) maxSquareDim / Math.max(w, h);
            int nw = Math.max(1, Math.round(w * sc));
            int nh = Math.max(1, Math.round(h * sc));
            work = Bitmap.createScaledBitmap(bmp, nw, nh, true);
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        work.compress(Bitmap.CompressFormat.JPEG, quality, bos);
        if (work != bmp && !work.isRecycled()) work.recycle();
        return bos.toByteArray();
    }

    private static String guessImageMime(byte[] bytes) {
        if (bytes != null && bytes.length >= 4 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P') {
            return "image/png";
        }
        return "image/jpeg";
    }

    private static byte[] readAllFile(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream((int) Math.min(f.length(), 8 * 1024 * 1024));
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = fis.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > 16 * 1024 * 1024) break;
            }
        }
        return bos.toByteArray();
    }

    private static int readExact(InputStream is, byte[] buf, int off, int len) throws Exception {
        int total = 0;
        while (total < len) {
            int n = is.read(buf, off + total, len - total);
            if (n <= 0) break;
            total += n;
        }
        return total;
    }

    private static void skipFully(InputStream is, long n) throws Exception {
        long rem = n;
        while (rem > 0) {
            long s = is.skip(rem);
            if (s <= 0) {
                if (is.read() < 0) break;
                rem--;
            } else {
                rem -= s;
            }
        }
    }
}
