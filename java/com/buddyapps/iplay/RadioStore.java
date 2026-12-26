package com.buddyapps.iplay;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Built-in Radio Browser directory store:
 * Fetches global, Indian, genre, and search-matched stations from Radio Browser API,
 * caches results locally, and persists Saved / Favourite radio stations.
 */
public class RadioStore {
    private static final String[] API_HOSTS = {
            "https://de1.api.radio-browser.info",
            "https://fi1.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
            "https://all.api.radio-browser.info"
    };
    private static final String PREFS = "iplay_radio_store";
    private static final String KEY_CACHE = "radio_cached_json";
    private static final String KEY_FAVS = "radio_fav_json";
    private static final String KEY_COUNTRIES = "radio_countries_json";

    public static final class CountryOption {
        public String code;
        public String name;
        public int stationCount;
    }

    public static final class Station {
        public String id;
        public String name;
        public String streamUrl;
        public String country;
        public String tags;
        public String codec;
        public int bitrate;
        public String faviconUrl;
        public boolean isFavourite;
    }

    private final SharedPreferences prefs;

    public RadioStore(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Station> getCachedStations() {
        return parseJsonArray(prefs.getString(KEY_CACHE, "[]"));
    }

    public List<Station> getFavouriteStations() {
        List<Station> favs = parseJsonArray(prefs.getString(KEY_FAVS, "[]"));
        for (Station s : favs) s.isFavourite = true;
        return favs;
    }

    public boolean isFavourite(String streamUrl) {
        if (streamUrl == null) return false;
        for (Station s : getFavouriteStations()) {
            if (streamUrl.equals(s.streamUrl)) return true;
        }
        return false;
    }

    public boolean toggleFavourite(Station st) {
        if (st == null || st.streamUrl == null || st.streamUrl.isEmpty()) return false;
        List<Station> favs = getFavouriteStations();
        boolean removed = false;
        for (int i = favs.size() - 1; i >= 0; i--) {
            if (st.streamUrl.equals(favs.get(i).streamUrl)) {
                favs.remove(i);
                removed = true;
            }
        }
        if (!removed) {
            if (st.name == null || st.name.trim().isEmpty()) {
                Station known = findStationByUrl(st.streamUrl);
                if (known != null && known.name != null && !known.name.trim().isEmpty()) {
                    st.name = known.name;
                    if (st.country == null || st.country.isEmpty()) st.country = known.country;
                    if (st.tags == null || st.tags.isEmpty()) st.tags = known.tags;
                    if (st.faviconUrl == null || st.faviconUrl.isEmpty()) st.faviconUrl = known.faviconUrl;
                    if (st.bitrate <= 0) st.bitrate = known.bitrate;
                } else {
                    st.name = "Live Radio";
                }
            }
            st.isFavourite = true;
            favs.add(0, st);
        } else {
            st.isFavourite = false;
        }
        prefs.edit().putString(KEY_FAVS, toJsonArray(favs).toString()).apply();
        return !removed;
    }

    public boolean addFavouriteIfAbsent(Station st) {
        if (st == null || st.streamUrl == null || st.streamUrl.isEmpty()) return false;
        if (isFavourite(st.streamUrl)) return false;
        return toggleFavourite(st);
    }

    public Station findStationByUrl(String streamUrl) {
        if (streamUrl == null || streamUrl.isEmpty()) return null;
        for (Station s : getFavouriteStations()) {
            if (streamUrl.equals(s.streamUrl)) return s;
        }
        for (Station s : getCachedStations()) {
            if (streamUrl.equals(s.streamUrl)) return s;
        }
        return null;
    }

    public static class LocalCountryResult {
        public String code = "";
        public String name = "";
        public String source = "";
    }

    /** Detects local 2-letter ISO country via SIM/network, permitted Location+Geocoder, or IP geolocation; null on failure. */
    public LocalCountryResult detectLocalCountry(Context ctx) {
        if (ctx == null) return null;
        Context appCtx = ctx.getApplicationContext();

        // 1) Permitted coarse/fine GPS/network location + Geocoder (non-blocking lastKnownLocation only)
        try {
            boolean perm = appCtx.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (perm) {
                android.location.LocationManager lm =
                        (android.location.LocationManager) appCtx.getSystemService(Context.LOCATION_SERVICE);
                if (lm != null && android.location.Geocoder.isPresent()) {
                    android.location.Location loc = null;
                    try { loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER); } catch (Throwable ignored) {}
                    if (loc == null) {
                        try { loc = lm.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER); } catch (Throwable ignored) {}
                    }
                    if (loc != null) {
                        android.location.Geocoder geo = new android.location.Geocoder(appCtx, Locale.ENGLISH);
                        @SuppressWarnings("deprecation")
                        List<android.location.Address> list = geo.getFromLocation(loc.getLatitude(), loc.getLongitude(), 1);
                        if (list != null && !list.isEmpty()) {
                            String cc = list.get(0).getCountryCode();
                            String cn = list.get(0).getCountryName();
                            if (cc != null && cc.trim().length() == 2) {
                                LocalCountryResult r = new LocalCountryResult();
                                r.code = cc.trim().toUpperCase(Locale.US);
                                r.name = (cn != null && !cn.trim().isEmpty())
                                        ? cn.trim() : new Locale("", r.code).getDisplayCountry(Locale.ENGLISH);
                                r.source = "location";
                                return r;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 2) Cellular network / SIM country ISO (fast, zero GPS/network prompt)
        try {
            android.telephony.TelephonyManager tm =
                    (android.telephony.TelephonyManager) appCtx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                String iso = tm.getNetworkCountryIso();
                if (iso == null || iso.trim().length() != 2) iso = tm.getSimCountryIso();
                if (iso != null && iso.trim().length() == 2) {
                    LocalCountryResult r = new LocalCountryResult();
                    r.code = iso.trim().toUpperCase(Locale.US);
                    r.name = new Locale("", r.code).getDisplayCountry(Locale.ENGLISH);
                    r.source = "network";
                    return r;
                }
            }
        } catch (Throwable ignored) {}

        // 3) Lightweight IP geolocation fallback (works cleanly on Wi-Fi / Android TV without SIM)
        String[] geoUrls = {"https://ipwho.is/", "https://ipapi.co/json/"};
        for (String u : geoUrls) {
            HttpURLConnection conn = null;
            BufferedReader br = null;
            try {
                conn = (HttpURLConnection) new URL(u).openConnection();
                conn.setConnectTimeout(2600);
                conn.setReadTimeout(2600);
                conn.setRequestProperty("User-Agent", "iPlay-Android/10.09");
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            sb.append(line);
                            if (sb.length() > 64 * 1024) break;
                        }
                    }
                    JSONObject obj = new JSONObject(sb.toString());
                    String cc = obj.optString("country_code", "").trim();
                    String cn = obj.optString("country", "").trim();
                    if (cn.isEmpty()) cn = obj.optString("country_name", "").trim();
                    if (cc.length() == 2) {
                        LocalCountryResult r = new LocalCountryResult();
                        r.code = cc.toUpperCase(Locale.US);
                        r.name = !cn.isEmpty() ? cn : new Locale("", r.code).getDisplayCountry(Locale.ENGLISH);
                        r.source = "ip";
                        return r;
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (br != null) try { br.close(); } catch (Throwable ignored) {}
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }

    public List<Station> fetchStations(String category, String searchQuery) {
        return fetchStations(category, "", searchQuery);
    }

    public List<Station> fetchStations(String category, String countryCode, String searchQuery) {
        String q = searchQuery != null ? searchQuery.trim() : "";
        String cc = countryCode != null ? countryCode.trim().toUpperCase(Locale.US) : "";
        String path;
        try {
            if (!q.isEmpty()) {
                path = "/json/stations/search?name=" + URLEncoder.encode(q, "UTF-8")
                        + "&limit=60&hidebroken=true&order=clickcount&reverse=true";
                if ("Country".equalsIgnoreCase(category) && !cc.isEmpty()) {
                    path += "&countrycode=" + URLEncoder.encode(cc, "UTF-8");
                } else if ("India".equalsIgnoreCase(category)) {
                    path += "&countrycode=IN";
                }
            } else if ("Country".equalsIgnoreCase(category) && !cc.isEmpty()) {
                path = "/json/stations/bycountrycodeexact/" + URLEncoder.encode(cc, "UTF-8")
                        + "?limit=60&hidebroken=true&order=clickcount&reverse=true";
            } else if ("India".equalsIgnoreCase(category)) {
                path = "/json/stations/bycountrycodeexact/IN?limit=60&hidebroken=true&order=clickcount&reverse=true";
            } else if ("Hindi".equalsIgnoreCase(category) || "News".equalsIgnoreCase(category)
                    || "Jazz".equalsIgnoreCase(category)) {
                path = "/json/stations/bytag/" + URLEncoder.encode(category.toLowerCase(Locale.US), "UTF-8")
                        + "?limit=60&hidebroken=true&order=clickcount&reverse=true";
            } else if ("Lo-Fi".equalsIgnoreCase(category)) {
                path = "/json/stations/bytag/lofi?limit=60&hidebroken=true&order=clickcount&reverse=true";
            } else {
                path = "/json/stations/topclick/60";
            }
        } catch (Throwable t) {
            path = "/json/stations/topclick/60";
        }

        for (String host : API_HOSTS) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(host + path).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", "iPlay-Android/11.6");
                if (conn.getResponseCode() != 200) continue;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                    String ln;
                    while ((ln = br.readLine()) != null) {
                        sb.append(ln);
                        if (sb.length() > 1024 * 1024) break;
                    }
                }

                List<Station> parsed = parseRadioBrowserResponse(sb.toString());
                if (!parsed.isEmpty()) {
                    if (q.isEmpty()) {
                        prefs.edit().putString(KEY_CACHE, toJsonArray(parsed).toString()).apply();
                    }
                    return parsed;
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return q.isEmpty() ? getCachedStations() : new ArrayList<Station>();
    }

    public List<CountryOption> fetchCountries() {
        List<CountryOption> cached = parseCountriesJson(prefs.getString(KEY_COUNTRIES, "[]"));
        for (String host : API_HOSTS) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(host + "/json/countries?order=stationcount&reverse=true")
                        .openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("User-Agent", "iPlay-Android/11.6");
                if (conn.getResponseCode() != 200) continue;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                    String ln;
                    while ((ln = br.readLine()) != null) {
                        sb.append(ln);
                        if (sb.length() > 512 * 1024) break;
                    }
                }
                List<CountryOption> parsed = parseCountriesJson(sb.toString());
                if (!parsed.isEmpty()) {
                    prefs.edit().putString(KEY_COUNTRIES, sb.toString()).apply();
                    return parsed;
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return !cached.isEmpty() ? cached : defaultFallbackCountries();
    }

    private List<CountryOption> parseCountriesJson(String raw) {
        List<CountryOption> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String code = o.optString("iso_3166_1", "").trim().toUpperCase(Locale.US);
                String name = o.optString("name", "").trim();
                int count = o.optInt("stationcount", 0);
                if (code.length() != 2 || name.isEmpty() || count <= 0 || seen.contains(code)) continue;
                seen.add(code);
                CountryOption opt = new CountryOption();
                opt.code = code;
                opt.name = name;
                opt.stationCount = count;
                out.add(opt);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private List<CountryOption> defaultFallbackCountries() {
        String[][] rows = {
                {"US", "United States"}, {"IN", "India"}, {"GB", "United Kingdom"},
                {"DE", "Germany"}, {"FR", "France"}, {"CA", "Canada"},
                {"AU", "Australia"}, {"JP", "Japan"}, {"BR", "Brazil"},
                {"ES", "Spain"}, {"IT", "Italy"}, {"NL", "Netherlands"},
                {"RU", "Russia"}, {"MX", "Mexico"}, {"KR", "South Korea"},
                {"AE", "United Arab Emirates"}, {"SG", "Singapore"}, {"ID", "Indonesia"}
        };
        List<CountryOption> out = new ArrayList<>();
        for (String[] r : rows) {
            CountryOption c = new CountryOption();
            c.code = r[0];
            c.name = r[1];
            c.stationCount = 0;
            out.add(c);
        }
        return out;
    }

    private List<Station> parseRadioBrowserResponse(String rawJson) {
        List<Station> out = new ArrayList<>();
        Set<String> favUrls = new LinkedHashSet<>();
        for (Station f : getFavouriteStations()) favUrls.add(f.streamUrl);
        Set<String> seenUrls = new LinkedHashSet<>();
        try {
            JSONArray arr = new JSONArray(rawJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (o.optInt("lastcheckok", 1) == 0) continue;
                String url = o.optString("url_resolved", "").trim();
                if (url.isEmpty()) url = o.optString("url", "").trim();
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue;
                if (seenUrls.contains(url)) continue;
                String name = o.optString("name", "").trim();
                if (name.isEmpty()) continue;

                Station st = new Station();
                st.id = o.optString("stationuuid", url);
                st.name = name;
                st.streamUrl = url;
                st.country = o.optString("countrycode", o.optString("country", ""));
                st.tags = o.optString("tags", "");
                st.codec = o.optString("codec", "MP3").toUpperCase(Locale.US);
                st.bitrate = o.optInt("bitrate", 0);
                st.faviconUrl = o.optString("favicon", "").trim();
                st.isFavourite = favUrls.contains(url);
                seenUrls.add(url);
                out.add(st);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private List<Station> parseJsonArray(String raw) {
        List<Station> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Station s = new Station();
                s.id = o.optString("id", "");
                s.name = o.optString("name", "");
                s.streamUrl = o.optString("url", "");
                s.country = o.optString("country", "");
                s.tags = o.optString("tags", "");
                s.codec = o.optString("codec", "MP3");
                s.bitrate = o.optInt("bitrate", 0);
                s.faviconUrl = o.optString("favicon", "");
                if (!s.name.isEmpty() && !s.streamUrl.isEmpty()) out.add(s);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static JSONArray toJsonArray(List<Station> list) {
        JSONArray arr = new JSONArray();
        for (Station s : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("name", s.name);
                o.put("url", s.streamUrl);
                o.put("country", s.country);
                o.put("tags", s.tags);
                o.put("codec", s.codec);
                o.put("bitrate", s.bitrate);
                o.put("favicon", s.faviconUrl != null ? s.faviconUrl : "");
                arr.put(o);
            } catch (Throwable ignored) {}
        }
        return arr;
    }
}
