package br.com.iptvtv;

import java.io.UnsupportedEncodingException;
import java.net.URL;
import java.net.URLEncoder;

public class UrlUtil {

    public static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { return s; }
    }

    /** Aceita "servidor.com:8080", "http://servidor.com:8080/" etc. e devolve origem+caminho limpos. */
    public static String normalizeBase(String rawUrl) throws Exception {
        String raw = rawUrl.trim();
        if (!raw.matches("(?i)^https?://.*")) raw = "http://" + raw;
        URL u;
        try {
            u = new URL(raw);
        } catch (Exception e) {
            throw new Exception("Endereço inválido.");
        }
        String path = u.getPath();
        path = path.replaceAll("(?i)/(player_api|get|panel_api|xmltv)\\.php.*$", "");
        path = path.replaceAll("(?i)/[^/]+\\.(m3u8?|txt)$", "");
        path = path.replaceAll("/+$", "");
        String authority = u.getAuthority();
        return u.getProtocol() + "://" + authority + path;
    }

    public static boolean looksLikeM3U(String rawUrl) {
        return rawUrl.matches("(?i).*\\.(m3u8?|txt)(\\?.*)?$") || rawUrl.toLowerCase().contains("get.php");
    }
}
