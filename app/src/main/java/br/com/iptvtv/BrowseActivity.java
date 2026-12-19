package br.com.iptvtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class BrowseActivity extends Activity {

    private String type = "live"; // live | movie | series
    private String catSel = "all";
    private String query = "";

    private List<Models.Item> view = new ArrayList<>(); // itens após filtro
    private Models.Item openSeries; // série aberta (mostrando episódios)
    private List<Models.Episode> openEpisodes = new ArrayList<>();
    private int openSeason = -1;

    private RecyclerView rvCats, rvItems;
    private CatAdapter catAdapter;
    private ItemAdapter itemAdapter;
    private TextView uinfo, empty, seriesTitle;
    private View seriesHead;
    private Spinner seasonSpinner;
    private EditText q;
    private Button tabLive, tabMovie, tabSeries;
    private final Handler searchHandler = new Handler();
    private Runnable searchRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_browse);

        if (AppState.currentProfile == null) { finish(); return; }

        uinfo = findViewById(R.id.uinfo);
        empty = findViewById(R.id.empty);
        seriesHead = findViewById(R.id.seriesHead);
        seriesTitle = findViewById(R.id.seriesTitle);
        seasonSpinner = findViewById(R.id.seasonSpinner);
        q = findViewById(R.id.q);
        tabLive = findViewById(R.id.tabLive);
        tabMovie = findViewById(R.id.tabMovie);
        tabSeries = findViewById(R.id.tabSeries);

        rvCats = findViewById(R.id.rvCats);
        rvCats.setLayoutManager(new LinearLayoutManager(this));
        catAdapter = new CatAdapter();
        rvCats.setAdapter(catAdapter);

        rvItems = findViewById(R.id.rvItems);
        rvItems.setLayoutManager(new LinearLayoutManager(this));
        itemAdapter = new ItemAdapter();
        rvItems.setAdapter(itemAdapter);

        uinfo.setText(AppState.currentProfile.name);

        tabLive.setOnClickListener(v -> setType("live"));
        tabMovie.setOnClickListener(v -> setType("movie"));
        tabSeries.setOnClickListener(v -> setType("series"));
        findViewById(R.id.bSwitch).setOnClickListener(v -> {
            startActivity(new Intent(this, ProfilesActivity.class));
            finish();
        });
        findViewById(R.id.bBack).setOnClickListener(v -> closeSeries());

        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (searchRunnable != null) searchHandler.removeCallbacks(searchRunnable);
                searchRunnable = () -> { query = s.toString().trim().toLowerCase(); applyFilter(); };
                searchHandler.postDelayed(searchRunnable, 250);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        if (AppState.catalog != null) {
            onCatalogReady();
        } else {
            empty.setVisibility(View.VISIBLE);
            empty.setText("Carregando lista…");
            loadCatalog();
        }
    }

    private void loadCatalog() {
        Profile p = AppState.currentProfile;
        Net.run(() -> {
            String base = UrlUtil.normalizeBase(p.rawUrl);
            boolean m3u = UrlUtil.looksLikeM3U(p.rawUrl);
            if (!m3u && p.user != null && !p.user.isEmpty()) {
                XtreamClient xc = new XtreamClient(base, p.user, p.pass);
                xc.loginCheck();
                return xc.loadAll();
            }
            String link = p.rawUrl.matches("(?i)^https?://.*") ? p.rawUrl : "http://" + p.rawUrl;
            return M3uClient.load(link);
        }, (cat, err) -> {
            if (err != null) {
                empty.setText(friendly(err));
                Toast.makeText(this, "Falha ao carregar a lista.", Toast.LENGTH_LONG).show();
                return;
            }
            AppState.catalog = cat;
            onCatalogReady();
        });
    }

    private String friendly(Exception e) {
        String m = e.getMessage();
        if (m == null) return "Não foi possível carregar a lista.";
        return m;
    }

    private void onCatalogReady() {
        Models.Catalog c = AppState.catalog;
        int tot = c.live.items.size() + c.movie.items.size() + c.series.items.size();
        if (tot == 0) {
            empty.setVisibility(View.VISIBLE);
            empty.setText("A lista veio vazia.");
            return;
        }
        String first = !c.live.items.isEmpty() ? "live" : !c.movie.items.isEmpty() ? "movie" : "series";
        setType(first);
    }

    private Models.Library libOf(String t) {
        Models.Catalog c = AppState.catalog;
        if (c == null) return new Models.Library();
        if (t.equals("live")) return c.live;
        if (t.equals("movie")) return c.movie;
        return c.series;
    }

    private void setType(String t) {
        type = t; catSel = "all"; query = ""; q.setText("");
        openSeries = null; seriesHead.setVisibility(View.GONE);
        tabLive.setBackgroundResource(t.equals("live") ? R.drawable.bg_button_main : R.drawable.bg_button);
        tabMovie.setBackgroundResource(t.equals("movie") ? R.drawable.bg_button_main : R.drawable.bg_button);
        tabSeries.setBackgroundResource(t.equals("series") ? R.drawable.bg_button_main : R.drawable.bg_button);
        tabLive.setTextColor(getResources().getColor(t.equals("live") ? R.color.black : R.color.text));
        tabMovie.setTextColor(getResources().getColor(t.equals("movie") ? R.color.black : R.color.text));
        tabSeries.setTextColor(getResources().getColor(t.equals("series") ? R.color.black : R.color.text));

        Models.Library lib = libOf(t);
        List<Models.Category> cats = new ArrayList<>();
        Models.Category all = new Models.Category("all", "Todas");
        cats.add(all);
        cats.addAll(lib.cats);
        catAdapter.set(cats, lib.items);
        applyFilter();
    }

    private void applyFilter() {
        openSeries = null; seriesHead.setVisibility(View.GONE);
        Models.Library lib = libOf(type);
        view = new ArrayList<>();
        for (Models.Item it : lib.items) {
            boolean inCat = catSel.equals("all") || catSel.equals(it.cat);
            boolean inQ = query.isEmpty() || it.name.toLowerCase().contains(query);
            if (inCat && inQ) view.add(it);
        }
        empty.setVisibility(view.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText("Nenhum item encontrado.");
        itemAdapter.setItems(view, type);
    }

    private void openSeries(Models.Item series) {
        openSeries = series;
        seriesHead.setVisibility(View.VISIBLE);
        seriesTitle.setText(series.name);
        empty.setVisibility(View.VISIBLE);
        empty.setText("Carregando episódios…");
        itemAdapter.setEpisodes(new ArrayList<>());

        if (series.episodes != null) { onEpisodesReady(series); return; }

        Profile p = AppState.currentProfile;
        boolean m3u = UrlUtil.looksLikeM3U(p.rawUrl) && (p.user == null || p.user.isEmpty());
        if (m3u) { onEpisodesReady(series); return; } // M3U já carrega os episódios de uma vez

        Net.run(() -> {
            String base = UrlUtil.normalizeBase(p.rawUrl);
            XtreamClient xc = new XtreamClient(base, p.user, p.pass);
            return xc.loadEpisodes(series.id, series.name);
        }, (eps, err) -> {
            if (err != null) { empty.setText(friendly(err)); return; }
            series.episodes = eps;
            onEpisodesReady(series);
        });
    }

    private void onEpisodesReady(Models.Item series) {
        openEpisodes = series.episodes != null ? series.episodes : new ArrayList<>();
        if (openEpisodes.isEmpty()) { empty.setVisibility(View.VISIBLE); empty.setText("Esta série não tem episódios disponíveis."); return; }
        List<Integer> seasons = new ArrayList<>();
        for (Models.Episode e : openEpisodes) if (!seasons.contains(e.season)) seasons.add(e.season);
        java.util.Collections.sort(seasons);
        ArrayAdapter<String> sa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item);
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        for (int s : seasons) sa.add("Temporada " + s);
        seasonSpinner.setAdapter(sa);
        openSeason = seasons.get(0);
        seasonSpinner.setSelection(0);
        seasonSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                openSeason = seasons.get(pos);
                renderEpisodes();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        renderEpisodes();
    }

    private void renderEpisodes() {
        List<Models.Episode> filtered = new ArrayList<>();
        for (Models.Episode e : openEpisodes) if (e.season == openSeason) filtered.add(e);
        empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        itemAdapter.setEpisodes(filtered);
    }

    private void closeSeries() {
        openSeries = null;
        seriesHead.setVisibility(View.GONE);
        applyFilter();
    }

    @Override
    public void onBackPressed() {
        if (openSeries != null) { closeSeries(); return; }
        super.onBackPressed();
    }

    // ---- início da reprodução ----

    private void playItem(Models.Item it) {
        List<AppState.QueueEntry> queue = new ArrayList<>();
        int startIdx = 0;
        for (int i = 0; i < view.size(); i++) {
            Models.Item x = view.get(i);
            AppState.QueueEntry qe = new AppState.QueueEntry();
            qe.name = x.name; qe.subtitle = x.catName; qe.urls = x.urls; qe.kind = type;
            queue.add(qe);
            if (x == it) startIdx = i;
        }
        AppState.queue = queue;
        AppState.queueIndex = startIdx;
        startActivity(new Intent(this, PlayerActivity.class));
    }

    private void playEpisode(Models.Episode ep) {
        List<AppState.QueueEntry> queue = new ArrayList<>();
        int startIdx = 0;
        for (int i = 0; i < openEpisodes.size(); i++) {
            Models.Episode x = openEpisodes.get(i);
            if (x.season != openSeason) continue; // só a temporada aberta entra na fila de "próximo"
        }
        // fila = episódios da temporada atual, em ordem
        List<Models.Episode> seasonEps = new ArrayList<>();
        for (Models.Episode x : openEpisodes) if (x.season == openSeason) seasonEps.add(x);
        for (int i = 0; i < seasonEps.size(); i++) {
            Models.Episode x = seasonEps.get(i);
            AppState.QueueEntry qe = new AppState.QueueEntry();
            qe.name = x.episode + ". " + x.title;
            qe.subtitle = x.showName + " · Temporada " + x.season + ", episódio " + x.episode;
            qe.urls.add(x.url);
            qe.kind = "ep"; qe.season = x.season; qe.episode = x.episode; qe.showName = x.showName;
            queue.add(qe);
            if (x == ep) startIdx = i;
        }
        AppState.queue = queue;
        AppState.queueIndex = startIdx;
        startActivity(new Intent(this, PlayerActivity.class));
    }

    // ---- adapters ----

    private class CatAdapter extends RecyclerView.Adapter<CatAdapter.VH> {
        private List<Models.Category> cats = new ArrayList<>();
        private java.util.Map<String, Integer> counts = new java.util.HashMap<>();

        void set(List<Models.Category> c, List<Models.Item> items) {
            cats = c;
            counts.clear();
            counts.put("all", items.size());
            for (Models.Item it : items) counts.put(it.cat, (counts.getOrDefault(it.cat, 0)) + 1);
            notifyDataSetChanged();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView name, count;
            VH(View v) { super(v); name = v.findViewById(R.id.catName); count = v.findViewById(R.id.catCount); }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            Models.Category c = cats.get(pos);
            Integer n = counts.get(c.id);
            if (n == null || n == 0) { h.itemView.setVisibility(View.GONE); h.itemView.getLayoutParams().height = 0; return; }
            h.itemView.setVisibility(View.VISIBLE); h.itemView.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
            h.name.setText(c.name);
            h.count.setText(String.valueOf(n));
            h.itemView.setSelected(c.id.equals(catSel));
            h.itemView.setOnClickListener(v -> { catSel = c.id; notifyDataSetChanged(); applyFilter(); });
        }

        @Override public int getItemCount() { return cats.size(); }
    }

    private class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.VH> {
        private List<Models.Item> items = new ArrayList<>();
        private List<Models.Episode> episodes = null;
        private String kind = "live";

        void setItems(List<Models.Item> d, String k) { items = d; episodes = null; kind = k; notifyDataSetChanged(); }
        void setEpisodes(List<Models.Episode> d) { episodes = d; notifyDataSetChanged(); }

        class VH extends RecyclerView.ViewHolder {
            ImageView logo; TextView title, subtitle;
            VH(View v) { super(v); logo = v.findViewById(R.id.logo); title = v.findViewById(R.id.title); subtitle = v.findViewById(R.id.subtitle); }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_content, parent, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            if (episodes != null) {
                Models.Episode e = episodes.get(pos);
                h.title.setText(e.episode + ". " + e.title);
                h.subtitle.setText(e.durationText != null ? "Duração " + e.durationText : "Temporada " + e.season);
                ImageLoader.load(h.logo, null);
                h.itemView.setOnClickListener(v -> playEpisode(e));
                return;
            }
            Models.Item it = items.get(pos);
            h.title.setText(it.name);
            h.subtitle.setText(it.catName);
            ImageLoader.load(h.logo, it.logo);
            h.itemView.setOnClickListener(v -> {
                if ("series".equals(it.type)) openSeries(it); else playItem(it);
            });
        }

        @Override public int getItemCount() { return episodes != null ? episodes.size() : items.size(); }
    }
}
