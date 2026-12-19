package br.com.iptvtv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Carrega logos/capas em segundo plano, com cache em memória. Sem Glide/Picasso. */
public class ImageLoader {
    private static final ExecutorService EXEC = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, Bitmap> CACHE = new LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) { return size() > 120; }
    };

    public static void load(final ImageView iv, final String url) {
        iv.setImageDrawable(null);
        iv.setTag(url);
        if (url == null || url.isEmpty()) return;
        Bitmap cached;
        synchronized (CACHE) { cached = CACHE.get(url); }
        if (cached != null) { iv.setImageBitmap(cached); return; }
        EXEC.submit(() -> {
            Bitmap bmp = null;
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(6000);
                InputStream is = c.getInputStream();
                bmp = BitmapFactory.decodeStream(is);
                is.close();
            } catch (Exception ignored) {
                // sem imagem: mantém o espaço em branco
            } finally {
                if (c != null) c.disconnect();
            }
            if (bmp != null) { synchronized (CACHE) { CACHE.put(url, bmp); } }
            final Bitmap result = bmp;
            MAIN.post(() -> {
                if (result != null && url.equals(iv.getTag())) iv.setImageBitmap(result);
            });
        });
    }
}
