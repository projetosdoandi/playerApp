package br.com.iptvtv;

import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Chamadas de rede fora da tela principal, SEMPRE com tempo limite.
 * É isso que evita a tela "Carregando..." travada para sempre: no app antigo
 * (WebView) a requisição podia ficar esperando resposta sem fim; aqui, com
 * 15 segundos, ela falha e mostra uma mensagem.
 */
public class Net {
    private static final int TIMEOUT_MS = 15000;
    private static final ExecutorService EXEC = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onResult(T result, Exception error);
    }

    /** Executa `work` em uma thread separada e entrega o resultado na thread principal. */
    public static <T> void run(Callable<T> work, Callback<T> cb) {
        EXEC.submit(() -> {
            try {
                T r = work.call();
                MAIN.post(() -> cb.onResult(r, null));
            } catch (Exception e) {
                MAIN.post(() -> cb.onResult(null, e));
            }
        });
    }

    /** GET simples com timeout de conexão e leitura. Lança exceção com mensagem amigável em português. */
    public static String httpGet(String urlStr) throws IOException {
        HttpURLConnection c = null;
        try {
            URL url = new URL(urlStr);
            c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (IPTVPlayer Android)");
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? c.getInputStream() : c.getErrorStream();
            if (is == null) throw new IOException("O servidor não respondeu (HTTP " + code + ").");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            is.close();
            String body = bos.toString(StandardCharsets.UTF_8.name());
            if (code < 200 || code >= 400) throw new IOException("O servidor respondeu com erro " + code + ".");
            return body;
        } catch (MalformedURLException e) {
            throw new IOException("Endereço inválido.");
        } catch (SocketTimeoutException e) {
            throw new IOException("O servidor demorou demais para responder. Confira a URL e a internet da TV.");
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
