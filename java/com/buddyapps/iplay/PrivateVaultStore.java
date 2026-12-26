package com.buddyapps.iplay;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

/**
 * PBKDF2-PIN protected private video vault with chunked Android Keystore AES-256-GCM
 * encryption at rest stored strictly inside app-private filesDir.
 */
public class PrivateVaultStore {
    private static final String PREFS = "iplay_private_vault";
    private static final String KEY_PIN_HASH = "pin_hash";
    private static final String KEY_PIN_SALT = "pin_salt";
    private static final String KEY_PIN_ALGO = "pin_algo";
    private static final String KEY_FAIL_COUNT = "pin_fail_count";
    private static final String KEY_LOCKOUT_UNTIL = "pin_lockout_until";
    private static final String KEY_ITEMS = "vault_items_json";
    private static final String VAULT_DIR_NAME = "private_vault";
    private static final String PLAY_CACHE_DIR = "vault_play";
    private static final String ALGO_PBKDF2 = "pbkdf2_v1";
    private static final int PBKDF2_ITERS = 65536;
    private static final String KEYSTORE_ALIAS = "iplay_vault_aes256_gcm";
    private static final byte[] ENC_MAGIC = new byte[]{'I', 'P', 'L', 'V', '1'};
    private static final int CHUNK_PLAIN_BYTES = 256 * 1024;
    private static final int GCM_TAG_BITS = 128;

    private final Context appCtx;
    private final SharedPreferences prefs;

