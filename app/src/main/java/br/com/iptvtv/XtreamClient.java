package br.com.iptvtv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class XtreamClient {
    public final String base, user, pass;

    public XtreamClient(String base, String user, String pass) {
        this.base = base; this.user = user; this.pass = pass;
    }

    private String api(String action) {
        String u = base + "/player_api.php?username=" + UrlUtil.enc(user) + "&password=" + UrlUtil.enc(pass);
        if (action != null) u += "&action=" + action;
        return u;
    }

    private static JSONArray asArray(String body) {
        try {
            Object o = new org.json.JSONTokener(body).nextValue();
            if (o instanceof JSONArray) return (JSONArray) o;
        } catch (Exception ignored) {}
        return new JSONArray();
    }

    /** Confirma usuário/senha. Lança exceção com mensagem amigável se falhar. */
    public JSONObject loginCheck() throws Exception {
        String body = Net.httpGet(api(null));
        JSONObject r;
        try { r = new JSONObject(body); }
        catch (Exception e) { throw new Exception("Resposta inesperada do servidor (não é uma API Xtream)."); }
        JSONObject info = r.optJSONObject("user_info");
        if (info == null || info.optInt("auth", 0) != 1) throw new Exception("Usuário ou senha inválidos.");
        return info;
    }

    public Models.Catalog loadAll() throws Exception {
        Models.Catalog c = new Models.Catalog();

        JSONArray liveCats = asArray(Net.httpGet(api("get_live_categories")));
        JSONArray liveStreams = asArray(Net.httpGet(api("get_live_streams")));
        JSONArray vodCats = asArray(Net.httpGet(api("get_vod_categories")));
        JSONArray vodStreams = asArray(Net.httpGet(api("get_vod_streams")));
        JSONArray serCats = asArray(Net.httpGet(api("get_series_categories")));
        JSONArray serList = asArray(Net.httpGet(api("get_series")));

        fillCats(c.live, liveCats, "category_id", "category_name");
        fillCats(c.movie, vodCats, "category_id", "category_name");
        fillCats(c.series, serCats, "category_id", "category_name");

        String u = UrlUtil.enc(user), p = UrlUtil.enc(pass);

        for (int i = 0; i < liveStreams.length(); i++) {
            JSONObject x = liveStreams.optJSONObject(i); if (x == null) continue;
            Models.Item it = new Models.Item();
            it.id = String.valueOf(x.optLong("stream_id"));
            it.name = orDefault(x.optString("name", null), "Sem nome");
            it.logo = x.optString("stream_icon", null);
            it.cat = String.valueOf(x.opt("category_id"));
            it.type = "live";
            it.urls.add(base + "/live/" + u + "/" + p + "/" + it.id + ".m3u8");
            it.urls.add(base + "/" + u + "/" + p + "/" + it.id + ".m3u8");
            attachCatName(c.live, it);
            c.live.items.add(it);
        }

        for (int i = 0; i < vodStreams.length(); i++) {
            JSONObject x = vodStreams.optJSONObject(i); if (x == null) continue;
            Models.Item it = new Models.Item();
            it.id = String.valueOf(x.optLong("stream_id"));
            it.name = orDefault(x.optString("name", null), "Sem nome");
            it.logo = x.optString("stream_icon", null);
            it.cat = String.valueOf(x.opt("category_id"));
            it.type = "movie";
            String ext = orDefault(x.optString("container_extension", null), "mp4");
            it.urls.add(base + "/movie/" + u + "/" + p + "/" + it.id + "." + ext);
            attachCatName(c.movie, it);
            c.movie.items.add(it);
        }

        for (int i = 0; i < serList.length(); i++) {
            JSONObject x = serList.optJSONObject(i); if (x == null) continue;
            Models.Item it = new Models.Item();
            it.id = String.valueOf(x.optLong("series_id"));
            it.name = orDefault(x.optString("name", null), "Sem nome");
            it.logo = x.optString("cover", null);
            it.cat = String.valueOf(x.opt("category_id"));
            it.type = "series";
            attachCatName(c.series, it);
            c.series.items.add(it);
        }

        return c;
    }

    public List<Models.Episode> loadEpisodes(String seriesId, String showName) throws Exception {
        JSONObject d = new JSONObject(Net.httpGet(api("get_series_info") + "&series_id=" + UrlUtil.enc(seriesId)));
        List<Models.Episode> out = new ArrayList<>();
        JSONObject epObj = d.optJSONObject("episodes");
        String u = UrlUtil.enc(user), p = UrlUtil.enc(pass);
        if (epObj != null) {
            java.util.Iterator<String> keys = epObj.keys();
            while (keys.hasNext()) {
                String seasonKey = keys.next();
                JSONArray eps = epObj.optJSONArray(seasonKey);
                if (eps == null) continue;
                for (int i = 0; i < eps.length(); i++) {
                    JSONObject x = eps.optJSONObject(i); if (x == null) continue;
                    Models.Episode e = new Models.Episode();
                    e.season = parseIntSafe(x.optString("season", seasonKey), parseIntSafe(seasonKey, 1));
                    e.episode = x.optInt("episode_num", i + 1);
                    e.title = orDefault(x.optString("title", null), "Episódio " + e.episode);
                    JSONObject info = x.optJSONObject("info");
                    e.durationText = info != null ? info.optString("duration", null) : null;
                    String ext = orDefault(x.optString("container_extension", null), "mp4");
                    e.url = base + "/series/" + u + "/" + p + "/" + x.optString("id") + "." + ext;
                    e.showName = showName;
                    out.add(e);
                }
            }
        }
        java.util.Collections.sort(out, (a, b) -> a.season != b.season ? a.season - b.season : a.episode - b.episode);
        return out;
    }

    private static int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static String orDefault(String v, String def) {
        return (v == null || v.isEmpty()) ? def : v;
    }

    private static void fillCats(Models.Library lib, JSONArray arr, String idKey, String nameKey) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i); if (o == null) continue;
            lib.cats.add(new Models.Category(String.valueOf(o.opt(idKey)), o.optString(nameKey, "")));
        }
    }

    private static void attachCatName(Models.Library lib, Models.Item it) {
        for (Models.Category c : lib.cats) {
            if (c.id.equals(it.cat)) { it.catName = c.name; return; }
        }
        it.catName = "Sem categoria";
        it.cat = "0";
    }
}
