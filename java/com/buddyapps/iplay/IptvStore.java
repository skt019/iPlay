package com.buddyapps.iplay;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Editable, updatable, deletable IPTV playlist store pre-seeded with GitHub's
 * iptv-org Indian channels M3U, HTTP User-Agent/Referrer extraction, Category grouping,
 * Live-Stream verification, and per-channel Favourites pinned on top.
 */
public class IptvStore {
    public static final String UPLOADED_PLAYLIST_MARKER = "asset://custom_iptv_playlist.m3u";
    public static final String DEFAULT_INDIA_COUNTRY_M3U_URL = "https://iptv-org.github.io/iptv/countries/in.m3u";
    public static final String DEFAULT_HINDI_M3U_URL = "https://iptv-org.github.io/iptv/languages/hin.m3u";
    public static final String DEFAULT_BHOJPURI_M3U_URL = "https://iptv-org.github.io/iptv/languages/bho.m3u";
    public static final String DEFAULT_TAMIL_M3U_URL = "https://iptv-org.github.io/iptv/languages/tam.m3u";
    public static final String DEFAULT_TELUGU_M3U_URL = "https://iptv-org.github.io/iptv/languages/tel.m3u";
    public static final String DEFAULT_BENGALI_M3U_URL = "https://iptv-org.github.io/iptv/languages/ben.m3u";
    public static final String DEFAULT_MALAYALAM_M3U_URL = "https://iptv-org.github.io/iptv/languages/mal.m3u";
    public static final String DEFAULT_PUNJABI_M3U_URL = "https://iptv-org.github.io/iptv/languages/pan.m3u";
    public static final String DEFAULT_MARATHI_M3U_URL = "https://iptv-org.github.io/iptv/languages/mar.m3u";
    public static final String DEFAULT_KANNADA_M3U_URL = "https://iptv-org.github.io/iptv/languages/kan.m3u";
    public static final String DEFAULT_GUJARATI_M3U_URL = "https://iptv-org.github.io/iptv/languages/guj.m3u";
    public static final String DEFAULT_ODIA_M3U_URL = "https://iptv-org.github.io/iptv/languages/ori.m3u";
    public static final String DEFAULT_SPORTS_M3U_URL = "https://iptv-org.github.io/iptv/categories/sports.m3u";
    public static final String DEFAULT_GLOBAL_INDEX_M3U_URL = "https://iptv-org.github.io/iptv/index.m3u";
    public static final String DEFAULT_INDIA_M3U_URL = DEFAULT_INDIA_COUNTRY_M3U_URL;
    public static final String REGION_INDIA = "in";
    public static final String REGION_GLOBAL = "global";
    public static final String COUNTRY_FAST = "FAST";
    public static final String COUNTRY_INDIA_PUBLIC = "IN_PUB";
    public static final String DEFAULT_URDU_M3U_URL = "https://iptv-org.github.io/iptv/languages/urd.m3u";
    public static final String DEFAULT_ASSAMESE_M3U_URL = "https://iptv-org.github.io/iptv/languages/asm.m3u";
    public static final String DEFAULT_NEWS_M3U_URL = "https://iptv-org.github.io/iptv/categories/news.m3u";
    public static final String DEFAULT_ENT_M3U_URL = "https://iptv-org.github.io/iptv/categories/entertainment.m3u";
    public static final String IPTV_ORG_COUNTRIES_API = "https://iptv-org.github.io/api/countries.json";
    public static final String FAST_LOCALNOW_URL = "https://www.apsattv.com/localnow.m3u";
    public static final String FAST_VIZIO_URL = "https://www.apsattv.com/vizio.m3u";
    public static final String FAST_FIRETV_URL = "https://www.apsattv.com/firetv.m3u";
    public static final String FAST_TDT_URL = "https://www.tdtchannels.com/lists/tv.m3u";
    public static final String FAST_DHANY_URL = "https://raw.githubusercontent.com/dhasap/dhanytv/main/dhanytv.m3u";
    private static final String KEY_COUNTRY_CODE = "iptv_country_code_v1";
    private static final String KEY_COUNTRY_NAME = "iptv_country_name_v1";
    private static final String KEY_COUNTRY_FLAG = "iptv_country_flag_v1";
    private static final long COUNTRY_CACHE_TTL_MS = 6L * 60L * 60L * 1000L;
    private static final long COUNTRIES_LIST_TTL_MS = 24L * 60L * 60L * 1000L;
    // User-requested default JSON source (editable).
    public static final String DEFAULT_JSON_SOURCE_URL = "https://raw.githubusercontent.com/KSHITIJ8473/raghav/builds/repo.json";
    public static final String DEFAULT_STREAM_UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

    public static final String PRISM_API_MARKER = "prism-tv://iptv-org/hindi+bhojpuri";
    private static final String PREFS = "iplay_iptv_store";
    private static final String KEY_SEEDED = "iptv_seeded_uploaded_v10";
    private static final String KEY_URLS = "iptv_source_urls";
    private static final String KEY_FAVS = "iptv_fav_urls";
    private static final String KEY_LAST_UPDATED_MS = "iptv_last_updated_ms";
    private static final String KEY_WORKING_ONLY = "iptv_working_only";
    private static final String KEY_RECENT_URLS = "iptv_recent_urls";
    private static final String KEY_USER_CLEARED = "iptv_user_cleared";
    private static final String KEY_DELETED_URLS = "iptv_deleted_urls_v1";
    private static final String KEY_LANG_FILTER = "iptv_lang_filter_v1";
    private static final String KEY_REGION_FILTER = "iptv_region_filter_v1";
    private static final String KEY_CUSTOM_CHANNELS = "iptv_custom_channels_v1";
    private static final String CACHE_FILE = "iptv_channels_cache.json";