    public PrivateVaultStore(Context context) {
        this.appCtx = context.getApplicationContext();
        this.prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SecretKey getOrCreateVaultKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEYSTORE_ALIAS)) {
            java.security.Key existing = ks.getKey(KEYSTORE_ALIAS, null);
            if (existing instanceof SecretKey) return (SecretKey) existing;
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(false)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    private static byte[] deriveChunkIv(byte[] baseIv, int chunkIndex) {
        byte[] iv = Arrays.copyOf(baseIv, 12);
        iv[8] ^= (byte) ((chunkIndex >>> 24) & 0xFF);
        iv[9] ^= (byte) ((chunkIndex >>> 16) & 0xFF);
        iv[10] ^= (byte) ((chunkIndex >>> 8) & 0xFF);
        iv[11] ^= (byte) (chunkIndex & 0xFF);
        return iv;
    }

    private static boolean isEncryptedVaultFile(File f) {
        if (f == null || !f.exists() || f.length() < ENC_MAGIC.length + 12) return false;
        byte[] hdr = new byte[ENC_MAGIC.length];
        try (FileInputStream fis = new FileInputStream(f)) {
            int r = fis.read(hdr);
            return r == ENC_MAGIC.length && Arrays.equals(hdr, ENC_MAGIC);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Copies plaintext src stream into chunked AES-256-GCM encrypted dst file. Returns plaintext byte count. */
    private static long encryptStreamToFile(InputStream in, File dst) throws Exception {
        SecretKey key = getOrCreateVaultKey();
        byte[] baseIv = new byte[12];
        new SecureRandom().nextBytes(baseIv);
        long totalPlain = 0L;
        byte[] plainBuf = new byte[CHUNK_PLAIN_BYTES];
        int chunkIdx = 0;
        try (FileOutputStream fos = new FileOutputStream(dst)) {
            fos.write(ENC_MAGIC);
            fos.write(baseIv);
            while (true) {
                int filled = 0;
                while (filled < plainBuf.length) {
                    int r = in.read(plainBuf, filled, plainBuf.length - filled);
                    if (r < 0) break;
                    filled += r;
                }
                if (filled <= 0) break;
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, deriveChunkIv(baseIv, chunkIdx++)));
                byte[] enc = c.doFinal(plainBuf, 0, filled);
                fos.write((enc.length >>> 24) & 0xFF);
                fos.write((enc.length >>> 16) & 0xFF);
                fos.write((enc.length >>> 8) & 0xFF);
                fos.write(enc.length & 0xFF);
                fos.write(enc);
                totalPlain += filled;
            }
            fos.flush();
        }
        return totalPlain;
    }

    /** Decrypts either a chunked IPLV1 encrypted vault file or legacy plaintext file to out. Returns plaintext bytes written. */
    private static long decryptVaultFileToStream(File src, OutputStream out) throws Exception {
        if (!isEncryptedVaultFile(src)) {
            long total = 0L;
            byte[] buf = new byte[65536];
            try (FileInputStream fis = new FileInputStream(src)) {
                int n;
                while ((n = fis.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    total += n;
                }
            }
            out.flush();
            return total;
        }
        SecretKey key = getOrCreateVaultKey();
        long totalPlain = 0L;
        byte[] magic = new byte[ENC_MAGIC.length];
        byte[] baseIv = new byte[12];
        byte[] lenBuf = new byte[4];
        int chunkIdx = 0;
        try (FileInputStream fis = new FileInputStream(src)) {
            readFully(fis, magic);
            if (!Arrays.equals(magic, ENC_MAGIC)) throw new IllegalStateException("Bad vault header");
            readFully(fis, baseIv);
            while (true) {
                int first = fis.read();
                if (first < 0) break;
                lenBuf[0] = (byte) first;
                int n = 1;
                while (n < 4) {
                    int r = fis.read(lenBuf, n, 4 - n);
                    if (r <= 0) throw new IllegalStateException("Truncated vault chunk length");
                    n += r;
                }
                int encLen = ((lenBuf[0] & 0xFF) << 24)
                        | ((lenBuf[1] & 0xFF) << 16)
                        | ((lenBuf[2] & 0xFF) << 8)
                        | (lenBuf[3] & 0xFF);
                if (encLen <= 0 || encLen > CHUNK_PLAIN_BYTES + 1024) {
                    throw new IllegalStateException("Invalid vault chunk size");
                }
                byte[] encBuf = new byte[encLen];
                readFully(fis, encBuf);
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, deriveChunkIv(baseIv, chunkIdx++)));
                byte[] plain = c.doFinal(encBuf);
                out.write(plain);
                totalPlain += plain.length;
            }
        }
        out.flush();
        return totalPlain;
    }

    private static void readFully(InputStream in, byte[] buf) throws Exception {
        int off = 0;
        while (off < buf.length) {
            int r = in.read(buf, off, buf.length - off);
            if (r <= 0) throw new IllegalStateException("Unexpected EOF in vault file");
            off += r;
        }
    }

    /** Creates an app-private temporary decrypted copy for playback when a vault file is encrypted. */
    public File preparePlayableFile(VideoItem vaultItem) {
        if (vaultItem == null || vaultItem.path == null) return null;
        File src = new File(vaultItem.path);
        if (!isInsideVaultDir(src) || !src.exists()) return null;
        if (!isEncryptedVaultFile(src)) return src;
        File playDir = new File(appCtx.getCacheDir(), PLAY_CACHE_DIR);
        if (!playDir.exists()) playDir.mkdirs();
        File nomedia = new File(playDir, ".nomedia");
        if (!nomedia.exists()) {
            try { nomedia.createNewFile(); } catch (Exception ignored) {}
        }
        String name = src.getName();
        File out = new File(playDir, name);
        if (out.exists() && out.length() > 0 && out.lastModified() >= src.lastModified()) {
            return out;
        }
        File tmp = new File(playDir, name + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            decryptVaultFileToStream(src, fos);
        } catch (Throwable t) {
            if (tmp.exists()) tmp.delete();
            return null;
        }
        if (!tmp.renameTo(out)) {
            if (out.exists()) out.delete();
            tmp.renameTo(out);
        }
        return out.exists() ? out : null;
    }

    public static void wipePlaybackCache(Context ctx) {
        if (ctx == null) return;
        File playDir = new File(ctx.getApplicationContext().getCacheDir(), PLAY_CACHE_DIR);
        if (!playDir.exists()) return;
        File[] files = playDir.listFiles();
        if (files != null) {
            for (File f : files) {
                try { f.delete(); } catch (Throwable ignored) {}
            }
        }
    }

    public File getVaultDir() {
        File dir = new File(appCtx.getFilesDir(), VAULT_DIR_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File nomedia = new File(dir, ".nomedia");
        if (!nomedia.exists()) {
            try { nomedia.createNewFile(); } catch (Exception ignored) {}
        }
        return dir;
    }

    private boolean isInsideVaultDir(File file) {
        if (file == null) return false;
        try {
            String base = getVaultDir().getCanonicalPath() + File.separator;
            return file.getCanonicalPath().startsWith(base);
        } catch (Exception e) {
            return false;
        }
    }

    private static String sanitizeFileName(String name, String fallback) {
        String s = (name != null ? name.trim() : "");
        s = s.replace('\\', '_').replace('/', '_').replace("..", "_");
        s = s.replaceAll("[\\x00-\\x1F:*?\"<>|]", "_").trim();
        return s.isEmpty() ? fallback : s;
    }

    public static boolean isValidFourDigitPin(String pin) {
        if (pin == null || pin.length() != 4) return false;
        for (int i = 0; i < 4; i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public boolean hasPin() {
        return !prefs.getString(KEY_PIN_HASH, "").isEmpty()
                && !prefs.getString(KEY_PIN_SALT, "").isEmpty();
    }

    public long getLockoutRemainingMs() {
        long until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L);
        long rem = until - System.currentTimeMillis();
        return rem > 0L ? rem : 0L;
    }

    public boolean setPin(String fourDigits) {
        if (!isValidFourDigitPin(fourDigits)) return false;
        String salt = generateSaltHex();
        String hash = hashPinPbkdf2(salt, fourDigits);
        if (hash == null || hash.isEmpty()) return false;
        return prefs.edit()
                .putString(KEY_PIN_SALT, salt)
                .putString(KEY_PIN_HASH, hash)
                .putString(KEY_PIN_ALGO, ALGO_PBKDF2)
                .putInt(KEY_FAIL_COUNT, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .commit();
    }

    public boolean verifyPin(String fourDigits) {
        if (!isValidFourDigitPin(fourDigits) || !hasPin()) return false;
        if (getLockoutRemainingMs() > 0L) return false;
        String salt = prefs.getString(KEY_PIN_SALT, "");
        String expected = prefs.getString(KEY_PIN_HASH, "");
        String algo = prefs.getString(KEY_PIN_ALGO, "");
        boolean isLegacy = !ALGO_PBKDF2.equals(algo);
        String actual = isLegacy ? hashPinLegacy(salt, fourDigits) : hashPinPbkdf2(salt, fourDigits);
        if (actual == null || actual.isEmpty() || expected.length() != actual.length()) {
            recordPinFailure();
            return false;
        }
        int diff = 0;
        for (int i = 0; i < expected.length(); i++) {
            diff |= expected.charAt(i) ^ actual.charAt(i);
        }
        if (diff == 0) {
            prefs.edit().putInt(KEY_FAIL_COUNT, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).apply();
            if (isLegacy) {
                setPin(fourDigits); // transparently upgrade legacy SHA-256 hash to PBKDF2
            }
            return true;
        }
        recordPinFailure();
        return false;
    }

    private void recordPinFailure() {
        int fails = prefs.getInt(KEY_FAIL_COUNT, 0) + 1;
        SharedPreferences.Editor ed = prefs.edit().putInt(KEY_FAIL_COUNT, fails);
        if (fails >= 5) {
            long penaltySec = Math.min(300L, 15L * (1L << Math.min(5, fails - 5)));
            ed.putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + penaltySec * 1000L);
        }
        ed.apply();
    }

    private static String generateSaltHex() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static String hashPinPbkdf2(String salt, String pin) {
        try {
            PBEKeySpec spec = new PBEKeySpec(
                    pin.toCharArray(),
                    (salt + ":iplay_vault").getBytes(StandardCharsets.UTF_8),
                    PBKDF2_ITERS, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] dig = skf.generateSecret(spec).getEncoded();
            spec.clearPassword();
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) {
                sb.append(String.format(Locale.US, "%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return null; // fail closed — never store or compare plaintext PIN
        }
    }

    private static String hashPinLegacy(String salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest((salt + ":iplay:" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) {
                sb.append(String.format(Locale.US, "%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public synchronized List<VideoItem> getVaultItems() {
        List<VideoItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_ITEMS, "[]");
        boolean dirty = false;
        try {
            JSONArray arr = new JSONArray(raw);
            JSONArray kept = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) { dirty = true; continue; }
                String path = o.optString("vaultPath", "");
                File f = new File(path);
                if (path.isEmpty() || !isInsideVaultDir(f) || !f.exists() || f.length() <= 0) {
                    dirty = true;
                    continue;
                }
                kept.put(o);
                list.add(fromJson(o, f));
            }
            if (dirty) {
                prefs.edit().putString(KEY_ITEMS, kept.toString()).apply();
            }
        } catch (Exception ignored) {}
        return list;
    }

    public synchronized int getVaultCount() {
        return getVaultItems().size();
    }

    private VideoItem fromJson(JSONObject o, File file) {
        VideoItem v = new VideoItem();
        v.id = 0L;
        v.isAudio = false;
        v.bucketId = PlaylistStore.ID_PRIVATE;
        v.folderName = "Private";
        v.folderPath = file.getParent();
        v.path = file.getAbsolutePath();
        v.uriString = Uri.fromFile(file).toString();
        v.title = o.optString("title", "Private Video");
        v.displayName = o.optString("displayName", file.getName());
        v.durationMs = o.optLong("durationMs", 0L);
        v.sizeBytes = file.length();
        v.dateAddedSec = o.optLong("dateAddedSec", file.lastModified() / 1000L);
        v.dateModifiedSec = v.dateAddedSec;
        v.width = o.optInt("width", 0);
        v.height = o.optInt("height", 0);
        v.mimeType = o.optString("mimeType", "video/mp4");
        return v;
    }

    /**
     * Copies a public video into internal app-private storage (does NOT register in vault list until committed).
     * Returns null if copy fails.
     */
    public VideoItem prepareVaultCopy(VideoItem src) {
        if (src == null || src.isAudio) return null;
        String id = UUID.randomUUID().toString().replace("-", "");
        String ext = ".mp4";
        if (src.displayName != null) {
            int dot = src.displayName.lastIndexOf('.');
            if (dot >= 0 && dot < src.displayName.length() - 1) {
                String candidate = src.displayName.substring(dot).replaceAll("[^a-zA-Z0-9.]", "");
                if (candidate.startsWith(".") && candidate.length() >= 2 && candidate.length() <= 6 && !candidate.contains("..")) {
                    ext = candidate;
                }
            }
        }
        File dst = new File(getVaultDir(), id + ext);
        InputStream in = null;
        OutputStream out = null;
        try {
            try {
                in = appCtx.getContentResolver().openInputStream(src.getUri());
            } catch (Exception ignored) {}
            if (in == null && src.path != null && !src.path.isEmpty()) {
                File f = new File(src.path);
                if (f.exists()) in = new FileInputStream(f);
            }
            if (in == null) return null;

            long plainSize = -1L;
            try {
                plainSize = encryptStreamToFile(in, dst);
            } catch (Throwable cryptoErr) {
                if (dst.exists()) dst.delete();
                return null;
            }
            if (!dst.exists() || dst.length() <= 0 || plainSize <= 0L) {
                if (dst.exists()) dst.delete();
                return null;
            }
            src.sizeBytes = plainSize;
        } catch (Exception e) {
            if (dst.exists()) dst.delete();
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }

        VideoItem vaultItem = new VideoItem();
        vaultItem.id = 0L;
        vaultItem.isAudio = false;
        vaultItem.uriString = Uri.fromFile(dst).toString();
        vaultItem.path = dst.getAbsolutePath();
        vaultItem.title = (src.title != null && !src.title.isEmpty()) ? src.title : "Private Video";
        vaultItem.displayName = (src.displayName != null && !src.displayName.isEmpty())
                ? src.displayName : (vaultItem.title + ext);
        vaultItem.folderName = "Private";
        vaultItem.folderPath = dst.getParent();
        vaultItem.bucketId = PlaylistStore.ID_PRIVATE;
        vaultItem.durationMs = src.durationMs;
        vaultItem.sizeBytes = dst.length();
        vaultItem.dateAddedSec = System.currentTimeMillis() / 1000L;
        vaultItem.dateModifiedSec = vaultItem.dateAddedSec;
        vaultItem.width = src.width;
        vaultItem.height = src.height;
        vaultItem.mimeType = (src.mimeType != null && !src.mimeType.isEmpty()) ? src.mimeType : "video/mp4";

        if (vaultItem.durationMs <= 0 || vaultItem.width <= 0) {
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            try {
                mmr.setDataSource(dst.getAbsolutePath());
                String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (d != null && vaultItem.durationMs <= 0) vaultItem.durationMs = Long.parseLong(d);
                String w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                if (w != null && h != null) {
                    vaultItem.width = Integer.parseInt(w);
                    vaultItem.height = Integer.parseInt(h);
                }
            } catch (Exception ignored) {
            } finally {
                try { mmr.release(); } catch (Exception ignored) {}
            }
        }
        return vaultItem;
    }

    public synchronized void commitVaultItems(List<VideoItem> items) {
        if (items == null || items.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ITEMS, "[]"));
            for (VideoItem item : items) {
                if (item == null || item.path == null) continue;
                JSONObject o = new JSONObject();
                o.put("vaultPath", item.path);
                o.put("title", item.title != null ? item.title : "Private Video");
                o.put("displayName", item.displayName != null ? item.displayName : "video.mp4");
                o.put("durationMs", item.durationMs);
                o.put("sizeBytes", item.sizeBytes);
                o.put("dateAddedSec", item.dateAddedSec);
                o.put("width", item.width);
                o.put("height", item.height);
                o.put("mimeType", item.mimeType != null ? item.mimeType : "video/mp4");
                arr.put(o);
            }
            prefs.edit().putString(KEY_ITEMS, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    public void discardUncommitted(List<VideoItem> items) {
        if (items == null) return;
        for (VideoItem v : items) {
            if (v != null && v.path != null) {
                File f = new File(v.path);
                if (isInsideVaultDir(f) && f.exists()) f.delete();
            }
        }
    }

    public synchronized boolean deleteVaultItem(VideoItem item) {
        if (item == null || item.path == null) return false;
        File f = new File(item.path);
        if (isInsideVaultDir(f) && f.exists()) f.delete();
        return removePathFromIndex(item.path);
    }

    private synchronized boolean removePathFromIndex(String targetPath) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ITEMS, "[]"));
            JSONArray out = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (targetPath.equals(o.optString("vaultPath", ""))) {
                    removed = true;
                } else {
                    out.put(o);
                }
            }
            prefs.edit().putString(KEY_ITEMS, out.toString()).apply();
            return removed;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Copies a private vault video back into Movies/iPlay on shared storage so it becomes visible again,
     * then removes the vault file and metadata entry.
     */
    @SuppressWarnings("deprecation")
    public boolean restoreToPhoneSync(VideoItem vaultItem) {
        if (vaultItem == null || vaultItem.path == null) return false;
        File src = new File(vaultItem.path);
        if (!isInsideVaultDir(src) || !src.exists() || src.length() <= 0) {
            removePathFromIndex(vaultItem.path);
            return false;
        }
        long expectedLen = src.length();
        String fileName = sanitizeFileName(
                (vaultItem.displayName != null && !vaultItem.displayName.isEmpty())
                        ? vaultItem.displayName : src.getName(),
                "restored_" + System.currentTimeMillis() + ".mp4");
        String mime = (vaultItem.mimeType != null && !vaultItem.mimeType.isEmpty())
                ? vaultItem.mimeType : "video/mp4";

        ContentResolver cr = appCtx.getContentResolver();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Video.Media.MIME_TYPE, mime);
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/iPlay");
            cv.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri inserted = null;
            try {
                inserted = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
                if (inserted == null) return false;
                long written;
                try (OutputStream out = cr.openOutputStream(inserted)) {
                    if (out == null) throw new IllegalStateException("No output stream");
                    written = decryptVaultFileToStream(src, out);
                }
                if (written <= 0L || (!isEncryptedVaultFile(src) && written != expectedLen)) {
                    throw new IllegalStateException("Incomplete restore copy");
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.Video.Media.IS_PENDING, 0);
                int updated = cr.update(inserted, done, null, null);
                if (updated <= 0) {
                    throw new IllegalStateException("Failed to finalize restored media");
                }
                deleteVaultItem(vaultItem);
                MediaRepository.markLibraryDirty();
                return true;
            } catch (Exception e) {
                if (inserted != null) {
                    try { cr.delete(inserted, null, null); } catch (Exception ignored) {}
                }
                return false;
            }
        } else {
            File moviesDir = new File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "iPlay");
            if (!moviesDir.exists()) moviesDir.mkdirs();
            File dst = new File(moviesDir, fileName);
            if (dst.exists()) {
                dst = new File(moviesDir, System.currentTimeMillis() + "_" + fileName);
            }
            try (OutputStream out = new FileOutputStream(dst)) {
                long written = decryptVaultFileToStream(src, out);
                if (written <= 0L || (!isEncryptedVaultFile(src) && written != expectedLen)) {
                    throw new IllegalStateException("Incomplete restore copy");
                }
                MediaScannerConnection.scanFile(
                        appCtx, new String[]{dst.getAbsolutePath()}, new String[]{mime}, null);
                deleteVaultItem(vaultItem);
                MediaRepository.markLibraryDirty();
                return true;
            } catch (Exception e) {
                if (dst.exists()) dst.delete();
                return false;
            }
        }
    }
}
