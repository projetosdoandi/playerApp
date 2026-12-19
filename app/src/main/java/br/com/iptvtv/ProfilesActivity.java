package br.com.iptvtv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ProfilesActivity extends Activity {

    private ProfileStore store;
    private RecyclerView rv;
    private Adapter adapter;
    private View empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profiles);
        store = new ProfileStore(this);

        rv = findViewById(R.id.rvProfiles);
        empty = findViewById(R.id.empty);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        rv.setAdapter(adapter);

        findViewById(R.id.bAdd).setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        List<Profile> list = store.list();
        adapter.set(list);
        boolean hasAny = !list.isEmpty();
        rv.setVisibility(hasAny ? View.VISIBLE : View.GONE);
        empty.setVisibility(hasAny ? View.GONE : View.VISIBLE);
        if (hasAny) rv.post(() -> rv.getChildAt(0).requestFocus());
        else findViewById(R.id.bAdd).requestFocus();
    }

    private void openProfile(Profile p) {
        AppState.currentProfile = p;
        startActivity(new Intent(this, BrowseActivity.class));
    }

    private void editProfile(Profile p) {
        Intent i = new Intent(this, LoginActivity.class);
        i.putExtra("profile_id", p.id);
        startActivity(i);
    }

    private void askDelete(Profile p) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle("Remover lista")
                .setMessage("Remover \"" + p.name + "\"? Isso não apaga nada no servidor, só o login salvo aqui.")
                .setPositiveButton("Remover", (d, w) -> { store.delete(p.id); reload(); })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void menuFor(Profile p) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog)
                .setTitle(p.name)
                .setItems(new CharSequence[]{"Entrar", "Editar", "Remover"}, (d, which) -> {
                    if (which == 0) openProfile(p);
                    else if (which == 1) editProfile(p);
                    else askDelete(p);
                })
                .show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        private List<Profile> data;
        void set(List<Profile> d) { data = d; notifyDataSetChanged(); }

        class VH extends RecyclerView.ViewHolder {
            TextView name, url;
            VH(View v) { super(v); name = v.findViewById(R.id.name); url = v.findViewById(R.id.url); }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
            return new VH(v);
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            Profile p = data.get(pos);
            h.name.setText(p.name == null || p.name.isEmpty() ? p.rawUrl : p.name);
            h.url.setText(p.rawUrl);
            h.itemView.setOnClickListener(v -> openProfile(p));
            h.itemView.setOnLongClickListener(v -> { menuFor(p); return true; });
        }

        @Override public int getItemCount() { return data == null ? 0 : data.size(); }
    }
}
