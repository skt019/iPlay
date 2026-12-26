package com.buddyapps.iplay;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persists user-created video playlists in SharedPreferences as JSON.
 */
public class PlaylistStore {
    private static final String PREFS = "atmos_playlists_prefs";
    private static final String KEY_PLAYLISTS = "playlists_json";

    public static final String ID_FAVOURITE = "favorites";
    public static final String ID_MOVIE = "smart_movies";
    public static final String ID_SHORT = "smart_shorts";
    public static final String ID_PRIVATE = "private_vault";

    public static class Playlist {
        public String id;
        public String name;
        public String subtitle;
        public boolean isSmart;
        public long createdAt;
        public final List<String> videoUris = new ArrayList<>();
    }

    private static final Object STORE_LOCK = new Object();
    private final SharedPreferences prefs;

    public PlaylistStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ensureDefaultFavorites();
    }

    private void ensureDefaultFavorites() {
        getAll();
    }

    public List<Playlist> getAll() {
        synchronized (STORE_LOCK) {
            List<Playlist> result = new ArrayList<>();
            String raw = prefs.getString(KEY_PLAYLISTS, "[]");
            boolean hasFav = false;
            boolean needsSave = !prefs.contains(KEY_PLAYLISTS);
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj == null) {
                        needsSave = true;
                        continue;
                    }
                    Playlist p = new Playlist();
                    String id = obj.optString("id", "");
                    if (id.isEmpty()) {
                        id = UUID.randomUUID().toString();
                        needsSave = true;
                    }
                    p.id = id;
                    p.name = obj.optString("name", "Playlist");
                    if (ID_FAVOURITE.equals(p.id)) {
                        hasFav = true;
                        if ("Favorites".equals(p.name)) {
                            p.name = "Favourite";
                            needsSave = true;
                        }
                    }
                    p.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
                    JSONArray uris = obj.optJSONArray("uris");
                    if (uris != null) {
                        for (int j = 0; j < uris.length(); j++) {
                            String u = uris.optString(j, "");
                            if (!u.isEmpty()) p.videoUris.add(u);
                        }
                    }
                    result.add(p);
                }
            } catch (JSONException ignored) {
                needsSave = true;
            }
            if (!hasFav) {
                Playlist fav = new Playlist();
                fav.id = ID_FAVOURITE;
                fav.name = "Favourite";
                fav.createdAt = System.currentTimeMillis();
                result.add(0, fav);
                needsSave = true;
            }
            if (needsSave) {
                saveAllLocked(result);
            }
            return result;
        }
    }

    public void saveAll(List<Playlist> list) {
        synchronized (STORE_LOCK) {
            saveAllLocked(list);
        }
    }

    private void saveAllLocked(List<Playlist> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (Playlist p : list) {
                if (p == null) continue;
                try {
                    JSONObject obj = new JSONObject();
                    obj.put("id", p.id);
                    obj.put("name", p.name);
                    obj.put("createdAt", p.createdAt);
                    JSONArray uris = new JSONArray();
                    for (String u : p.videoUris) {
                        uris.put(u);
                    }
                    obj.put("uris", uris);
                    arr.put(obj);
                } catch (JSONException ignored) {
                }
            }
        }
        prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply();
    }

    public Playlist createPlaylist(String name) {
        synchronized (STORE_LOCK) {
            String clean = name != null ? name.trim() : "";
            if (clean.isEmpty()) clean = "Playlist";
            List<Playlist> list = getAll();
            Playlist p = new Playlist();
            p.id = UUID.randomUUID().toString();
            p.name = clean;
            p.createdAt = System.currentTimeMillis();
            list.add(p);
            saveAllLocked(list);
            return p;
        }
    }

    public void renamePlaylist(String id, String newName) {
        if (id == null || newName == null) return;
        String clean = newName.trim();
        if (clean.isEmpty()) return;
        synchronized (STORE_LOCK) {
            List<Playlist> list = getAll();
            for (Playlist p : list) {
                if (id.equals(p.id)) {
                    if (!clean.equals(p.name)) {
                        p.name = clean;
                        saveAllLocked(list);
                    }
                    break;
                }
            }
        }
    }

    public void deletePlaylist(String id) {
        if (id == null || ID_FAVOURITE.equals(id)) return;
        synchronized (STORE_LOCK) {
            List<Playlist> list = getAll();
            for (int i = 0; i < list.size(); i++) {
                if (id.equals(list.get(i).id)) {
                    list.remove(i);
                    saveAllLocked(list);
                    break;
                }
            }
        }
    }

    public boolean addVideoToPlaylist(String playlistId, String videoUri) {
        if (playlistId == null || videoUri == null || videoUri.isEmpty()) return false;
        synchronized (STORE_LOCK) {
            List<Playlist> list = getAll();
            for (Playlist p : list) {
                if (playlistId.equals(p.id)) {
                    if (!p.videoUris.contains(videoUri)) {
                        p.videoUris.add(videoUri);
                        saveAllLocked(list);
                        return true;
                    }
                    return false;
                }
            }
            if (ID_FAVOURITE.equals(playlistId)) {
                Playlist fav = new Playlist();
                fav.id = ID_FAVOURITE;
                fav.name = "Favourite";
                fav.createdAt = System.currentTimeMillis();
                fav.videoUris.add(videoUri);
                list.add(0, fav);
                saveAllLocked(list);
                return true;
            }
            return false;
        }
    }

    public void removeVideoFromPlaylist(String playlistId, String videoUri) {
        if (playlistId == null || videoUri == null) return;
        synchronized (STORE_LOCK) {
            List<Playlist> list = getAll();
            for (Playlist p : list) {
                if (playlistId.equals(p.id)) {
                    if (p.videoUris.remove(videoUri)) {
                        saveAllLocked(list);
                    }
                    break;
                }
            }
        }
    }

    public void removeUrisFromAllPlaylists(List<String> uris) {
        if (uris == null || uris.isEmpty()) return;
        synchronized (STORE_LOCK) {
            List<Playlist> list = getAll();
            boolean changed = false;
            for (Playlist p : list) {
                if (p.videoUris.removeAll(uris)) {
                    changed = true;
                }
            }
            if (changed) saveAllLocked(list);
        }
    }
}
