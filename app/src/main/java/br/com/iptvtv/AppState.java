package br.com.iptvtv;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado em memória, válido enquanto o app está aberto. Evita precisar
 * serializar listas grandes (catálogo inteiro) entre telas via Intent.
 */
public class AppState {
    public static Profile currentProfile;
    public static Models.Catalog catalog;

    /** Um item pronto para tocar (canal, filme ou episódio), com URLs de fallback. */
    public static class QueueEntry {
        public String name, subtitle;
        public List<String> urls = new ArrayList<>();
        public String kind; // "live" | "movie" | "ep"
        public int season, episode;
        public String showName;
    }

    public static List<QueueEntry> queue = new ArrayList<>();
    public static int queueIndex = -1;
}
