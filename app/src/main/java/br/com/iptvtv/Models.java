package br.com.iptvtv;

import java.util.ArrayList;
import java.util.List;

public class Models {

    public static class Category {
        public String id, name;
        public Category(String id, String name) { this.id = id; this.name = name; }
    }

    /** Canal, filme ou série (sem episódios carregados ainda). */
    public static class Item {
        public String id, name, logo, cat, catName, type; // type: live | movie | series
        public List<String> urls = new ArrayList<>(); // URLs candidatas (fallback em caso de falha)
        public List<Episode> episodes; // preenchido sob demanda para séries
    }

    public static class Episode {
        public int season, episode;
        public String title, url, showName, durationText;
    }

    public static class Library {
        public List<Category> cats = new ArrayList<>();
        public List<Item> items = new ArrayList<>();
    }

    public static class Catalog {
        public Library live = new Library();
        public Library movie = new Library();
        public Library series = new Library();
    }
}
