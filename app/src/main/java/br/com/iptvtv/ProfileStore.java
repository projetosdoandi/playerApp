package br.com.iptvtv;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Guarda os perfis (listas salvas) e a preferência global de forçar áudio estéreo. */
public class ProfileStore {
    private static final String PREFS = "iptv_profiles";
    private static final String KEY_LIST = "list";
    private static final String KEY_FORCE_STEREO = "force_stereo";

    private final SharedPreferences sp;

    public ProfileStore(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Profile> list() {
        List<Profile> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString(KEY_LIST, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Profile p = new Profile();
                p.id = o.optString("id");
                p.name = o.optString("name");
                p.rawUrl = o.optString("rawUrl");
                p.user = o.optString("user");
                p.pass = o.optString("pass");
                out.add(p);
            }
        } catch (JSONException ignored) {
            // lista vazia/corrompida: segue com lista em branco
        }
        return out;
    }

    public Profile find(String id) {
        if (id == null) return null;
        for (Profile p : list()) if (id.equals(p.id)) return p;
        return null;
    }

    /** Cria (id vazio) ou atualiza (id existente) um perfil. Retorna o perfil salvo (com id preenchido). */
    public Profile save(Profile p) {
        List<Profile> all = list();
        if (p.id == null || p.id.isEmpty()) p.id = UUID.randomUUID().toString();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(p.id)) { all.set(i, p); replaced = true; break; }
        }
        if (!replaced) all.add(p);
        persist(all);
        return p;
    }

    public void delete(String id) {
        List<Profile> all = list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) { all.remove(i); break; }
        }
        persist(all);
    }

    private void persist(List<Profile> all) {
        JSONArray arr = new JSONArray();
        for (Profile p : all) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("rawUrl", p.rawUrl);
                o.put("user", p.user);
                o.put("pass", p.pass);
            } catch (JSONException ignored) {}
            arr.put(o);
        }
        sp.edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public boolean isForceStereo() { return sp.getBoolean(KEY_FORCE_STEREO, false); }
    public void setForceStereo(boolean v) { sp.edit().putBoolean(KEY_FORCE_STEREO, v).apply(); }
}
