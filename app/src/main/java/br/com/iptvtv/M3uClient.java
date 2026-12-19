package br.com.iptvtv;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class M3uClient {

    private static final Pattern ATTR_GROUP = Pattern.compile("group-title=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_NAME = Pattern.compile("tvg-name=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern EP_PATTERN = Pattern.compile("^(.*?)[\\s._-]*S(\\d{1,2})\\s?E(\\d{1,3})", Pattern.CASE_INSENSITIVE);
    private static final Pattern FILE_EXT = Pattern.compile("\\.(mp4|mkv|avi|mov)(\\?|$)", Pattern.CASE_INSENSITIVE);

    public static Models.Catalog load(String url) throws Exception {
        String txt = Net.httpGet(url);
        if (!txt.matches("(?is).*#EXTM3U.*") && !txt.matches("(?is).*#EXTINF.*")) {
            throw new Exception("O link não retornou uma lista M3U válida. Confira usuário e senha.");
        }

        List<Models.Item> live = new ArrayList<>();
        List<Models.Item> movie = new ArrayList<>();
        Map<String, Models.Item> seriesMap = new LinkedHashMap<>();

        String[] lines = txt.split("\r?\n");
        String mName = null, mLogo = null, mCat = null;
        int n = 0;

        for (String raw : lines) {
            String l = raw.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("#EXTINF")) {
                mLogo = group1(ATTR_LOGO, l, "");
                mCat = group1(ATTR_GROUP, l, "Sem categoria");
                String tvgName = group1(ATTR_NAME, l, "");
                int quote = l.lastIndexOf('"');
                int comma = l.indexOf(',', Math.max(quote, 0));
                String display = comma >= 0 ? l.substring(comma + 1).trim() : "";
                mName = !display.isEmpty() ? display : (!tvgName.isEmpty() ? tvgName : "Sem nome");
            } else if (!l.startsWith("#") && mName != null) {
                n++;
                String name = mName, logo = mLogo, cat = mCat;
                mName = null; mLogo = null; mCat = null;

                Matcher ep = EP_PATTERN.matcher(name);
                boolean isEp = ep.find();
                boolean isFile = FILE_EXT.matcher(l).find();
                boolean isSeriesPath = l.toLowerCase().contains("/series/");
                boolean isMoviePath = l.toLowerCase().contains("/movie/");
                boolean isLivePath = l.toLowerCase().contains("/live/");

                if (isSeriesPath || (isEp && isFile && !isLivePath)) {
                    String showName = isEp ? nonEmpty(ep.group(1).trim(), name) : name;
                    String key = cat + "|" + showName;
                    Models.Item show = seriesMap.get(key);
                    if (show == null) {
                        show = new Models.Item();
                        show.id = key; show.name = showName; show.logo = logo; show.cat = cat; show.catName = cat;
                        show.type = "series"; show.episodes = new ArrayList<>();
                        seriesMap.put(key, show);
                    }
                    Models.Episode e = new Models.Episode();
                    e.season = isEp ? safeInt(ep.group(2), 1) : 1;
                    e.episode = isEp ? safeInt(ep.group(3), show.episodes.size() + 1) : show.episodes.size() + 1;
                    e.title = name; e.url = l; e.showName = showName;
                    show.episodes.add(e);
                } else if (isMoviePath || isFile) {
                    Models.Item it = new Models.Item();
                    it.id = String.valueOf(n); it.name = name; it.logo = logo; it.cat = cat; it.catName = cat;
                    it.type = "movie"; it.urls.add(l);
                    movie.add(it);
                } else {
                    Models.Item it = new Models.Item();
                    it.id = String.valueOf(n); it.name = name; it.logo = logo; it.cat = cat; it.catName = cat;
                    it.type = "live"; it.urls.add(l);
                    live.add(it);
                }
            }
        }

        Models.Catalog c = new Models.Catalog();
        c.live.items = live; c.live.cats = catsOf(live);
        c.movie.items = movie; c.movie.cats = catsOf(movie);
        c.series.items = new ArrayList<>(seriesMap.values());
        c.series.cats = catsOf(c.series.items);
        return c;
    }

    private static List<Models.Category> catsOf(List<Models.Item> items) {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        List<Models.Category> out = new ArrayList<>();
        for (Models.Item i : items) {
            if (!seen.containsKey(i.cat)) { seen.put(i.cat, true); out.add(new Models.Category(i.cat, i.cat)); }
        }
        return out;
    }

    private static String group1(Pattern p, String s, String def) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : def;
    }

    private static String nonEmpty(String s, String def) { return (s == null || s.isEmpty()) ? def : s; }

    private static int safeInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }
}