    private static final Pattern BRACKET_PAT = Pattern.compile("\\s*\\[[^\\]]*\\]\\s*");
    private static final Pattern RES_TAG_PAT = Pattern.compile(
            "\\s*\\(\\s*(?:1080p|720p|576p|480p|360p|240p|4k|uhd|hd|sd)\\s*\\)\\s*",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MULTI_SPACE_PAT = Pattern.compile("\\s+");

    private static final List<String> CATEGORY_ORDER = Arrays.asList(
            "Sports", "News", "Entertainment", "Movies", "Music",
            "Kids", "Religious", "Comedy", "Business", "Documentary",
            "Education", "Lifestyle", "Culture", "Classic", "Legislative",
            "Cooking", "Travel", "General"
    );

    public static final String CAT_LIVE_CRICKET = "Live Cricket";
    public static final String LANG_ALL = "All Languages";
    // Open-source auto-updated cricket/live-sports source (iqbal8846/sports-iptv, GitHub Actions every 6h)
    public static final String DEFAULT_CRICKET_M3U_URL = "https://raw.githubusercontent.com/iqbal8846/sports-iptv/main/output/cricket.m3u";
    // Pinned live-cricket stream (Star Sports 1 Hindi / JioHotstar feed) — top of Sports category
    public static final String PINNED_LIVE_CRICKET_NAME = "🏏 Live Cricket (JioHotstar/Star)";
    public static final String PINNED_LIVE_CRICKET_URL = "https://starsportshindiii.pages.dev/720p.m3u8";

    public static final class Channel {
        public String name;
        public String url;
        public String group;
        public String logo;
        public String tvgId = "";
        public String region = REGION_INDIA; // "in" or "global"
        public String userAgent;
        public String referrer;
        public int verifiedLive = -1; // -1=unchecked, 1=working, 0=dead/blocked
        public boolean isFavourite;
    }

    public static final class CategorySummary {
        public final String name;
        public final int count;
        public final int workingCount;
        CategorySummary(String n, int c, int w) {
            this.name = n;
            this.count = c;
            this.workingCount = w;
        }
    }

    private final Context appCtx;
    private final SharedPreferences prefs;
    private static List<Channel> memoryCache = null;
    private static int rawCacheVersion = 0;
    private static List<Channel> dedupCacheList = null;
    private static int dedupCacheVersion = -1;
    private static boolean dedupCacheWorkingOnly = false;
    private static int dedupCacheFavsHash = 0;
    private static final Object CACHE_LOCK = new Object();

    public IptvStore(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void ensureAvailableOnEnableAsync() {
        prefs.edit().putBoolean(KEY_USER_CLEARED, false).apply();
        warmCacheAsync();
    }

    public void warmCacheAsync() {
        new Thread(new Runnable() {
            @Override public void run() {
                ensureInitialSeed();
                loadAllRawChannels();
            }
        }).start();
    }

    /** Bundled pinned live-cricket channel(s). Uses open-source/public streams that serve live cricket feeds. */
    private static List<Channel> bundledLiveCricketChannels() {
        List<Channel> out = new ArrayList<>();
        // Star Sports 1 Hindi (JioHotstar/Star feed) - public quality variants
        Channel pinned = new Channel();
        pinned.name = PINNED_LIVE_CRICKET_NAME;
        pinned.url = PINNED_LIVE_CRICKET_URL;
        pinned.group = "Sports";
        pinned.userAgent = DEFAULT_STREAM_UA;
        pinned.referrer = "https://starsportshindiii.pages.dev/";
        out.add(pinned);

        Channel pinnedAuto = new Channel();
        pinnedAuto.name = "🏏 Live Cricket (JioHotstar/Star Auto)";
        pinnedAuto.url = "https://starsportshindiii.pages.dev/index.m3u8";
        pinnedAuto.group = "Sports";
        pinnedAuto.userAgent = DEFAULT_STREAM_UA;
        pinnedAuto.referrer = "https://starsportshindiii.pages.dev/";
        out.add(pinnedAuto);

        // Star Sports Khel (public iptv-org source) - often carries live cricket in India
        Channel khel = new Channel();
        khel.name = "Star Sports Khel (Live Cricket)";
        khel.url = "http://103.175.73.12:8080/live/151/151_0.m3u8";
        khel.group = "Sports";
        khel.userAgent = DEFAULT_STREAM_UA;
        out.add(khel);

        return out;
    }

    private void ensureInitialSeed() {
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            restoreDefaultIndiaSource();
            prefs.edit()
                    .putBoolean(KEY_WORKING_ONLY, false)
                    .putBoolean(KEY_SEEDED, true)
                    .putBoolean(KEY_USER_CLEARED, false)
                    .putBoolean("iptv_reset_failures_v12", true)
                    .putBoolean("iptv_sports_seed_v15", true)
                    .apply();
            return;
        }
        if (!prefs.getBoolean("iptv_reset_failures_v12", false)) {
            prefs.edit().putBoolean("iptv_reset_failures_v12", true).apply();
            List<Channel> all = loadAllRawChannels();
            boolean changed = false;
            for (Channel c : all) {
                if (c != null && c.verifiedLive == 0) {
                    c.verifiedLive = -1;
                    changed = true;
                }
            }
            if (changed) saveChannelCache(all);
        }
        if (!prefs.getBoolean("iptv_cricket_seed_v16", false)) {
            prefs.edit().putBoolean("iptv_cricket_seed_v16", true).apply();
            if (!isUserCleared()) {
                List<String> urls = getSourceUrls();
                if (!urls.contains(DEFAULT_CRICKET_M3U_URL)) {
                    urls.add(DEFAULT_CRICKET_M3U_URL);
                    saveSourceUrls(urls);
                }
                Set<String> deleted = getDeletedUrls();
                List<Channel> existing = loadAllRawChannels();
                LinkedHashSet<String> seen = new LinkedHashSet<>();
                for (Channel c : existing) {
                    if (c != null && c.url != null) seen.add(c.url);
                }
                boolean addedAny = false;
                for (Channel ch : bundledLiveCricketChannels()) {
                    if (deleted.contains(ch.url)) continue;
                    if (seen.add(ch.url)) { existing.add(ch); addedAny = true; }
                }
                if (addedAny) saveChannelCache(existing);
            }
        }
        if (!prefs.getBoolean("iptv_sports_seed_v15", false)) {
            prefs.edit().putBoolean("iptv_sports_seed_v15", true).apply();
            if (!isUserCleared()) {
                List<String> urls = getSourceUrls();
                if (!urls.contains(DEFAULT_SPORTS_M3U_URL)) {
                    urls.add(DEFAULT_SPORTS_M3U_URL);
                    saveSourceUrls(urls);
                }
                Set<String> deleted = getDeletedUrls();
                List<Channel> existing = loadAllRawChannels();
                LinkedHashSet<String> seen = new LinkedHashSet<>();
                for (Channel c : existing) {
                    if (c != null && c.url != null) seen.add(c.url);
                }
                List<Channel> bundled = parseM3uText(loadUploadedAssetPlaylistText(), false);
                boolean addedAny = false;
                for (Channel ch : bundled) {
                    if (ch == null || ch.url == null) continue;
                    if (deleted.contains(ch.url)) continue; // respect user deletions across updates
                    if (seen.add(ch.url)) {
                        existing.add(ch);
                        addedAny = true;
                    }
                }
                if (addedAny) saveChannelCache(existing);
            }
        }
        if (!prefs.getBoolean("iptv_default_json_v17", false)) {
            prefs.edit().putBoolean("iptv_default_json_v17", true).apply();
            if (!isUserCleared()) {
                List<String> urls = getSourceUrls();
                if (!urls.contains(DEFAULT_JSON_SOURCE_URL)) {
                    urls.add(0, DEFAULT_JSON_SOURCE_URL);
                    saveSourceUrls(urls);
                }
            }
        }
        if (!prefs.getBoolean("iptv_fta_india_v18", false)) {
            prefs.edit().putBoolean("iptv_fta_india_v18", true).apply();
            if (!isUserCleared()) {
                List<String> urls = getSourceUrls();
                String[] ftaDefaults = {
                        DEFAULT_INDIA_COUNTRY_M3U_URL,
                        DEFAULT_HINDI_M3U_URL,
                        DEFAULT_SPORTS_M3U_URL,
                        DEFAULT_BHOJPURI_M3U_URL,
                        DEFAULT_TAMIL_M3U_URL,
                        DEFAULT_TELUGU_M3U_URL,
                        DEFAULT_BENGALI_M3U_URL,
                        DEFAULT_MALAYALAM_M3U_URL,
                        DEFAULT_PUNJABI_M3U_URL,
                        DEFAULT_MARATHI_M3U_URL,
                        DEFAULT_KANNADA_M3U_URL,
                        DEFAULT_GUJARATI_M3U_URL,
                        DEFAULT_ODIA_M3U_URL
                };
                boolean added = false;
                for (String u : ftaDefaults) {
                    if (!urls.contains(u)) {
                        urls.add(u);
                        added = true;
                    }
                }
                if (added) saveSourceUrls(urls);
            }
        }
        // Automatically load the user's new default 1,951-channel playlist on upgrade.
        if (!prefs.getBoolean("iptv_user_default_v21", false)) {
            prefs.edit().putBoolean("iptv_user_default_v21", true).apply();
            if (!isUserCleared()) {
                List<String> urls = getSourceUrls();
                urls.remove(UPLOADED_PLAYLIST_MARKER);
                urls.add(0, UPLOADED_PLAYLIST_MARKER);
                saveSourceUrls(urls);
                Set<String> favs = getFavouriteUrls();
                Set<String> deleted = getDeletedUrls();
                List<Channel> bundled = parseM3uText(loadUploadedAssetPlaylistText(), false);
                List<Channel> next = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                for (Channel ch : bundled) {
                    if (ch == null || ch.url == null || deleted.contains(ch.url)) continue;
                    ch.region = REGION_INDIA;
                    ch.isFavourite = favs.contains(ch.url);
                    if (seen.add(ch.url)) next.add(ch);
                }
                for (Channel ch : bundledLiveCricketChannels()) {
                    if (ch == null || ch.url == null || deleted.contains(ch.url)) continue;
                    ch.isFavourite = favs.contains(ch.url);
                    if (seen.add(ch.url)) next.add(0, ch);
                }
                if (!next.isEmpty()) {
                    saveChannelCache(next);
                    prefs.edit().putLong(KEY_LAST_UPDATED_MS, System.currentTimeMillis()).apply();
                }
            }
        }
    }

    /**
     * Imports channels from a local .m3u / .m3u8 / .json file's text contents into the store.
     * Returns the number of newly added channels.
     */
    public String getRegionFilter() {
        String r = prefs.getString(KEY_REGION_FILTER, REGION_INDIA);
        return REGION_GLOBAL.equalsIgnoreCase(r) ? REGION_GLOBAL : REGION_INDIA;
    }

    public void setRegionFilter(String region) {
        String val = REGION_GLOBAL.equalsIgnoreCase(region) ? REGION_GLOBAL : REGION_INDIA;
        prefs.edit().putString(KEY_REGION_FILTER, val).apply();
    }

    public boolean isIndiaMode() {
        return REGION_INDIA.equals(getRegionFilter());
    }

    public boolean matchesRegion(Channel c, String region) {
        if (REGION_GLOBAL.equalsIgnoreCase(region)) return true;
        if (c == null) return false;
        return !REGION_GLOBAL.equalsIgnoreCase(c.region);
    }

    public int importPlaylistText(String text, boolean replaceExisting) {
        if (text == null || text.trim().isEmpty()) return 0;
        // Strip UTF-8 BOM and normalise line breaks before parsing
        String cleanText = text.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n");
        // Automatically register any x-tvg-url / url-tvg EPG links found in M3U header
        registerEmbeddedEpgUrls(cleanText);
        List<Channel> parsed = parseM3uText(cleanText, true);
        if (parsed.isEmpty()) return 0;
        List<Channel> target;
        if (replaceExisting) {
            target = new ArrayList<>(getCustomChannels());
        } else {
            target = loadAllRawChannels();
        }
        Set<String> seen = new HashSet<>();
        for (Channel c : target) {
            if (c != null && c.url != null) seen.add(c.url);
        }
        Set<String> deleted = getDeletedUrls();
        int added = 0;
        for (Channel ch : parsed) {
            if (ch == null || ch.url == null || ch.url.trim().isEmpty()) continue;
            ch.verifiedLive = 1; // User-imported channels stay visible even with "Working Streams Only"
            deleted.remove(ch.url);
            if (seen.add(ch.url)) {
                target.add(0, ch);
                added++;
            } else if (replaceExisting) {
                // Same URL already present: move to front so imported order wins
                target.remove(ch);
                target.add(0, ch);
            }
        }
        prefs.edit()
                .putBoolean(KEY_USER_CLEARED, false)
                .putStringSet(KEY_DELETED_URLS, deleted)
                .putLong(KEY_LAST_UPDATED_MS, System.currentTimeMillis())
                .apply();
        saveChannelCache(target);
        return added;
    }

    private void registerEmbeddedEpgUrls(String m3uText) {
        List<String> epgUrls = extractTvgUrlsFromM3u(m3uText);
        if (!epgUrls.isEmpty()) {
            try {
                EpgStore epg = new EpgStore(appCtx);
                for (String eu : epgUrls) epg.addEpgUrl(eu);
            } catch (Throwable ignored) {}
        }
    }

    public static List<String> extractTvgUrlsFromM3u(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String head = text.length() > 2048 ? text.substring(0, 2048) : text;
        Matcher m = Pattern.compile("(?:x-tvg-url|url-tvg)=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(head);
        while (m.find()) {
            String raw = m.group(1);
            if (raw == null) continue;
            for (String part : raw.split("[,\\s]+")) {
                String u = part.trim();
                if ((u.startsWith("http://") || u.startsWith("https://")) && !out.contains(u)) {
                    out.add(u);
                }
            }
        }
        return out;
    }

    private static boolean isIndianSourceUrl(String srcUrl) {
        if (srcUrl == null) return true;
        String lo = srcUrl.toLowerCase(Locale.US);
        if (lo.contains("index.m3u")) return false;
        if (lo.contains("/categories/sports.m3u")) return false;
        if (lo.contains("countries/in") || lo.contains("asset://") || lo.contains("india")
                || lo.contains("/languages/hin") || lo.contains("/languages/bho")
                || lo.contains("/languages/tam") || lo.contains("/languages/tel")
                || lo.contains("/languages/ben") || lo.contains("/languages/mal")
                || lo.contains("/languages/pan") || lo.contains("/languages/mar")
                || lo.contains("/languages/kan") || lo.contains("/languages/guj")
                || lo.contains("/languages/ori") || lo.contains("cricket")
                || lo.contains("raghav")) {
            return true;
        }
        return true;
    }

    /** Downloads Global iptv-org index.m3u and merges foreign channels (tagged region="global"). */
    public SyncResult syncGlobalIndexSync() {
        try {
            String body = fetchUrlFollowingRedirects(DEFAULT_GLOBAL_INDEX_M3U_URL, 5);
            if (body == null || body.isEmpty()) {
                return new SyncResult(false, getTotalChannelCount(), "Global playlist was empty");
            }
            registerEmbeddedEpgUrls(body);
            List<Channel> parsed = parseM3uText(body, false);
            List<Channel> existing = loadAllRawChannels();
            Set<String> seen = new HashSet<>();
            for (Channel e : existing) {
                if (e != null && e.url != null) seen.add(e.url);
            }
            Set<String> deleted = getDeletedUrls();
            int added = 0;
            for (Channel ch : parsed) {
                if (ch == null || ch.url == null || deleted.contains(ch.url)) continue;
                String lowName = ch.name != null ? ch.name.toLowerCase(Locale.US) : "";
                if (lowName.contains("geo-blocked") || lowName.contains("not 24/7")) continue;
                if (!seen.add(ch.url)) continue;
                // Keep Indian-looking channels tagged as "in", others as "global"
                ch.region = looksIndianChannel(ch) ? REGION_INDIA : REGION_GLOBAL;
                existing.add(ch);
                added++;
            }
            if (added > 0) {
                saveChannelCache(existing);
                prefs.edit().putLong(KEY_LAST_UPDATED_MS, System.currentTimeMillis()).apply();
            }
            return new SyncResult(true, existing.size(),
                    added > 0 ? ("Global ready: +" + added + " worldwide channels") : "Global channels up to date");
        } catch (Throwable t) {
            String msg = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
            return new SyncResult(false, getTotalChannelCount(), "Global sync failed: " + msg);
        }
    }

    private static boolean looksIndianChannel(Channel c) {
        if (c == null) return false;
        String id = c.tvgId != null ? c.tvgId.toLowerCase(Locale.US) : "";
        if (id.endsWith(".in") || id.contains(".in@")) return true;
        String nm = c.name != null ? c.name.toLowerCase(Locale.US) : "";
        return nm.contains("india") || nm.contains("hindi") || nm.contains("star ")
                || nm.contains("sony ") || nm.contains("zee ") || nm.contains("colors")
                || nm.contains("aaj tak") || nm.contains("abp ") || nm.contains("ndtv")
                || nm.contains("dd ") || nm.contains("bhojpuri") || nm.contains("tamil")
                || nm.contains("telugu") || nm.contains("marathi") || nm.contains("punjabi")
                || nm.contains("kannada") || nm.contains("malayalam") || nm.contains("bengali")
                || nm.contains("gujarati") || nm.contains("odia") || nm.contains("sun tv")
                || nm.contains("jio") || nm.contains("republic") || nm.contains("times now");
    }

    public int getTotalChannelCount() {
        return getChannelCountForRegion(getRegionFilter());
    }

    public int getChannelCountForRegion(String region) {
        int n = 0;
        for (Channel c : getDeduplicatedChannels(loadAllRawChannels(), isWorkingOnlyFilter())) {
            if (matchesRegion(c, region)) n++;
        }
        return n;
    }

    public boolean isWorkingOnlyFilter() {
        return prefs.getBoolean(KEY_WORKING_ONLY, false);
    }

    public void setWorkingOnlyFilter(boolean on) {
        prefs.edit().putBoolean(KEY_WORKING_ONLY, on).apply();
    }

    public List<String> getSourceUrls() {
        List<String> out = new ArrayList<>();
        String raw = prefs.getString(KEY_URLS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String u = arr.optString(i, "").trim();
                if (!u.isEmpty()) out.add(u);
            }
        } catch (Throwable ignored) {}
        if (out.isEmpty() && !isUserCleared()) {
            out.add(UPLOADED_PLAYLIST_MARKER);
            saveSourceUrls(out);
        }
        return out;
    }

    public String getPrimaryUrl() {
        List<String> urls = getSourceUrls();
        return urls.isEmpty() ? "" : urls.get(0);
    }

    public void saveSourceUrls(List<String> urls) {
        JSONArray arr = new JSONArray();
        LinkedHashSet<String> clean = new LinkedHashSet<>();
        if (urls != null) {
            for (String u : urls) {
                if (u != null && !u.trim().isEmpty()) clean.add(u.trim());
            }
        }
        for (String u : clean) arr.put(u);
        SharedPreferences.Editor ed = prefs.edit().putString(KEY_URLS, arr.toString()).putBoolean(KEY_SEEDED, true);
        if (!clean.isEmpty()) ed.putBoolean(KEY_USER_CLEARED, false);
        ed.apply();
    }

    public void setSingleSourceUrl(String url) {
        List<String> list = new ArrayList<>();
        if (url != null && !url.trim().isEmpty()) {
            String[] lines = url.split("[\\r\\n]+");
            for (String ln : lines) {
                String t = ln.trim();
                if (!t.isEmpty()) list.add(t);
            }
        }
        saveSourceUrls(list);
    }

    public void addSourceUrl(String url) {
        String u = url != null ? url.trim() : "";
        if (u.isEmpty()) return;
        List<String> urls = getSourceUrls();
        if (!urls.contains(u)) urls.add(u);
        saveSourceUrls(urls);
    }

    public void updateSourceUrl(String oldUrl, String newUrl) {
        String o = oldUrl != null ? oldUrl.trim() : "";
        String n = newUrl != null ? newUrl.trim() : "";
        List<String> urls = getSourceUrls();
        int idx = urls.indexOf(o);
        if (idx >= 0) {
            if (n.isEmpty()) urls.remove(idx);
            else urls.set(idx, n);
        } else if (!n.isEmpty()) {
            urls.add(n);
        }
        saveSourceUrls(urls);
    }

    public void removeSourceUrl(String url) {
        String u = url != null ? url.trim() : "";
        List<String> urls = getSourceUrls();
        urls.remove(u);
        saveSourceUrls(urls);
    }

    public void deleteAllSourcesAndChannels() {
        prefs.edit()
                .putString(KEY_URLS, "[]")
                .putLong(KEY_LAST_UPDATED_MS, 0L)
                .putBoolean(KEY_SEEDED, true)
                .putBoolean(KEY_USER_CLEARED, true)
                .apply();
        synchronized (CACHE_LOCK) {
            memoryCache = new ArrayList<>();
            rawCacheVersion++;
            dedupCacheList = null;
            File f = new File(appCtx.getFilesDir(), CACHE_FILE);
            if (f.exists()) f.delete();
        }
    }

    public void restoreDefaultIndiaSource() {
        prefs.edit().putBoolean(KEY_USER_CLEARED, false).apply();
        List<String> defUrls = new ArrayList<>();
        defUrls.add(UPLOADED_PLAYLIST_MARKER);
        defUrls.add(DEFAULT_INDIA_COUNTRY_M3U_URL);
        defUrls.add(DEFAULT_HINDI_M3U_URL);
        defUrls.add(DEFAULT_SPORTS_M3U_URL);
        defUrls.add(DEFAULT_CRICKET_M3U_URL);
        defUrls.add(DEFAULT_BHOJPURI_M3U_URL);
        defUrls.add(DEFAULT_TAMIL_M3U_URL);
        defUrls.add(DEFAULT_TELUGU_M3U_URL);
        defUrls.add(DEFAULT_BENGALI_M3U_URL);
        defUrls.add(DEFAULT_MALAYALAM_M3U_URL);
        defUrls.add(DEFAULT_PUNJABI_M3U_URL);
        defUrls.add(DEFAULT_MARATHI_M3U_URL);
        defUrls.add(DEFAULT_KANNADA_M3U_URL);
        defUrls.add(DEFAULT_GUJARATI_M3U_URL);
        defUrls.add(DEFAULT_ODIA_M3U_URL);
        defUrls.add(DEFAULT_JSON_SOURCE_URL);
        saveSourceUrls(defUrls);
        String text = loadUploadedAssetPlaylistText();
        List<Channel> parsed = parseM3uText(text, false);
        for (Channel ch : bundledLiveCricketChannels()) {
            boolean exists = false;
            for (Channel p : parsed) {
                if (p.url != null && p.url.equals(ch.url)) { exists = true; break; }
            }
            if (!exists) parsed.add(0, ch);
        }
        saveChannelCache(parsed);
        prefs.edit().putLong(KEY_LAST_UPDATED_MS, System.currentTimeMillis()).apply();
    }

    private String loadUploadedAssetPlaylistText() {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(appCtx.getAssets().open("custom_iptv_playlist.m3u"), "UTF-8"))) {
            String ln;
            while ((ln = br.readLine()) != null) {
                sb.append(ln).append('\n');
            }
        } catch (Throwable ignored) {}
        return sb.toString();
    }

    public long getLastUpdatedMs() {
        return prefs.getLong(KEY_LAST_UPDATED_MS, 0L);
    }

    public Set<String> getFavouriteUrls() {
        return new HashSet<>(prefs.getStringSet(KEY_FAVS, Collections.<String>emptySet()));
    }

    public boolean isFavourite(String url) {
        if (url == null || url.isEmpty()) return false;
        return getFavouriteUrls().contains(url);
    }

    public boolean toggleFavourite(String url) {
        if (url == null || url.isEmpty()) return false;
        Set<String> set = getFavouriteUrls();
        boolean added;
        if (set.contains(url)) {
            set.remove(url);
            added = false;
        } else {
            set.add(url);
            added = true;
        }
        prefs.edit().putStringSet(KEY_FAVS, set).apply();
        return added;
    }

    public void addFavouriteUrl(String url) {
        if (url == null || url.isEmpty()) return;
        Set<String> set = getFavouriteUrls();
        if (set.add(url)) {
            prefs.edit().putStringSet(KEY_FAVS, set).apply();
        }
    }

    public void markChannelResult(String url, boolean worked) {
        if (url == null || url.isEmpty()) return;
        List<Channel> all = loadAllRawChannels();
        boolean changed = false;
        int nextState = worked ? 1 : 0;
        for (Channel c : all) {
            if (url.equals(c.url) && c.verifiedLive != nextState) {
                c.verifiedLive = nextState;
                changed = true;
            }
        }
        if (changed) saveChannelCache(all);
    }

    public Set<String> getDeletedUrls() {
        return new HashSet<>(prefs.getStringSet(KEY_DELETED_URLS, Collections.<String>emptySet()));
    }

    public boolean isDeleted(String url) {
        return url != null && getDeletedUrls().contains(url);
    }

    public void deleteChannel(String url) {
        if (url == null || url.isEmpty()) return;
        Set<String> deleted = getDeletedUrls();
        deleted.add(url);
        prefs.edit().putStringSet(KEY_DELETED_URLS, deleted).apply();
        List<Channel> all = loadAllRawChannels();
        List<Channel> keep = new ArrayList<>();
        for (Channel c : all) {
            if (c != null && !url.equals(c.url)) keep.add(c);
        }
        saveChannelCache(keep);
        removeCustomChannel(url);
        Set<String> favs = getFavouriteUrls();
        if (favs.remove(url)) {
            prefs.edit().putStringSet(KEY_FAVS, favs).apply();
        }
    }

    public List<Channel> getCustomChannels() {
        List<Channel> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_CUSTOM_CHANNELS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Channel ch = new Channel();
                ch.name = o.optString("name", "Live Channel");
                ch.url = o.optString("url", "");
                ch.group = normalizeGroup(o.optString("group", "General"));
                ch.logo = o.optString("logo", "");
                ch.userAgent = o.optString("ua", "");
                ch.referrer = o.optString("ref", "");
                if (ch.url != null && !ch.url.isEmpty()) out.add(ch);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private void saveCustomChannels(List<Channel> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (Channel ch : list) {
                if (ch == null || ch.url == null || ch.url.trim().isEmpty()) continue;
                try {
                    JSONObject o = new JSONObject();
                    o.put("name", ch.name != null ? ch.name : "Live Channel");
                    o.put("url", ch.url.trim());
                    o.put("group", normalizeGroup(ch.group));
                    o.put("logo", ch.logo != null ? ch.logo : "");
                    o.put("ua", ch.userAgent != null ? ch.userAgent : "");
                    o.put("ref", ch.referrer != null ? ch.referrer : "");
                    arr.put(o);
                } catch (Throwable ignored) {}
            }
        }
        prefs.edit().putString(KEY_CUSTOM_CHANNELS, arr.toString()).apply();
    }

    public void upsertCustomChannel(Channel in, String originalUrl) {
        if (in == null || in.url == null || in.url.trim().isEmpty()) return;
        String orig = originalUrl != null ? originalUrl.trim() : "";
        List<Channel> custom = getCustomChannels();
        boolean replaced = false;
        for (int i = 0; i < custom.size(); i++) {
            Channel c = custom.get(i);
            if (c != null && !orig.isEmpty() && orig.equals(c.url)) {
                custom.set(i, in);
                replaced = true;
                break;
            }
        }
        if (!replaced) custom.add(0, in);
        saveCustomChannels(custom);

        List<Channel> all = loadAllRawChannels();
        List<Channel> keep = new ArrayList<>();
        for (Channel c : all) {
            if (c == null || c.url == null) continue;
            if (!orig.isEmpty() && orig.equals(c.url)) continue;
            if (in.url.equals(c.url)) continue;
            keep.add(c);
        }
        keep.add(0, in);
        saveChannelCache(keep);

        Set<String> deleted = getDeletedUrls();
        boolean changed = deleted.remove(orig) | deleted.remove(in.url);
        if (changed) prefs.edit().putStringSet(KEY_DELETED_URLS, deleted).apply();
    }

    public void removeCustomChannel(String url) {
        String u = url != null ? url.trim() : "";
        if (u.isEmpty()) return;
        List<Channel> custom = getCustomChannels();
        List<Channel> kept = new ArrayList<>();
        for (Channel c : custom) {
            if (c != null && c.url != null && !u.equals(c.url)) kept.add(c);
        }
        if (kept.size() != custom.size()) saveCustomChannels(kept);
    }

    public String getLanguageFilter() {
        String v = prefs.getString(KEY_LANG_FILTER, LANG_ALL);
        return (v == null || v.trim().isEmpty()) ? LANG_ALL : v;
    }

    public void setLanguageFilter(String lang) {
        String v = (lang == null || lang.trim().isEmpty()) ? LANG_ALL : lang.trim();
        prefs.edit().putString(KEY_LANG_FILTER, v).apply();
    }

    public static String detectChannelLanguage(Channel c) {
        String name = c != null && c.name != null ? c.name.toLowerCase(Locale.US) : "";
        String group = c != null && c.group != null ? c.group.toLowerCase(Locale.US) : "";
        String url = c != null && c.url != null ? c.url.toLowerCase(Locale.US) : "";
        String hay = name + " " + group + " " + url;
        if (hay.contains("hindi") || hay.contains(" bhojpuri") || hay.matches(".*\\bhbo\\b.*")) return "Hindi";
        if (hay.contains("tamil")) return "Tamil";
        if (hay.contains("telugu")) return "Telugu";
        if (hay.contains("malayalam")) return "Malayalam";
        if (hay.contains("kannada")) return "Kannada";
        if (hay.contains("marathi")) return "Marathi";
        if (hay.contains("bengali") || hay.contains("bangla")) return "Bengali";
        if (hay.contains("punjabi")) return "Punjabi";
        if (hay.contains("gujarati")) return "Gujarati";
        if (hay.contains("odia") || hay.contains("oriya")) return "Odia";
        if (hay.contains("assamese")) return "Assamese";
        if (hay.contains("urdu")) return "Urdu";
        if (hay.contains("english") || hay.contains(" uk ") || hay.contains("_uk") || hay.contains("sky sports")) return "English";
        // Heuristic for common Indian sports/news channel names in this app
        if (name.contains("star sports") || name.contains("sony sports") || name.contains("dd sports")
                || name.contains("cricket") || name.contains("aaj tak") || name.contains("ndtv")
                || name.contains("zee ") || name.contains("colors") || name.contains("abp ")
                || name.contains("india tv") || name.contains("republic") || name.contains("sansad")) return "Hindi";
        return "Other";
    }

    public static boolean isLiveCricketChannel(Channel c) {
        if (c == null) return false;
        String name = c.name != null ? c.name.toLowerCase(Locale.US) : "";
        String group = c.group != null ? c.group.toLowerCase(Locale.US) : "";
        String hay = name + " " + group;
        // Explicit cricket/live cricket indicators
        if (hay.contains("cricket") && !hay.contains("non-cricket")) return true;
        // Common channels that show live cricket/ODI in India
        if (hay.contains("star sports 1") || hay.contains("star sports 2") || hay.contains("star sports hindi")) return true;
        if (hay.contains("sony sports") || hay.contains("sports 18") || hay.contains("jiostar") || hay.contains("jiohotstar")) return true;
        if (hay.contains("willow")) return true;
        if (hay.contains("dd sports")) return true;
        if (hay.contains("sky sports cricket")) return true;
        return false;
    }

    private static boolean matchesLanguageFilter(Channel c, String langFilter) {
        if (langFilter == null || langFilter.isEmpty() || LANG_ALL.equalsIgnoreCase(langFilter)) return true;
        return detectChannelLanguage(c).equalsIgnoreCase(langFilter);
    }

    public List<String> getAvailableLanguages() {
        LinkedHashSet<String> langs = new LinkedHashSet<>();
        for (Channel c : getDeduplicatedChannels(loadAllRawChannels(), false)) {
            langs.add(detectChannelLanguage(c));
        }
        List<String> out = new ArrayList<>(langs);
        Collections.sort(out, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                // Keep Hindi/English near top, rest alphabetical
                int ra = rank(a); int rb = rank(b);
                if (ra != rb) return Integer.compare(ra, rb);
                return a.compareToIgnoreCase(b);
            }
            private int rank(String x) {
                if ("Hindi".equalsIgnoreCase(x)) return 0;
                if ("English".equalsIgnoreCase(x)) return 1;
                if ("Other".equalsIgnoreCase(x)) return 99;
                return 10;
            }
        });
        return out;
    }

    public void recordRecentChannel(String url) {
        if (url == null || url.isEmpty()) return;
        List<String> list = new ArrayList<>();
        list.add(url);
        try {
            JSONArray prev = new JSONArray(prefs.getString(KEY_RECENT_URLS, "[]"));
            for (int i = 0; i < prev.length() && list.size() < 16; i++) {
                String u = prev.optString(i, "").trim();
                if (!u.isEmpty() && !url.equals(u)) list.add(u);
            }
        } catch (Throwable ignored) {}
        JSONArray out = new JSONArray();
        for (String u : list) out.put(u);
        prefs.edit().putString(KEY_RECENT_URLS, out.toString()).apply();
    }

    public List<Channel> getRecentChannels(int limit) {
        List<String> urls = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_RECENT_URLS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String u = arr.optString(i, "").trim();
                if (!u.isEmpty()) urls.add(u);
            }
        } catch (Throwable ignored) {}
        List<Channel> out = new ArrayList<>();
        if (urls.isEmpty()) return out;
        List<Channel> all = loadAllRawChannels();
        Map<String, Channel> byUrl = new HashMap<>(all.size() * 2);
        Set<String> favs = getFavouriteUrls();
        for (Channel c : all) {
            if (c.url != null && !byUrl.containsKey(c.url)) byUrl.put(c.url, c);
        }
        for (String u : urls) {
            Channel found = byUrl.get(u);
            if (found != null) {
                Channel copy = new Channel();
                copy.name = cleanChannelDisplayName(found.name);
                copy.url = found.url;
                copy.group = normalizeGroup(found.group);
                copy.logo = found.logo;
                copy.tvgId = found.tvgId;
                copy.region = found.region;
                copy.userAgent = found.userAgent;
                copy.referrer = found.referrer;
                copy.verifiedLive = found.verifiedLive;
                copy.isFavourite = favs.contains(found.url);
                out.add(copy);
                if (limit > 0 && out.size() >= limit) break;
            }
        }
        return out;
    }

    public boolean isUserCleared() {
        return prefs.getBoolean(KEY_USER_CLEARED, false);
    }

    public int getRawChannelCount() {
        return loadAllRawChannels().size();
    }

    public static String cleanChannelDisplayName(String raw) {
        if (raw == null) return "Live Channel";
        String s = BRACKET_PAT.matcher(raw).replaceAll(" ");
        s = RES_TAG_PAT.matcher(s).replaceAll(" ");
        s = MULTI_SPACE_PAT.matcher(s).replaceAll(" ").trim();
        return s.isEmpty() ? "Live Channel" : s;
    }

    public static String channelBaseKey(String name) {
        return cleanChannelDisplayName(name).toLowerCase(Locale.US);
    }

    private static boolean isExcludedStreamName(String rawName) {
        if (rawName == null) return false;
        String lo = rawName.toLowerCase(Locale.US);
        return lo.contains("geo-blocked") || lo.contains("not 24/7");
    }

    private static int scoreChannelCandidate(Channel c, Set<String> favs) {
        int score = 0;
        if (c.verifiedLive == 1) score += 10000;
        else if (c.verifiedLive == -1) score += 1000;
        else score -= 10000;
        if (favs != null && c.url != null && favs.contains(c.url)) score += 200;
        if (c.logo != null && !c.logo.isEmpty()) score += 40;
        String loUrl = c.url != null ? c.url.toLowerCase(Locale.US) : "";
        if (loUrl.contains(".m3u8")) score += 35;
        if (loUrl.contains("jmp2.uk")) score -= 25;
        String loName = c.name != null ? c.name.toLowerCase(Locale.US) : "";
        if (loName.contains("1080p") || loName.contains("hd")) score += 25;
        else if (loName.contains("720p")) score += 15;
        else if (loName.contains("576p") || loName.contains("480p")) score += 8;
        return score;
    }

    /** Keeps strictly ONE clean, best-working channel entry per normalized channel name (cached). */
    private List<Channel> getDeduplicatedChannels(List<Channel> raw, boolean workingOnly) {
        Set<String> favs = getFavouriteUrls();
        Set<String> deleted = getDeletedUrls();
        int favsHash = favs.hashCode() * 31 + deleted.hashCode();
        synchronized (CACHE_LOCK) {
            if (dedupCacheList != null
                    && dedupCacheVersion == rawCacheVersion
                    && dedupCacheWorkingOnly == workingOnly
                    && dedupCacheFavsHash == favsHash) {
                return dedupCacheList;
            }
        }
        LinkedHashMap<String, Channel> bestByKey = new LinkedHashMap<>();
        LinkedHashMap<String, Integer> bestScore = new LinkedHashMap<>();
        for (Channel src : raw) {
            if (src == null || src.url == null || src.url.isEmpty()) continue;
            if (deleted.contains(src.url)) continue;
            if (isExcludedStreamName(src.name)) continue;
            if (workingOnly && src.verifiedLive != 1) continue;
            String key = channelBaseKey(src.name);
            int sc = scoreChannelCandidate(src, favs);
            Integer prevSc = bestScore.get(key);
            if (prevSc == null || sc > prevSc) {
                Channel copy = new Channel();
                copy.name = cleanChannelDisplayName(src.name);
                copy.url = src.url;
                copy.group = normalizeGroup(src.group);
                copy.logo = src.logo;
                copy.tvgId = src.tvgId;
                copy.region = src.region;
                copy.userAgent = src.userAgent;
                copy.referrer = src.referrer;
                copy.verifiedLive = src.verifiedLive;
                copy.isFavourite = favs.contains(src.url);
                bestByKey.put(key, copy);
                bestScore.put(key, sc);
            }
        }
        List<Channel> result = new ArrayList<>(bestByKey.values());
        synchronized (CACHE_LOCK) {
            dedupCacheList = result;
            dedupCacheVersion = rawCacheVersion;
            dedupCacheWorkingOnly = workingOnly;
            dedupCacheFavsHash = favsHash;
        }
        return result;
    }

    /** Finds a different candidate URL for the same channel name if the primary stream failed. */
    public String findBackupChannelUrl(String channelName, String failedUrl) {
        if (channelName == null || channelName.isEmpty()) return null;
        String key = channelBaseKey(channelName);
        List<Channel> all = loadAllRawChannels();
        Channel best = null;
        int bestSc = Integer.MIN_VALUE;
        for (Channel c : all) {
            if (c == null || c.url == null || c.url.isEmpty() || c.url.equals(failedUrl)) continue;
            if (isExcludedStreamName(c.name) || c.verifiedLive == 0) continue;
            if (!key.equals(channelBaseKey(c.name))) continue;
            int sc = scoreChannelCandidate(c, null);
            if (sc > bestSc) {
                bestSc = sc;
                best = c;
            }
        }
        return best != null ? best.url : null;
    }

    public List<CategorySummary> getCategorySummaries() {
        return getCategorySummariesForLanguage(getLanguageFilter());
    }

    public List<CategorySummary> getCategorySummariesForLanguage(String langFilter) {
        boolean workingOnly = isWorkingOnlyFilter();
        LinkedHashMap<String, int[]> counts = new LinkedHashMap<>();
        // Sports is the pinned first category; live cricket is pinned INSIDE Sports, not as its own category.
        for (String ordered : CATEGORY_ORDER) {
            if (!counts.containsKey(ordered)) counts.put(ordered, new int[]{0, 0});
        }
        String region = getRegionFilter();
        for (Channel c : getDeduplicatedChannels(loadAllRawChannels(), workingOnly)) {
            if (!matchesRegion(c, region)) continue;
            if (!matchesLanguageFilter(c, langFilter)) continue;
            String g = normalizeGroup(c.group);
            int[] pair = counts.get(g);
            if (pair == null) {
                pair = new int[]{0, 0};
                counts.put(g, pair);
            }
            pair[0]++;
            if (c.verifiedLive == 1) pair[1]++;
        }
        List<CategorySummary> out = new ArrayList<>();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            if (e.getValue()[0] > 0) {
                out.add(new CategorySummary(e.getKey(), e.getValue()[0], e.getValue()[1]));
            }
        }
        return out;
    }

    public List<String> getCategories() {
        List<String> out = new ArrayList<>();
        for (CategorySummary cs : getCategorySummaries()) out.add(cs.name);
        return out;
    }

    /** Rank used when ordering a category: the pinned live-cricket stream and cricket channels lead inside Sports. */
    private static int pinRank(Channel c, boolean sportsView) {
        String nm = cleanChannelDisplayName(c.name);
        if (sportsView && PINNED_LIVE_CRICKET_NAME.equalsIgnoreCase(nm)) return 0;
        if (sportsView && isLiveCricketChannel(c)) return c.isFavourite ? 1 : 2;
        if (c.isFavourite) return 3;
        return 4;
    }

    /** Returns the matching registered IPTV channel for a stream URL, or null for ad-hoc Open Stream URLs. */
    public Channel findChannelByUrl(String url) {
        if (url == null || url.trim().isEmpty()) return null;
        String target = url.trim();
        for (Channel c : loadAllRawChannels()) {
            if (c != null && c.url != null && target.equals(c.url.trim())) {
                return c;
            }
        }
        return null;
    }

    /** Returns deduplicated channels matching filter/search with Favourite channels strictly pinned at TOP. */
    public List<Channel> getChannelsOrdered(String categoryFilter, String searchQuery, boolean favOnly) {
        boolean workingOnly = isWorkingOnlyFilter();
        String q = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.US) : "";
        if (q.contains("colours")) q = q.replace("colours", "colors");
        if (q.equals("movie")) q = "movies";
        if (q.equals("sport")) q = "sports";
        String cat = categoryFilter != null ? categoryFilter.trim() : "";
        String lang = getLanguageFilter();

        final boolean sportsView = "Sports".equalsIgnoreCase(cat);
        String region = getRegionFilter();
        List<Channel> ordered = new ArrayList<>();
        for (Channel c : getDeduplicatedChannels(loadAllRawChannels(), workingOnly)) {
            if (!matchesRegion(c, region)) continue;
            if (favOnly && !c.isFavourite) continue;
            String normGroup = normalizeGroup(c.group);
            boolean isLiveCricket = isLiveCricketChannel(c);
            if (!cat.isEmpty() && !"All".equalsIgnoreCase(cat) && !"ALL_CHANNELS".equalsIgnoreCase(cat)) {
                if (CAT_LIVE_CRICKET.equalsIgnoreCase(cat)) {
                    if (!isLiveCricket) continue;
                } else {
                    if (!normGroup.equalsIgnoreCase(cat)) continue;
                }
            }
            if (!matchesLanguageFilter(c, lang)) continue;
            if (!q.isEmpty()) {
                String n = c.name != null ? c.name.toLowerCase(Locale.US) : "";
                String g = normGroup.toLowerCase(Locale.US);
                String langName = detectChannelLanguage(c).toLowerCase(Locale.US);
                boolean cricketAlias = q.length() >= 3 && "cricket".contains(q) && isLiveCricket;
                if (!n.contains(q) && !g.contains(q) && !langName.contains(q) && !cricketAlias) continue;
            }
            ordered.add(c);
        }

        Comparator<Channel> smartCmp = new Comparator<Channel>() {
            @Override public int compare(Channel a, Channel b) {
                int pa = pinRank(a, sportsView);
                int pb = pinRank(b, sportsView);
                if (pa != pb) return Integer.compare(pa, pb);
                // Within a rank: verified-live first, then favourites, then A-Z
                int ra = (a.verifiedLive == 1) ? 0 : (a.verifiedLive == -1 ? 1 : 2);
                int rb = (b.verifiedLive == 1) ? 0 : (b.verifiedLive == -1 ? 1 : 2);
                if (ra != rb) return Integer.compare(ra, rb);
                if (a.isFavourite != b.isFavourite) return a.isFavourite ? -1 : 1;
                return (a.name != null ? a.name : "").compareToIgnoreCase(b.name != null ? b.name : "");
            }
        };
        Collections.sort(ordered, smartCmp);
        return ordered;
    }

    /** Downloads & merges channels from all configured M3U URLs, preserving verified flags. */
    public SyncResult updateFromConfiguredUrlsSync() {
        List<String> urls = getSourceUrls();
        if (urls.isEmpty()) {
            return new SyncResult(false, 0, "No IPTV URL configured. Add or restore a URL in Settings.");
        }
        Set<String> deleted = getDeletedUrls();
        HashMap<String, Integer> oldVerified = new HashMap<>();
        for (Channel old : loadAllRawChannels()) {
            if (old.verifiedLive >= 0) oldVerified.put(old.url, old.verifiedLive);
        }

        List<Channel> merged = new ArrayList<>();
        LinkedHashSet<String> seenUrls = new LinkedHashSet<>();
        HashMap<String, String> prismLogos = new HashMap<>();
        int okFeeds = 0;
        String lastErr = "";

        // 1. Load bundled custom playlist if active
        if (urls.contains(UPLOADED_PLAYLIST_MARKER)) {
            List<Channel> localList = parseM3uText(loadUploadedAssetPlaylistText(), false);
            for (Channel ch : localList) {
                if (ch.url != null && deleted.contains(ch.url)) continue;
                if (ch.url != null && seenUrls.add(ch.url)) {
                    Integer prev = oldVerified.get(ch.url);
                    if (prev != null) ch.verifiedLive = prev;
                    merged.add(ch);
                }
            }
            if (!localList.isEmpty()) okFeeds++;
        }

        // 2. Sync Prism-TV iptv-org API database only if explicitly configured
        if (urls.contains(PRISM_API_MARKER)) {
            try {
                PrismCatalogSync.CatalogResult prismRes = PrismCatalogSync.fetchHindiBhojpuriCatalogSync();
                if (prismRes != null) {
                    prismLogos.putAll(prismRes.logoByNormalizedName);
                    for (Channel ch : prismRes.channels) {
                        if (ch.url != null && deleted.contains(ch.url)) continue;
                        if (ch.url != null && seenUrls.add(ch.url)) {
                            Integer prev = oldVerified.get(ch.url);
                            if (prev != null) ch.verifiedLive = prev;
                            merged.add(ch);
                        }
                    }
                    if (!prismRes.channels.isEmpty()) okFeeds++;
                }
            } catch (Throwable t) {
                lastErr = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
            }
        }

        // 3. Parse every configured remote URL (M3U or JSON)
        boolean hasRemoteUrls = false;
        for (String srcUrl : urls) {
            if (PRISM_API_MARKER.equals(srcUrl) || UPLOADED_PLAYLIST_MARKER.equals(srcUrl)) continue;
            hasRemoteUrls = true;
            try {
                String body = fetchUrlFollowingRedirects(srcUrl, 5);
                if (body != null && !body.isEmpty()) {
                    registerEmbeddedEpgUrls(body);
                    boolean srcIsIndia = isIndianSourceUrl(srcUrl);
                    List<Channel> parsed = parseM3uText(body, false);
                    for (Channel ch : parsed) {
                        if (ch == null || ch.url == null) continue;
                        if (!seenUrls.contains(ch.url)) {
                            if (deleted.contains(ch.url)) continue;
                            String lowName = ch.name != null ? ch.name.toLowerCase(Locale.US) : "";
                            if (lowName.contains("geo-blocked") || lowName.contains("not 24/7")) continue;
                            ch.region = (srcIsIndia || looksIndianChannel(ch)) ? REGION_INDIA : REGION_GLOBAL;
                            seenUrls.add(ch.url);
                            Integer prev = oldVerified.get(ch.url);
                            if (prev != null) ch.verifiedLive = prev;
                            if ((ch.logo == null || ch.logo.isEmpty()) && ch.name != null) {
                                String fallbackLogo = prismLogos.get(PrismCatalogSync.normName(ch.name));
                                if (fallbackLogo != null) ch.logo = fallbackLogo;
                            }
                            merged.add(ch);
                        }
                    }
                    if (!parsed.isEmpty()) okFeeds++;
                    else lastErr = "No playable channels found in source";
                }
            } catch (Throwable t) {
                lastErr = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
            }
        }
        // 4. Always keep the pinned live-cricket (JioHotstar/Star) channel present, even on a fresh sync.
        for (Channel ch : bundledLiveCricketChannels()) {
            if (ch.url != null && !seenUrls.contains(ch.url) && !deleted.contains(ch.url)) {
                seenUrls.add(ch.url);
                Integer prev = oldVerified.get(ch.url);
                if (prev != null) ch.verifiedLive = prev;
                merged.add(0, ch);
            }
        }
        if (okFeeds > 0 && !merged.isEmpty()) {
            // Backfill logos across all merged channels if missing
            for (Channel ch : merged) {
                if ((ch.logo == null || ch.logo.isEmpty()) && ch.name != null) {
                    String lg = prismLogos.get(PrismCatalogSync.normName(ch.name));
                    if (lg != null) ch.logo = lg;
                }
            }
            saveChannelCache(merged);
            prefs.edit()
                    .putBoolean(KEY_USER_CLEARED, false)
                    .putLong(KEY_LAST_UPDATED_MS, System.currentTimeMillis())
                    .apply();
            int uniqueCount = getDeduplicatedChannels(merged, false).size();
            return new SyncResult(true, uniqueCount,
                    "Loaded " + uniqueCount + " unique channels smoothly");
        }
        return new SyncResult(false, getTotalChannelCount(),
                lastErr.isEmpty() ? "Could not fetch channels from URL" : lastErr);
    }

    /** Multi-threaded live stream probe: checks which channels actually respond HTTP 200. */
    public SyncResult verifyLiveChannelsSync(String categoryFilter) {
        List<Channel> all = loadAllRawChannels();
        if (all.isEmpty()) return new SyncResult(false, 0, "No IPTV channels to verify");
        final List<Channel> targets = new ArrayList<>();
        for (Channel c : all) {
            if (categoryFilter == null || categoryFilter.isEmpty()
                    || "All".equalsIgnoreCase(categoryFilter)
                    || normalizeGroup(c.group).equalsIgnoreCase(categoryFilter)) {
                targets.add(c);
            }
        }
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (final Channel ch : targets) {
            tasks.add(new Callable<Boolean>() {
                @Override public Boolean call() {
                    boolean ok = probeStreamAlive(ch);
                    ch.verifiedLive = ok ? 1 : 0;
                    return ok;
                }
            });
        }
        int working = 0;
        try {
            List<Future<Boolean>> futures = pool.invokeAll(tasks);
            for (Future<Boolean> f : futures) {
                if (Boolean.TRUE.equals(f.get())) working++;
            }
        } catch (Throwable ignored) {
        } finally {
            pool.shutdownNow();
        }
        saveChannelCache(all);
        return new SyncResult(true, working,
                "Verified: " + working + " working live out of " + targets.size());
    }

    private boolean probeStreamAlive(Channel ch) {
        if (ch == null || ch.url == null) return false;
        String current = ch.url;
        String ua = (ch.userAgent != null && !ch.userAgent.isEmpty()) ? ch.userAgent : DEFAULT_STREAM_UA;
        for (int hop = 0; hop < 3; hop++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(3500);
                conn.setReadTimeout(4000);
                conn.setRequestProperty("User-Agent", ua);
                if (ch.referrer != null && !ch.referrer.isEmpty()) {
                    conn.setRequestProperty("Referer", ch.referrer);
                }
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.isEmpty()) return false;
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code >= 200 && code < 300) {
                    byte[] buf = new byte[128];
                    int read;
                    try (java.io.InputStream is = conn.getInputStream()) {
                        read = is.read(buf);
                    }
                    return read > 0;
                }
                return false;
            } catch (Throwable ignored) {
                return false;
            } finally {
                if (conn != null) {
                    try { conn.disconnect(); } catch (Throwable ignored) {}
                }
            }
        }
        return false;
    }

    public static final class SyncResult {
        public final boolean success;
        public final int count;
        public final String message;
        SyncResult(boolean s, int c, String m) {
            this.success = s;
            this.count = c;
            this.message = m;
        }
    }

    private String fetchUrlFollowingRedirects(String urlStr, int maxRedirects) throws Exception {
        String current = urlStr;
        for (int i = 0; i < maxRedirects; i++) {
            String lo = current != null ? current.trim().toLowerCase(Locale.US) : "";
            if (!lo.startsWith("http://") && !lo.startsWith("https://")) {
                throw new IllegalStateException("Unsupported URL scheme");
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(12_000);
                conn.setReadTimeout(18_000);
                conn.setRequestProperty("User-Agent", DEFAULT_STREAM_UA);
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) {
                        throw new IllegalStateException("Empty redirect Location");
                    }
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    throw new IllegalStateException("HTTP " + code);
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line).append('\n');
                    }
                }
                return sb.toString();
            } finally {
                if (conn != null) {
                    try { conn.disconnect(); } catch (Throwable ignored) {}
                }
            }
        }
        throw new IllegalStateException("Too many redirects");
    }

    private static final Pattern GROUP_PAT = Pattern.compile("group-title=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern LOGO_PAT = Pattern.compile("tvg-logo=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern TVGID_PAT = Pattern.compile("tvg-id=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern UA_PAT = Pattern.compile("(?:http-)?user-agent=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern REF_PAT = Pattern.compile("(?:http-)?referrer=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);

    private static String cleanHeaderVal(String v, String prefix) {
        if (v == null) return "";
        String s = v.trim();
        while (s.startsWith(prefix)) {
            s = s.substring(prefix.length()).trim();
        }
        return s;
    }

    private static String normalizeGroup(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "General";
        String first = raw.split(";")[0].trim();
        if (first.isEmpty() || "Undefined".equalsIgnoreCase(first)) return "General";
        String groupLower = first.toLowerCase(Locale.US);
        // Live cricket / sports channels must always live inside the single Sports category,
        // no matter which open-source playlist they came from (Cricket, Multi-Sport, 🏆 Sports...).
        if (groupLower.contains("cricket") || groupLower.contains("sport")) return "Sports";
        if ("Animation".equalsIgnoreCase(first) || groupLower.contains("kids")) {
            return "Kids";
        }
        return first;
    }

    private static int findExtInfTitleComma(String line) {
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuote = !inQuote;
            } else if (c == ',' && !inQuote) {
                return i;
            }
        }
        return line.lastIndexOf(',');
    }

    public static List<Channel> parseM3uText(String text, boolean markVerified) {
        List<Channel> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String trimmed = text.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            List<Channel> json = parseJsonChannels(trimmed, markVerified);
            if (!json.isEmpty()) return json;
        }
        String curName = null;
        String curGroup = "General";
        String curLogo = "";
        String curTvgId = "";
        String curUa = "";
        String curRef = "";
        try (BufferedReader br = new BufferedReader(new java.io.StringReader(text))) {
            String raw;
            boolean firstLine = true;
            while ((raw = br.readLine()) != null) {
                if (firstLine) {
                    if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
                    firstLine = false;
                }
                String ln = raw.trim();
                if (ln.isEmpty()) continue;
                String loLn = ln.toLowerCase(Locale.US);
                if (loLn.startsWith("#extinf")) {
                    curGroup = "General";
                    curLogo = "";
                    curTvgId = "";
                    curUa = "";
                    curRef = "";
                    Matcher gm = GROUP_PAT.matcher(ln);
                    if (gm.find() && gm.group(1) != null) curGroup = normalizeGroup(gm.group(1));
                    Matcher lm = LOGO_PAT.matcher(ln);
                    if (lm.find() && lm.group(1) != null) curLogo = lm.group(1).trim();
                    Matcher tidm = TVGID_PAT.matcher(ln);
                    if (tidm.find() && tidm.group(1) != null) curTvgId = tidm.group(1).trim();
                    Matcher uam = UA_PAT.matcher(ln);
                    if (uam.find() && uam.group(1) != null) curUa = cleanHeaderVal(uam.group(1), "#EXTVLCOPT:http-user-agent=");
                    Matcher rfm = REF_PAT.matcher(ln);
                    if (rfm.find() && rfm.group(1) != null) curRef = cleanHeaderVal(rfm.group(1), "#EXTVLCOPT:http-referrer=");
                    int comma = findExtInfTitleComma(ln);
                    curName = (comma >= 0 && comma + 1 < ln.length())
                            ? ln.substring(comma + 1).trim() : "Live Channel";
                } else if (loLn.startsWith("#extgrp:")) {
                    curGroup = normalizeGroup(ln.substring("#EXTGRP:".length()).trim());
                } else if (loLn.startsWith("#extvlcopt:http-user-agent=")) {
                    curUa = cleanHeaderVal(ln, ln.substring(0, "#EXTVLCOPT:http-user-agent=".length()));
                } else if (loLn.startsWith("#extvlcopt:http-referrer=")) {
                    curRef = cleanHeaderVal(ln, ln.substring(0, "#EXTVLCOPT:http-referrer=".length()));
                } else if (loLn.startsWith("#extvlcopt:http-referer=")) {
                    curRef = cleanHeaderVal(ln, ln.substring(0, "#EXTVLCOPT:http-referer=".length()));
                } else if (!ln.startsWith("#")) {
                    String loUrl = ln.toLowerCase(Locale.US);
                    if (loUrl.startsWith("http://") || loUrl.startsWith("https://")
                            || loUrl.startsWith("rtsp://") || loUrl.startsWith("rtmp://")
                            || loUrl.startsWith("udp://")) {
                        Channel ch = new Channel();
                        ch.name = (curName != null && !curName.isEmpty()) ? curName : nameFromUrl(ln);
                        ch.group = curGroup;
                        ch.logo = curLogo;
                        ch.tvgId = curTvgId;
                        ch.userAgent = curUa;
                        ch.referrer = curRef;
                        ch.verifiedLive = markVerified ? 1 : -1;
                        ch.url = ln;
                        out.add(ch);
                    }
                    curName = null;
                    curGroup = "General";
                    curLogo = "";
                    curTvgId = "";
                    curUa = "";
                    curRef = "";
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static List<Channel> parseJsonChannels(String text, boolean markVerified) {
        List<Channel> out = new ArrayList<>();
        if (text == null) return out;
        try {
            String t = text.trim();
            JSONArray arr = null;
            if (t.startsWith("[")) {
                arr = new JSONArray(t);
            } else if (t.startsWith("{")) {
                JSONObject root = new JSONObject(t);
                String[] keys = {"channels", "items", "streams", "list", "data", "results", "playlist", "entries"};
                for (String k : keys) {
                    Object v = root.opt(k);
                    if (v instanceof JSONArray) { arr = (JSONArray) v; break; }
                }
                if (arr == null) {
                    String singleUrl = firstNonEmpty(root, "url", "stream", "link", "file", "src", "playUrl", "play_url");
                    if (!singleUrl.isEmpty()) {
                        arr = new JSONArray();
                        arr.put(root);
                    }
                }
            }
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                Object it = arr.opt(i);
                if (it instanceof String) {
                    String u = ((String) it).trim();
                    if (u.contains("://")) {
                        Channel ch = new Channel();
                        ch.name = nameFromUrl(u);
                        ch.url = u;
                        ch.group = "General";
                        ch.verifiedLive = markVerified ? 1 : -1;
                        out.add(ch);
                    }
                    continue;
                }
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String url = firstNonEmpty(o, "url", "stream", "link", "file", "src", "playUrl", "play_url", "manifest", "m3u8");
                if (url.isEmpty()) continue;
                Channel ch = new Channel();
                ch.name = firstNonEmpty(o, "name", "title", "channel", "label", "text");
                if (ch.name.isEmpty()) ch.name = nameFromUrl(url);
                ch.url = url;
                ch.group = normalizeGroup(firstNonEmpty(o, "group", "category", "genre", "type", "country"));
                ch.logo = firstNonEmpty(o, "logo", "icon", "image", "img", "thumb", "thumbnail", "tvg-logo", "iconUrl");
                ch.tvgId = firstNonEmpty(o, "tvg-id", "tvgId", "tvg_id", "epgId", "epg_id");
                ch.userAgent = firstNonEmpty(o, "userAgent", "ua", "user_agent", "http-user-agent");
                ch.referrer = firstNonEmpty(o, "referrer", "referer", "ref", "http-referrer");
                ch.verifiedLive = markVerified ? 1 : -1;
                out.add(ch);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static String firstNonEmpty(JSONObject o, String... keys) {
        if (o == null || keys == null) return "";
        for (String k : keys) {
            if (k == null) continue;
            String v = o.optString(k, "").trim();
            if (!v.isEmpty() && !"null".equalsIgnoreCase(v)) return v;
        }
        return "";
    }

    private static String nameFromUrl(String url) {
        if (url == null) return "Live Channel";
        try {
            String last = android.net.Uri.parse(url).getLastPathSegment();
            if (last != null && !last.trim().isEmpty()) return last.trim();
        } catch (Throwable ignored) {}
        return "Live Channel";
    }

    private List<Channel> loadAllRawChannels() {
        ensureInitialSeed();
        synchronized (CACHE_LOCK) {
            if (memoryCache != null && (!memoryCache.isEmpty() || isUserCleared())) {
                return new ArrayList<>(memoryCache);
            }
            List<Channel> out = new ArrayList<>();
            File f = new File(appCtx.getFilesDir(), CACHE_FILE);
            if (f.exists()) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                    String ln;
                    while ((ln = br.readLine()) != null) sb.append(ln);
                    JSONArray arr = new JSONArray(sb.toString());
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String url = o.optString("url", "");
                        if (url.isEmpty()) continue;
                        Channel ch = new Channel();
                        ch.name = o.optString("name", "Live Channel");
                        ch.url = url;
                        ch.group = normalizeGroup(o.optString("group", "General"));
                        ch.logo = o.optString("logo", "");
                        ch.tvgId = o.optString("tid", "");
                        ch.region = o.optString("reg", REGION_INDIA);
                        ch.userAgent = o.optString("ua", "");
                        ch.referrer = o.optString("ref", "");
                        ch.verifiedLive = o.optInt("ver", -1);
                        out.add(ch);
                    }
                } catch (Throwable ignored) {}
            }
            // Self-heal if cache file was missing/corrupted/empty while user didn't delete IPTV
            if (out.isEmpty() && !isUserCleared()) {
                out = parseM3uText(loadUploadedAssetPlaylistText(), false);
                if (!out.isEmpty()) {
                    memoryCache = new ArrayList<>(out);
                    rawCacheVersion++;
                    dedupCacheList = null;
                    writeChannelCacheLocked(out);
                    return new ArrayList<>(memoryCache);
                }
            }
            memoryCache = new ArrayList<>(out);
            rawCacheVersion++;
            dedupCacheList = null;
            return new ArrayList<>(memoryCache);
        }
    }

    private void saveChannelCache(List<Channel> channels) {
        List<Channel> snapshot = new ArrayList<>();
        if (channels != null) {
            for (Channel src : channels) {
                if (src == null || src.url == null || src.url.isEmpty()) continue;
                Channel c = new Channel();
                c.name = src.name != null ? src.name : "Live Channel";
                c.url = src.url;
                c.group = normalizeGroup(src.group);
                c.logo = src.logo != null ? src.logo : "";
                c.tvgId = src.tvgId != null ? src.tvgId : "";
                c.region = (src.region != null && !src.region.isEmpty()) ? src.region : REGION_INDIA;
                c.userAgent = src.userAgent != null ? src.userAgent : "";
                c.referrer = src.referrer != null ? src.referrer : "";
                c.verifiedLive = src.verifiedLive;
                snapshot.add(c);
            }
        }
        synchronized (CACHE_LOCK) {
            memoryCache = snapshot;
            rawCacheVersion++;
            dedupCacheList = null;
            writeChannelCacheLocked(snapshot);
        }
    }

    private void writeChannelCacheLocked(List<Channel> snapshot) {
        try {
            JSONArray arr = new JSONArray();
            for (Channel ch : snapshot) {
                JSONObject o = new JSONObject();
                o.put("name", ch.name);
                o.put("url", ch.url);
                o.put("group", ch.group);
                o.put("logo", ch.logo);
                if (ch.tvgId != null && !ch.tvgId.isEmpty()) o.put("tid", ch.tvgId);
                if (REGION_GLOBAL.equals(ch.region)) o.put("reg", REGION_GLOBAL);
                if (!ch.userAgent.isEmpty()) o.put("ua", ch.userAgent);
                if (!ch.referrer.isEmpty()) o.put("ref", ch.referrer);
                if (ch.verifiedLive >= 0) o.put("ver", ch.verifiedLive);
                arr.put(o);
            }
            File f = new File(appCtx.getFilesDir(), CACHE_FILE);
            File tmp = new File(appCtx.getFilesDir(), CACHE_FILE + ".tmp");
            try (FileWriter fw = new FileWriter(tmp, false)) {
                fw.write(arr.toString());
            }
            if (!tmp.renameTo(f)) {
                try (FileWriter fw = new FileWriter(f, false)) {
                    fw.write(arr.toString());
                }
                tmp.delete();
            }
        } catch (Throwable ignored) {}
    }

    // ===== MovieBox-Tv Style Country Picker & Public FAST TV Catalogs (6h disk cache) =====

    public static final class CountryItem {
        public final String name;
        public final String code;
        public final String flag;
        public CountryItem(String name, String code, String flag) {
            this.name = name != null ? name : "";
            this.code = code != null ? code : "";
            this.flag = flag != null ? flag : "🌐";
        }
    }

    public String getActiveCountryCode() {
        String c = prefs.getString(KEY_COUNTRY_CODE, "IN");
        return (c == null || c.trim().isEmpty()) ? "IN" : c.trim().toUpperCase(Locale.US);
    }

    public String getActiveCountryName() {
        String n = prefs.getString(KEY_COUNTRY_NAME, "India");
        return (n == null || n.trim().isEmpty()) ? "India" : n.trim();
    }

    public String getActiveCountryFlag() {
        String f = prefs.getString(KEY_COUNTRY_FLAG, "🇮🇳");
        return (f == null || f.trim().isEmpty()) ? "🌐" : f.trim();
    }

    public void setActiveCountry(String code, String name, String flag) {
        String c = (code == null || code.trim().isEmpty()) ? "IN" : code.trim().toUpperCase(Locale.US);
        String n = (name == null || name.trim().isEmpty()) ? c : name.trim();
        String f = (flag == null || flag.trim().isEmpty()) ? "🌐" : flag.trim();
        prefs.edit()
                .putString(KEY_COUNTRY_CODE, c)
                .putString(KEY_COUNTRY_NAME, n)
                .putString(KEY_COUNTRY_FLAG, f)
                .putString(KEY_REGION_FILTER, "IN".equals(c) ? REGION_INDIA : REGION_GLOBAL)
                .apply();
    }

    private File getCountryCacheFile(String code) {
        String safe = (code == null ? "in" : code.toLowerCase(Locale.US)).replaceAll("[^a-z0-9_]", "");
        return new File(appCtx.getCacheDir(), "iptv_country_" + safe + ".json");
    }

    public List<CountryItem> getFallbackCountries() {
        List<CountryItem> list = new ArrayList<>();
        list.add(new CountryItem("Free FAST TV (Global)", COUNTRY_FAST, "📺"));
        list.add(new CountryItem("India", "IN", "🇮🇳"));
        list.add(new CountryItem("India — Regional & Public", COUNTRY_INDIA_PUBLIC, "🇮🇳"));
        list.add(new CountryItem("United States", "US", "🇺🇸"));
        list.add(new CountryItem("United Kingdom", "GB", "🇬🇧"));
        list.add(new CountryItem("Canada", "CA", "🇨🇦"));
        list.add(new CountryItem("Australia", "AU", "🇦🇺"));
        list.add(new CountryItem("United Arab Emirates", "AE", "🇦🇪"));
        list.add(new CountryItem("Singapore", "SG", "🇸🇬"));
        list.add(new CountryItem("Pakistan", "PK", "🇵🇰"));
        list.add(new CountryItem("Bangladesh", "BD", "🇧🇩"));
        list.add(new CountryItem("Nepal", "NP", "🇳🇵"));
        list.add(new CountryItem("Sri Lanka", "LK", "🇱🇰"));
        list.add(new CountryItem("Germany", "DE", "🇩🇪"));
        list.add(new CountryItem("France", "FR", "🇫🇷"));
        list.add(new CountryItem("Japan", "JP", "🇯🇵"));
        list.add(new CountryItem("South Korea", "KR", "🇰🇷"));
        list.add(new CountryItem("Brazil", "BR", "🇧🇷"));
        return list;
    }

    public List<CountryItem> fetchCountriesSync() {
        File cacheFile = new File(appCtx.getCacheDir(), "iptv_countries_list.json");
        long now = System.currentTimeMillis();
        String raw = null;
        if (cacheFile.isFile() && cacheFile.length() > 16
                && (now - cacheFile.lastModified()) < COUNTRIES_LIST_TTL_MS) {
            raw = readFileTextSafe(cacheFile);
        }
        if (raw == null || raw.isEmpty()) {
            try {
                raw = fetchUrlFollowingRedirects(IPTV_ORG_COUNTRIES_API, 4);
                if (raw != null && raw.length() > 20) {
                    try (FileWriter fw = new FileWriter(cacheFile, false)) {
                        fw.write(raw);
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (raw == null || raw.isEmpty()) return getFallbackCountries();
        try {
            JSONArray arr = new JSONArray(raw);
            List<CountryItem> others = new ArrayList<>();
            CountryItem indiaItem = null;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String code = o.optString("code", "").trim().toUpperCase(Locale.US);
                String flag = o.optString("flag", "🌐").trim();
                if (name.isEmpty() || code.isEmpty()) continue;
                if ("IN".equals(code)) {
                    indiaItem = new CountryItem("India", "IN", flag.isEmpty() ? "🇮🇳" : flag);
                } else {
                    others.add(new CountryItem(name, code, flag.isEmpty() ? "🌐" : flag));
                }
            }
            Collections.sort(others, new Comparator<CountryItem>() {
                @Override public int compare(CountryItem a, CountryItem b) {
                    return a.name.compareToIgnoreCase(b.name);
                }
            });
            List<CountryItem> out = new ArrayList<>();
            out.add(new CountryItem("Free FAST TV (Global)", COUNTRY_FAST, "📺"));
            out.add(indiaItem != null ? indiaItem : new CountryItem("India", "IN", "🇮🇳"));
            out.add(new CountryItem("India — Regional & Public", COUNTRY_INDIA_PUBLIC, "🇮🇳"));
            out.addAll(others);
            return out;
        } catch (Throwable ignored) {
            return getFallbackCountries();
        }
    }

    public List<Channel> loadCachedCountryChannels(String code) {
        if (code == null || "IN".equalsIgnoreCase(code)) return new ArrayList<>();
        File f = getCountryCacheFile(code);
        if (!f.isFile() || f.length() < 4) return new ArrayList<>();
        String json = readFileTextSafe(f);
        if (json == null || json.isEmpty()) return new ArrayList<>();
        return parseCachedChannelJson(json, getFavouriteUrls());
    }

    public boolean isCountryCacheFresh(String code) {
        if (code == null || "IN".equalsIgnoreCase(code)) return true;
        File f = getCountryCacheFile(code);
        return f.isFile() && f.length() > 4
                && (System.currentTimeMillis() - f.lastModified()) < COUNTRY_CACHE_TTL_MS;
    }

    public SyncResult syncCountryCatalogSync(String countryCode, String countryName) {
        final String code = (countryCode == null ? "IN" : countryCode.trim().toUpperCase(Locale.US));
        if ("IN".equals(code)) {
            return new SyncResult(true, getChannelCountForRegion(REGION_INDIA), "India channels ready");
        }
        try {
            List<Channel> collected = new ArrayList<>();
            if (COUNTRY_INDIA_PUBLIC.equals(code)) {
                final String[][] inPubSources = new String[][]{
                        {DEFAULT_INDIA_COUNTRY_M3U_URL, "India FTA"},
                        {DEFAULT_HINDI_M3U_URL, "Hindi"},
                        {DEFAULT_BHOJPURI_M3U_URL, "Bhojpuri"},
                        {DEFAULT_TAMIL_M3U_URL, "Tamil"},
                        {DEFAULT_TELUGU_M3U_URL, "Telugu"},
                        {DEFAULT_BENGALI_M3U_URL, "Bengali"},
                        {DEFAULT_MALAYALAM_M3U_URL, "Malayalam"},
                        {DEFAULT_PUNJABI_M3U_URL, "Punjabi"},
                        {DEFAULT_MARATHI_M3U_URL, "Marathi"},
                        {DEFAULT_KANNADA_M3U_URL, "Kannada"},
                        {DEFAULT_GUJARATI_M3U_URL, "Gujarati"},
                        {DEFAULT_ODIA_M3U_URL, "Odia"},
                        {DEFAULT_URDU_M3U_URL, "Urdu"},
                        {DEFAULT_ASSAMESE_M3U_URL, "Assamese"},
                        {"https://iptv-org.github.io/iptv/languages/san.m3u", "Sanskrit"},
                        {"https://iptv-org.github.io/iptv/languages/snd.m3u", "Sindhi"},
                        {"https://iptv-org.github.io/iptv/languages/nep.m3u", "Nepali"},
                        {"https://iptv-org.github.io/iptv/languages/kas.m3u", "Kashmiri"},
                        {"https://iptv-org.github.io/iptv/languages/kok.m3u", "Konkani"},
                        {DEFAULT_SPORTS_M3U_URL, "Sports"},
                        {DEFAULT_NEWS_M3U_URL, "News"},
                        {DEFAULT_ENT_M3U_URL, "Entertainment"},
                        {"https://iptv-org.github.io/iptv/categories/movies.m3u", "Movies"},
                        {"https://iptv-org.github.io/iptv/categories/music.m3u", "Music"},
                        {"https://iptv-org.github.io/iptv/categories/kids.m3u", "Kids"},
                        {"https://iptv-org.github.io/iptv/categories/religious.m3u", "Religious"},
                        {"https://iptv-org.github.io/iptv/categories/documentary.m3u", "Documentary"},
                        {"https://iptv-org.github.io/iptv/categories/comedy.m3u", "Comedy"},
                        {"https://iptv-org.github.io/iptv/categories/education.m3u", "Education"},
                        {"https://iptv-org.github.io/iptv/categories/lifestyle.m3u", "Lifestyle"},
                        {"https://iptv-org.github.io/iptv/categories/culture.m3u", "Culture"},
                        {"https://iptv-org.github.io/iptv/categories/classic.m3u", "Classic"},
                        {"https://iptv-org.github.io/iptv/categories/legislative.m3u", "Legislative"},
                        {"https://iptv-org.github.io/iptv/categories/cooking.m3u", "Cooking"},
                        {"https://iptv-org.github.io/iptv/categories/travel.m3u", "Travel"}
                };
                ExecutorService pool = Executors.newFixedThreadPool(4);
                List<Future<List<Channel>>> futures = new ArrayList<>();
                for (final String[] src : inPubSources) {
                    futures.add(pool.submit(new Callable<List<Channel>>() {
                        @Override public List<Channel> call() {
                            try {
                                String body = fetchUrlFollowingRedirects(src[0], 4);
                                if (body == null || body.isEmpty()) return Collections.emptyList();
                                List<Channel> parsed = parseM3uText(body, false);
                                for (Channel c : parsed) {
                                    if (c != null) {
                                        if (c.group == null || c.group.trim().isEmpty()
                                                || "General".equalsIgnoreCase(c.group)) {
                                            c.group = src[1];
                                        }
                                        c.region = REGION_INDIA;
                                    }
                                }
                                return parsed;
                            } catch (Throwable ignored) {
                                return Collections.emptyList();
                            }
                        }
                    }));
                }
                pool.shutdown();
                for (Future<List<Channel>> fut : futures) {
                    try {
                        List<Channel> batch = fut.get();
                        if (batch != null) collected.addAll(batch);
                    } catch (Throwable ignored) {}
                }
            } else if (COUNTRY_FAST.equals(code)) {
                final String[][] fastSources = new String[][]{
                        {FAST_LOCALNOW_URL, "Local Now"},
                        {FAST_VIZIO_URL, "Vizio TV"},
                        {FAST_FIRETV_URL, "Fire TV"},
                        {FAST_TDT_URL, "TDT Global"},
                        {FAST_DHANY_URL, "FAST Channels"}
                };
                ExecutorService pool = Executors.newFixedThreadPool(3);
                List<Future<List<Channel>>> futures = new ArrayList<>();
                for (final String[] src : fastSources) {
                    futures.add(pool.submit(new Callable<List<Channel>>() {
                        @Override public List<Channel> call() {
                            try {
                                String body = fetchUrlFollowingRedirects(src[0], 4);
                                if (body == null || body.isEmpty()) return Collections.emptyList();
                                List<Channel> parsed = parseM3uText(body, false);
                                for (Channel c : parsed) {
                                    if (c != null) {
                                        if (c.group == null || c.group.trim().isEmpty()
                                                || "General".equalsIgnoreCase(c.group)) {
                                            c.group = src[1];
                                        }
                                        c.region = REGION_GLOBAL;
                                    }
                                }
                                return parsed;
                            } catch (Throwable ignored) {
                                return Collections.emptyList();
                            }
                        }
                    }));
                }
                pool.shutdown();
                for (Future<List<Channel>> fut : futures) {
                    try {
                        List<Channel> batch = fut.get();
                        if (batch != null) collected.addAll(batch);
                    } catch (Throwable ignored) {}
                }
            } else {
                String url = "https://iptv-org.github.io/iptv/countries/" + code.toLowerCase(Locale.US) + ".m3u";
                String body = fetchUrlFollowingRedirects(url, 4);
                if (body == null || body.isEmpty()) {
                    return new SyncResult(false, 0, "No playlist available for " + countryName);
                }
                List<Channel> parsed = parseM3uText(body, false);
                for (Channel c : parsed) {
                    if (c != null) c.region = REGION_GLOBAL;
                }
                collected.addAll(parsed);
            }

            // Deduplicate by lowercase name + url
            Set<String> seen = new HashSet<>();
            Set<String> favs = getFavouriteUrls();
            List<Channel> dedup = new ArrayList<>();
            for (Channel ch : collected) {
                if (ch == null || ch.url == null || ch.url.trim().isEmpty()) continue;
                String key = (ch.name != null ? ch.name.toLowerCase(Locale.US) : "") + "|" + ch.url;
                if (!seen.add(key)) continue;
                ch.isFavourite = favs.contains(ch.url);
                ch.group = normalizeGroup(ch.group);
                dedup.add(ch);
            }

            if (dedup.isEmpty()) {
                return new SyncResult(false, 0, "No live channels returned for " + countryName);
            }

            saveCountryCache(code, dedup);
            return new SyncResult(true, dedup.size(),
                    countryName + " loaded: " + dedup.size() + " channels");
        } catch (Throwable t) {
            return new SyncResult(false, 0, "Failed to load " + countryName + ": "
                    + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
        }
    }

    private void saveCountryCache(String code, List<Channel> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Channel ch : list) {
                JSONObject o = new JSONObject();
                o.put("name", ch.name != null ? ch.name : "");
                o.put("url", ch.url != null ? ch.url : "");
                o.put("group", ch.group != null ? ch.group : "General");
                o.put("logo", ch.logo != null ? ch.logo : "");
                if (ch.tvgId != null && !ch.tvgId.isEmpty()) o.put("tid", ch.tvgId);
                if (ch.userAgent != null && !ch.userAgent.isEmpty()) o.put("ua", ch.userAgent);
                if (ch.referrer != null && !ch.referrer.isEmpty()) o.put("ref", ch.referrer);
                arr.put(o);
            }
            File f = getCountryCacheFile(code);
            try (FileWriter fw = new FileWriter(f, false)) {
                fw.write(arr.toString());
            }
        } catch (Throwable ignored) {}
    }

    private List<Channel> parseCachedChannelJson(String json, Set<String> favs) {
        List<Channel> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String url = o.optString("url", "").trim();
                if (url.isEmpty()) continue;
                Channel c = new Channel();
                c.name = o.optString("name", "Live Channel");
                c.url = url;
                c.group = normalizeGroup(o.optString("group", "General"));
                c.logo = o.optString("logo", "");
                c.tvgId = o.optString("tid", "");
                c.userAgent = o.optString("ua", "");
                c.referrer = o.optString("ref", "");
                c.region = REGION_GLOBAL;
                c.isFavourite = favs != null && favs.contains(url);
                out.add(c);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private String readFileTextSafe(File f) {
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            StringBuilder sb = new StringBuilder((int) Math.min(f.length(), 1024 * 1024));
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) != -1) sb.append(buf, 0, n);
            return sb.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
