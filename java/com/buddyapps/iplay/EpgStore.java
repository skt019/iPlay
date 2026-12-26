package com.buddyapps.iplay;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Xml;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

/**
 * XMLTV Electronic Program Guide (EPG) store supporting .xml and .xml.gz sources
 * (pre-seeded with live GitHub Indian XMLTV sources + custom EPG URLs).
 */
public class EpgStore {
    public static final String DEFAULT_INDIA_EPG_URL = "https://avkb.short.gy/jioepg.xml.gz";
    public static final String DEFAULT_FULL_EPG_URL = "https://avkb.short.gy/epg.xml.gz";
    public static final String DEFAULT_TATAPLAY_EPG_URL = "https://avkb.short.gy/tsepg.xml.gz";
    public static final String FALLBACK_JIOTV_EPG_URL = "https://mitthu786.github.io/tvepg/jiotv/epg.xml.gz";
    public static final String OTT_EPG_WEB_URL = "https://tsneh-tvepg.vercel.app/";

    private static final String PREFS = "iplay_epg_prefs";
    private static final String KEY_EPG_URLS = "epg_source_urls";
    private static final String KEY_LAST_SYNC = "epg_last_sync_ms";
    private static final String KEY_SEEDED = "epg_seeded_v3";
    private static final String CACHE_FILE = "epg_guide_cache.json";

    public static final class Program {
        public String channelKey;
        public String title;
        public String desc;
        public String category;
        public long startMs;
        public long stopMs;

        public boolean isLiveAt(long nowMs) {
            return startMs > 0 && stopMs > startMs && nowMs >= startMs && nowMs < stopMs;
        }
    }

    public static final class ChannelGuide {
        public final IptvStore.Channel channel;
        public final List<Program> programs;
        public Program liveNow;
        public Program upNext;

        ChannelGuide(IptvStore.Channel ch, List<Program> progs, Program live, Program next) {
            this.channel = ch;
            this.programs = progs;
            this.liveNow = live;
            this.upNext = next;
        }
    }

    private static final Object LOCK = new Object();
    private static Map<String, List<Program>> memGuide = null;

    private final Context appCtx;
    private final SharedPreferences prefs;

    public EpgStore(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ensureSeeded();
    }

    private void ensureSeeded() {
        if (prefs.getBoolean(KEY_SEEDED, false)) return;
        List<String> defaults = new ArrayList<>();
        defaults.add(DEFAULT_FULL_EPG_URL);
        defaults.add(DEFAULT_TATAPLAY_EPG_URL);
        defaults.add(DEFAULT_INDIA_EPG_URL);
        defaults.add(FALLBACK_JIOTV_EPG_URL);
        saveEpgUrls(defaults);
        prefs.edit().putBoolean(KEY_SEEDED, true).apply();
    }

    public void addEpgUrl(String url) {
        if (url == null) return;
        String u = url.trim();
        if (u.isEmpty()) return;
        List<String> list = getEpgUrls();
        if (!list.contains(u)) {
            list.add(0, u);
            saveEpgUrls(list);
        }
    }

    public void restoreDefaultEpgUrls() {
        prefs.edit().putBoolean(KEY_SEEDED, false).apply();
        ensureSeeded();
    }

