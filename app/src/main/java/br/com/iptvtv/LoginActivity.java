package br.com.iptvtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import org.json.JSONObject;

public class LoginActivity extends Activity {

    private EditText name, url, user, pass;
    private Button go;
    private TextView err;
    private ProfileStore store;
    private String editingId; // preenchido quando é edição de um perfil existente

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        store = new ProfileStore(this);

        name = findViewById(R.id.name);
        url = findViewById(R.id.url);
        user = findViewById(R.id.user);
        pass = findViewById(R.id.pass);
        go = findViewById(R.id.go);
        err = findViewById(R.id.err);

        editingId = getIntent().getStringExtra("profile_id");
        if (editingId != null) {
            Profile p = store.find(editingId);
            if (p != null) {
                name.setText(p.name);
                url.setText(p.rawUrl);
                user.setText(p.user);
                pass.setText(p.pass);
            }
        }

        go.setOnClickListener(v -> attempt());
        url.requestFocus();
    }

    private void setBusy(boolean busy) {
        go.setEnabled(!busy);
        go.setText(busy ? "Conectando…" : "Salvar e entrar");
        if (busy) { err.setVisibility(View.GONE); }
    }

    private void showError(String msg) {
        err.setText(msg);
        err.setVisibility(View.VISIBLE);
    }

    private void attempt() {
        String rawUrl = url.getText().toString().trim();
        String u = user.getText().toString().trim();
        String p = pass.getText().toString().trim();

        if (rawUrl.isEmpty()) { url.requestFocus(); return; }
        boolean isM3U = UrlUtil.looksLikeM3U(rawUrl) || rawUrl.toLowerCase().contains("username=");
        if (!isM3U && u.isEmpty()) { user.requestFocus(); return; }
        if (!isM3U && p.isEmpty()) { pass.requestFocus(); return; }

        setBusy(true);
        Net.run(() -> doLogin(rawUrl, u, p), (ok, exErr) -> {
            setBusy(false);
            if (exErr != null) {
                showError(friendly(exErr));
                return;
            }
            // salva o perfil
            Profile prof = new Profile();
            prof.id = editingId;
            String nm = name.getText().toString().trim();
            prof.name = nm.isEmpty() ? rawUrl : nm;
            prof.rawUrl = rawUrl;
            prof.user = u;
            prof.pass = p;
            prof = store.save(prof);

            AppState.currentProfile = prof;
            AppState.catalog = ok;
            Intent i = new Intent(this, BrowseActivity.class);
            startActivity(i);
            finish();
        });
    }

    /** Roda em thread de fundo: tenta Xtream, senão tenta M3U. */
    private Models.Catalog doLogin(String rawUrl, String u, String p) throws Exception {
        String base = UrlUtil.normalizeBase(rawUrl);
        boolean looksM3U = UrlUtil.looksLikeM3U(rawUrl);
        Exception xtErr = null;

        if (!u.isEmpty() && !p.isEmpty()) {
            try {
                XtreamClient xc = new XtreamClient(base, u, p);
                xc.loginCheck();
                Models.Catalog cat = xc.loadAll();
                validateNonEmpty(cat);
                return cat;
            } catch (Exception e) {
                xtErr = e;
            }
        }

        if (looksM3U) {
            String m3u = rawUrl;
            if (!m3u.matches("(?i)^https?://.*")) m3u = "http://" + m3u;
            Models.Catalog cat = M3uClient.load(m3u);
            validateNonEmpty(cat);
            return cat;
        }

        if (xtErr != null) throw xtErr;
        throw new Exception("Informe usuário e senha do servidor.");
    }

    private void validateNonEmpty(Models.Catalog c) throws Exception {
        int total = c.live.items.size() + c.movie.items.size() + c.series.items.size();
        if (total == 0) throw new Exception("Login feito, mas a lista veio vazia. Verifique se a assinatura está ativa.");
    }

    private String friendly(Exception e) {
        String m = e.getMessage();
        if (m == null) m = "Erro desconhecido.";
        if (m.toLowerCase().contains("unable to resolve host") || m.toLowerCase().contains("connection refused")
                || m.toLowerCase().contains("no route to host") || m.toLowerCase().contains("network is unreachable")) {
            return "Não foi possível conectar ao servidor.\nConfira a URL e se a TV está com internet.";
        }
        return m;
    }
}