    public List<String> getEpgUrls() {
        List<String> out = new ArrayList<>();
        String raw = prefs.getString(KEY_EPG_URLS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String u = arr.optString(i, "").trim();
                if (!u.isEmpty()) out.add(u);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public void saveEpgUrls(List<String> urls) {
        JSONArray arr = new JSONArray();
        LinkedHashSet<String> clean = new LinkedHashSet<>();
        if (urls != null) {
            for (String u : urls) {
                if (u != null && !u.trim().isEmpty()) clean.add(u.trim());
            }
        }
        for (String u : clean) arr.put(u);
        prefs.edit().putString(KEY_EPG_URLS, arr.toString()).putBoolean(KEY_SEEDED, true).apply();
    }

    public void clearEpg() {
        saveEpgUrls(new ArrayList<String>());
        prefs.edit().putLong(KEY_LAST_SYNC, 0L).apply();
        synchronized (LOCK) {
            memGuide = new HashMap<>();
        }
        File f = new File(appCtx.getFilesDir(), CACHE_FILE);
        if (f.exists()) f.delete();
    }

    public long getLastSyncMs() {
        return prefs.getLong(KEY_LAST_SYNC, 0L);
    }

    public boolean hasProgramsCached() {
        return !getGuideMap().isEmpty();
    }

    public static String normalizeChannelName(String raw) {
        if (raw == null) return "";
        String s = raw.toLowerCase(Locale.US)
                .replace("&amp;", "and")
                .replace("&", "and")
                .replace("+", "plus");
        // Strip common resolution/region suffixes so "Sony SAB HD" matches "Sony SAB"
        s = s.replaceAll("\\b(hd|sd|fhd|uhd|4k|in|india|tv|channel|live)\\b", "");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public Map<String, List<Program>> getGuideMap() {
        synchronized (LOCK) {
            if (memGuide != null) return memGuide;
        }
        Map<String, List<Program>> loaded = loadCache();
        synchronized (LOCK) {
            if (memGuide == null) memGuide = loaded;
            return memGuide;
        }
    }

    /** Matches programmes for a given channel and dayOffset (0=Today, 1=Tomorrow, -1=Yesterday). */
    public List<ChannelGuide> buildChannelGuides(
            List<IptvStore.Channel> channels,
            int dayOffset,
            String searchQuery,
            boolean liveOnlyFilter) {
        Map<String, List<Program>> guide = getGuideMap();
        long nowMs = System.currentTimeMillis();
        long[] dayWindow = getDayWindowMs(dayOffset);
        long winStart = dayWindow[0];
        long winEnd = dayWindow[1];
        String q = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.US) : "";

        List<ChannelGuide> result = new ArrayList<>();
        for (IptvStore.Channel ch : channels) {
            List<Program> all = findProgramsForChannel(guide, ch);
            List<Program> dayProgs = new ArrayList<>();
            Program liveNow = null;
            Program upNext = null;
            if (all != null) {
                for (Program p : all) {
                    if (p.isLiveAt(nowMs) && liveNow == null) {
                        liveNow = p;
                    } else if (p.startMs > nowMs && upNext == null) {
                        upNext = p;
                    }
                    if (p.stopMs > winStart && p.startMs < winEnd) {
                        dayProgs.add(p);
                    }
                }
            }
            if (liveOnlyFilter && liveNow == null) continue;
            if (!q.isEmpty()) {
                boolean match = ch.name != null && ch.name.toLowerCase(Locale.US).contains(q);
                if (!match && liveNow != null && liveNow.title != null
                        && liveNow.title.toLowerCase(Locale.US).contains(q)) {
                    match = true;
                }
                if (!match) {
                    for (Program p : dayProgs) {
                        if (p.title != null && p.title.toLowerCase(Locale.US).contains(q)) {
                            match = true;
                            break;
                        }
                    }
                }
                if (!match) continue;
            }
            if (!dayProgs.isEmpty() || liveNow != null) {
                result.add(new ChannelGuide(ch, dayProgs, liveNow, upNext));
            }
        }
        // Channels with live programme first, then favourites, then original order
        Collections.sort(result, new Comparator<ChannelGuide>() {
            @Override public int compare(ChannelGuide a, ChannelGuide b) {
                boolean aLive = a.liveNow != null;
                boolean bLive = b.liveNow != null;
                if (aLive != bLive) return aLive ? -1 : 1;
                if (a.channel.isFavourite != b.channel.isFavourite) return a.channel.isFavourite ? -1 : 1;
                return 0;
            }
        });
        return result;
    }

    private static String normalizeTvgId(String raw) {
        if (raw == null) return "";
        return raw.trim().toLowerCase(Locale.US);
    }

    private List<Program> findProgramsForChannel(Map<String, List<Program>> guide, IptvStore.Channel ch) {
        if (ch == null || guide == null || guide.isEmpty()) return null;
        // 1) Exact tvg-id match (e.g. "ts840", "144")
        if (ch.tvgId != null && !ch.tvgId.trim().isEmpty()) {
            String idKey = "id:" + normalizeTvgId(ch.tvgId);
            List<Program> byId = guide.get(idKey);
            if (byId != null && !byId.isEmpty()) return byId;
            List<Program> byNormId = guide.get(normalizeChannelName(ch.tvgId));
            if (byNormId != null && !byNormId.isEmpty()) return byNormId;
        }
        // 2) Normalized channel display name
        String key = normalizeChannelName(ch.name);
        if (key.isEmpty()) return null;
        List<Program> all = guide.get(key);
        if (all != null) return all;
        if (key.length() > 3) {
            for (Map.Entry<String, List<Program>> e : guide.entrySet()) {
                String ek = e.getKey();
                if (ek.startsWith("id:")) continue;
                if (ek.equals(key) || ek.startsWith(key) || key.startsWith(ek)) {
                    return e.getValue();
                }
            }
        }
        return null;
    }

    public Program getLiveProgramForChannel(IptvStore.Channel ch) {
        if (ch == null) return null;
        List<Program> all = findProgramsForChannel(getGuideMap(), ch);
        if (all == null) return null;
        long now = System.currentTimeMillis();
        for (Program p : all) {
            if (p.isLiveAt(now)) return p;
        }
        return null;
    }

    public static float getLiveProgress(Program p, long nowMs) {
        if (p == null || p.stopMs <= p.startMs) return 0f;
        float ratio = (nowMs - p.startMs) / (float) (p.stopMs - p.startMs);
        return Math.max(0f, Math.min(1f, ratio));
    }

    public Program getLiveProgramForChannel(String channelName) {
        if (channelName == null || channelName.isEmpty()) return null;
        String key = normalizeChannelName(channelName);
        List<Program> all = getGuideMap().get(key);
        if (all == null) return null;
        long now = System.currentTimeMillis();
        for (Program p : all) {
            if (p.isLiveAt(now)) return p;
        }
        return null;
    }

    public Map<String, Program> getLiveProgramSnapshot(List<IptvStore.Channel> channels) {
        Map<String, Program> snap = new HashMap<>();
        if (channels == null || channels.isEmpty()) return snap;
        Map<String, List<Program>> guide = getGuideMap();
        if (guide.isEmpty()) return snap;
        long now = System.currentTimeMillis();
        for (IptvStore.Channel ch : channels) {
            if (ch == null || ch.url == null) continue;
            List<Program> all = findProgramsForChannel(guide, ch);
            if (all == null) continue;
            for (Program p : all) {
                if (p.isLiveAt(now)) {
                    snap.put(ch.url, p);
                    break;
                }
            }
        }
        return snap;
    }

    private static long[] getDayWindowMs(int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, dayOffset);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        long end = cal.getTimeInMillis();
        return new long[]{start, end};
    }

    public static String formatTimeRange(long startMs, long stopMs) {
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return fmt.format(new Date(startMs)) + " – " + fmt.format(new Date(stopMs));
    }

    public int syncEpgFromSources(List<IptvStore.Channel> knownChannels) {
        List<String> urls = getEpgUrls();
        if (urls.isEmpty()) {
            urls.add(DEFAULT_INDIA_EPG_URL);
            saveEpgUrls(urls);
        }
        Set<String> wantedNorms = new HashSet<>();
        Set<String> wantedIds = new HashSet<>();
        if (knownChannels != null) {
            for (IptvStore.Channel ch : knownChannels) {
                String n = normalizeChannelName(ch.name);
                if (!n.isEmpty()) wantedNorms.add(n);
                if (ch.tvgId != null && !ch.tvgId.trim().isEmpty()) {
                    wantedIds.add(normalizeTvgId(ch.tvgId));
                }
            }
        }

        long now = System.currentTimeMillis();
        long minTime = now - 12L * 3600L * 1000L;
        long maxTime = now + 48L * 3600L * 1000L;

        Map<String, List<Program>> merged = new LinkedHashMap<>();
        for (String url : urls) {
            fetchAndParseXmltv(url, wantedNorms, wantedIds, minTime, maxTime, merged);
        }
        if (merged.isEmpty() && urls.contains(DEFAULT_INDIA_EPG_URL)) {
            fetchAndParseXmltv(FALLBACK_JIOTV_EPG_URL, wantedNorms, wantedIds, minTime, maxTime, merged);
        }
        if (!merged.isEmpty()) {
            for (List<Program> list : merged.values()) {
                Collections.sort(list, new Comparator<Program>() {
                    @Override public int compare(Program a, Program b) {
                        return Long.compare(a.startMs, b.startMs);
                    }
                });
            }
            synchronized (LOCK) {
                memGuide = merged;
            }
            saveCache(merged);
            prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply();
        }
        int totalProgs = 0;
        for (List<Program> l : merged.values()) totalProgs += l.size();
        return totalProgs;
    }

    private void fetchAndParseXmltv(
            String urlStr, Set<String> wantedNorms, Set<String> wantedIds, long minTime, long maxTime,
            Map<String, List<Program>> out) {
        if (urlStr == null) return;
        String lower = urlStr.trim().toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return;
        HttpURLConnection conn = null;
        InputStream rawIn = null;
        try {
            String current = urlStr.trim();
            boolean connected = false;
            for (int hop = 0; hop < 4; hop++) {
                String cLo = current.toLowerCase(Locale.US);
                if (!cLo.startsWith("http://") && !cLo.startsWith("https://")) return;
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(9000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "iPlay-Android/11.6");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    conn = null;
                    if (loc == null || loc.isEmpty()) return;
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    conn.disconnect();
                    conn = null;
                    return;
                }
                connected = true;
                break;
            }
            if (!connected || conn == null) return;
            String ct = conn.getContentType();
            boolean isGz = current.toLowerCase(Locale.US).endsWith(".gz")
                    || (ct != null && ct.toLowerCase(Locale.US).contains("gzip"));
            BufferedInputStream bis = new BufferedInputStream(conn.getInputStream(), 16384);
            bis.mark(4);
            int b1 = bis.read();
            int b2 = bis.read();
            bis.reset();
            if (b1 == 0x1f && b2 == 0x8b) isGz = true;
            rawIn = isGz ? new GZIPInputStream(bis, 16384) : bis;

            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
            parser.setInput(rawIn, "UTF-8");

            Map<String, String> idToNorm = new HashMap<>();
            String curChannelId = null;
            Program curProg = null;
            String curTag = null;
            StringBuilder textBuf = new StringBuilder(128);
            SimpleDateFormat tzFmt = new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US);
            SimpleDateFormat utcFmt = new SimpleDateFormat("yyyyMMddHHmmss", Locale.US);
            utcFmt.setTimeZone(TimeZone.getTimeZone("UTC"));

            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    curTag = parser.getName();
                    textBuf.setLength(0);
                    if ("channel".equals(curTag)) {
                        curChannelId = parser.getAttributeValue(null, "id");
                    } else if ("programme".equals(curTag)) {
                        String chId = parser.getAttributeValue(null, "channel");
                        String norm = chId != null ? idToNorm.get(chId) : null;
                        if (norm == null && chId != null) {
                            String idLo = normalizeTvgId(chId);
                            if (wantedIds.contains(idLo)) {
                                norm = "id:" + idLo;
                            } else {
                                String direct = normalizeChannelName(chId);
                                if (wantedNorms.isEmpty() || wantedNorms.contains(direct)) norm = direct;
                            }
                        }
                        if (norm != null) {
                            long sMs = parseXmltvTime(parser.getAttributeValue(null, "start"), tzFmt, utcFmt);
                            long eMs = parseXmltvTime(parser.getAttributeValue(null, "stop"), tzFmt, utcFmt);
                            if (sMs > 0 && eMs > sMs && eMs >= minTime && sMs <= maxTime) {
                                curProg = new Program();
                                curProg.channelKey = norm;
                                curProg.startMs = sMs;
                                curProg.stopMs = eMs;
                            }
                        }
                    }
                } else if (event == XmlPullParser.TEXT) {
                    String txt = parser.getText();
                    if (txt != null && curTag != null && textBuf.length() < 4096) {
                        textBuf.append(txt);
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String name = parser.getName();
                    String val = textBuf.toString().trim();
                    if (!val.isEmpty()) {
                        if (curChannelId != null && "display-name".equals(name)) {
                            String norm = normalizeChannelName(val);
                            if (!norm.isEmpty() && !idToNorm.containsKey(curChannelId)
                                    && (wantedNorms.isEmpty() || wantedNorms.contains(norm))) {
                                idToNorm.put(curChannelId, norm);
                            }
                        } else if (curProg != null) {
                            if ("title".equals(name) && curProg.title == null) {
                                curProg.title = val;
                            } else if ("desc".equals(name) && curProg.desc == null) {
                                curProg.desc = val;
                            } else if ("category".equals(name) && curProg.category == null) {
                                curProg.category = val;
                            }
                        }
                    }
                    textBuf.setLength(0);
                    if ("channel".equals(name)) {
                        curChannelId = null;
                    } else if ("programme".equals(name)) {
                        if (curProg != null && curProg.title != null && !curProg.title.isEmpty()) {
                            List<Program> list = out.get(curProg.channelKey);
                            if (list == null) {
                                list = new ArrayList<>();
                                out.put(curProg.channelKey, list);
                            }
                            if (list.size() < 80) {
                                list.add(curProg);
                            }
                        }
                        curProg = null;
                    }
                    curTag = null;
                }
                event = parser.next();
            }
        } catch (Throwable ignored) {
        } finally {
            if (rawIn != null) try { rawIn.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static long parseXmltvTime(String raw, SimpleDateFormat tzFmt, SimpleDateFormat utcFmt) {
        if (raw == null) return 0L;
        String s = raw.trim();
        if (s.length() < 14) return 0L;
        try {
            String base = s.substring(0, 14);
            String rest = s.substring(14).trim();
            if (!rest.isEmpty() && (rest.charAt(0) == '+' || rest.charAt(0) == '-')) {
                String normOff = rest.replace(":", "");
                if (normOff.length() >= 5) {
                    normOff = normOff.substring(0, 5);
                } else if (normOff.length() == 3) {
                    normOff = normOff + "00";
                }
                if (normOff.length() == 5) {
                    Date d = tzFmt.parse(base + " " + normOff);
                    return d != null ? d.getTime() : 0L;
                }
            }
            Date d = utcFmt.parse(base);
            return d != null ? d.getTime() : 0L;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private void saveCache(Map<String, List<Program>> map) {
        File target = new File(appCtx.getFilesDir(), CACHE_FILE);
        File tmp = new File(appCtx.getFilesDir(), CACHE_FILE + ".tmp");
        try {
            JSONObject root = new JSONObject();
            for (Map.Entry<String, List<Program>> e : map.entrySet()) {
                JSONArray arr = new JSONArray();
                for (Program p : e.getValue()) {
                    JSONObject o = new JSONObject();
                    o.put("t", p.title);
                    o.put("d", p.desc != null ? p.desc : "");
                    o.put("c", p.category != null ? p.category : "");
                    o.put("s", p.startMs);
                    o.put("e", p.stopMs);
                    arr.put(o);
                }
                root.put(e.getKey(), arr);
            }
            try (java.io.OutputStreamWriter osw = new java.io.OutputStreamWriter(
                    new java.io.FileOutputStream(tmp), "UTF-8")) {
                osw.write(root.toString());
                osw.flush();
            }
            if (!tmp.renameTo(target)) {
                if (target.exists()) target.delete();
                tmp.renameTo(target);
            }
        } catch (Throwable ignored) {
            if (tmp.exists()) tmp.delete();
        }
    }

    private Map<String, List<Program>> loadCache() {
        Map<String, List<Program>> map = new LinkedHashMap<>();
        File f = new File(appCtx.getFilesDir(), CACHE_FILE);
        if (!f.exists()) return map;
        long pruneBefore = System.currentTimeMillis() - 6L * 3600L * 1000L;
        try (BufferedInputStream bis = new BufferedInputStream(new java.io.FileInputStream(f), 16384)) {
            byte[] buf = new byte[8192];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            int n;
            while ((n = bis.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject root = new JSONObject(bos.toString("UTF-8"));
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONArray arr = root.optJSONArray(k);
                if (arr == null) continue;
                List<Program> list = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Program p = new Program();
                    p.channelKey = k;
                    p.title = o.optString("t", "");
                    p.desc = o.optString("d", "");
                    p.category = o.optString("c", "");
                    p.startMs = o.optLong("s", 0L);
                    p.stopMs = o.optLong("e", 0L);
                    if (!p.title.isEmpty() && p.stopMs >= pruneBefore) list.add(p);
                }
                if (!list.isEmpty()) map.put(k, list);
            }
        } catch (Throwable ignored) {}
        return map;
    }
}
