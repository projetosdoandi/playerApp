package br.com.iptvtv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioFormat;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.RenderersFactory;
import androidx.media3.exoplayer.audio.AudioCapabilities;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {

    private ExoPlayer player;
    private PlayerView playerView;
    private TextView osd, ptitle, psub, tm, livetag;
    private View top, ctl;
    private SeekBar seek;
    private Button bPrev, bBack, bPlay, bFwd, bNext, bStereo, bExt, bClose;

    private ProfileStore store;
    private boolean forceStereo;
    private int urlIndex = 0;
    private boolean seekingByUser = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable hideRunnable;
    private Runnable progressRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        if (AppState.queue == null || AppState.queue.isEmpty() || AppState.queueIndex < 0) { finish(); return; }

        store = new ProfileStore(this);
        forceStereo = store.isForceStereo();

        playerView = findViewById(R.id.playerView);
        osd = findViewById(R.id.osd);
        ptitle = findViewById(R.id.ptitle);
        psub = findViewById(R.id.psub);
        top = findViewById(R.id.top);
        ctl = findViewById(R.id.ctl);
        seek = findViewById(R.id.seek);
        tm = findViewById(R.id.tm);
        livetag = findViewById(R.id.livetag);
        bPrev = findViewById(R.id.bPrev);
        bBack = findViewById(R.id.bBack);
        bPlay = findViewById(R.id.bPlay);
        bFwd = findViewById(R.id.bFwd);
        bNext = findViewById(R.id.bNext);
        bStereo = findViewById(R.id.bStereo);
        bExt = findViewById(R.id.bExt);
        bClose = findViewById(R.id.bClose);

        bPrev.setOnClickListener(v -> step(-1));
        bNext.setOnClickListener(v -> step(1));
        bBack.setOnClickListener(v -> seekBy(-10000));
        bFwd.setOnClickListener(v -> seekBy(10000));
        bPlay.setOnClickListener(v -> togglePlay());
        bClose.setOnClickListener(v -> finish());
        bStereo.setOnClickListener(v -> toggleStereo());
        bExt.setOnClickListener(v -> openExternal());

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null && player.getDuration() > 0) {
                    player.seekTo((long) (progress / 1000.0 * player.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { seekingByUser = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) { seekingByUser = false; showControls(); }
        });

        updateStereoLabel();
        buildPlayer();
        playCurrent(0);
        showControls();
    }

    private AppState.QueueEntry current() { return AppState.queue.get(AppState.queueIndex); }

    /**
     * Monta o ExoPlayer. Quando "forçar estéreo" está ativo:
     * 1) Restringe a seleção de faixa de áudio a no máximo 2 canais (ajuda quando o
     *    conteúdo oferece mais de uma faixa de áudio, por exemplo AAC estéreo + AC3 5.1).
     * 2) Tenta também desativar o "passthrough" (bitstream direto para a saída, usado
     *    para 5.1/Dolby) construindo um AudioSink que só declara suporte a PCM estéreo.
     *    É esse passthrough mal interpretado pela TV/box que costuma causar som cortado
     *    ou ausente quando o aparelho não suporta 5.1 de verdade.
     */
    private void buildPlayer() {
        if (player != null) player.release();

        RenderersFactory factory;
        if (forceStereo) {
            final AudioSink forcedStereoSink;
            AudioSink tmp;
            try {
                AudioCapabilities stereoOnly = new AudioCapabilities(new int[]{AudioFormat.ENCODING_PCM_16BIT}, 2);
                tmp = new DefaultAudioSink.Builder(getApplicationContext())
                        .setAudioCapabilities(stereoOnly)
                        .build();
            } catch (Throwable t) {
                tmp = null; // se a API mudou de versão, cai no renderizador padrão abaixo
            }
            forcedStereoSink = tmp;
            if (forcedStereoSink != null) {
                factory = new DefaultRenderersFactory(getApplicationContext()) {
                    // Sem @Override de propósito: se a assinatura não bater com a versão
                    // do Media3 usada, este método simplesmente não é chamado pelo
                    // framework (não quebra a compilação) e o app cai no áudio padrão.
                    protected AudioSink buildAudioSink(Context context, boolean enableFloatOutput,
                                                        boolean enableAudioTrackPlaybackParams, boolean enableOffload) {
                        return forcedStereoSink;
                    }
                };
            } else {
                factory = new DefaultRenderersFactory(getApplicationContext());
            }
        } else {
            factory = new DefaultRenderersFactory(getApplicationContext());
        }

        player = new ExoPlayer.Builder(this, factory).build();
        playerView.setPlayer(player);

        TrackSelectionParameters.Builder paramsBuilder = player.getTrackSelectionParameters().buildUpon();
        if (forceStereo) paramsBuilder.setMaxAudioChannelCount(2);
        player.setTrackSelectionParameters(paramsBuilder.build());

        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    osd.setText("");
                    bPlay.setText(player.isPlaying() ? "Pausar" : "Reproduzir");
                } else if (state == Player.STATE_BUFFERING) {
                    osd.setText("Carregando…");
                } else if (state == Player.STATE_ENDED) {
                    if ("ep".equals(current().kind) && AppState.queueIndex < AppState.queue.size() - 1) step(1);
                }
            }
            @Override public void onIsPlayingChanged(boolean isPlaying) {
                bPlay.setText(isPlaying ? "Pausar" : "Reproduzir");
            }
            @Override public void onPlayerError(PlaybackException error) {
                tryNextUrlOrFail();
            }
        });
    }

    private void rebuildKeepingPosition() {
        long pos = player != null ? player.getCurrentPosition() : 0;
        buildPlayer();
        playCurrent(pos);
    }

    private void toggleStereo() {
        forceStereo = !forceStereo;
        store.setForceStereo(forceStereo);
        updateStereoLabel();
        rebuildKeepingPosition();
        Toast.makeText(this, forceStereo ? "Forçando áudio em estéreo (2.0)." : "Áudio original (pode ser 5.1).", Toast.LENGTH_SHORT).show();
        showControls();
    }

    private void updateStereoLabel() {
        bStereo.setText(forceStereo ? "Áudio: Estéreo 2.0" : "Áudio: Original");
    }

    private void playCurrent(long startPositionMs) {
        AppState.QueueEntry it = current();
        urlIndex = 0;
        boolean live = "live".equals(it.kind);
        ptitle.setText(it.name);
        psub.setText(it.subtitle == null ? "" : it.subtitle);
        livetag.setVisibility(live ? View.VISIBLE : View.GONE);
        int visSeek = live ? View.GONE : View.VISIBLE;
        seek.setVisibility(visSeek);
        bBack.setVisibility(visSeek);
        bFwd.setVisibility(visSeek);
        tm.setVisibility(visSeek);
        seek.setProgress(0);
        bPrev.setEnabled(live || AppState.queueIndex > 0);
        bNext.setEnabled(live || AppState.queueIndex < AppState.queue.size() - 1);
        updateNavLabels();
        startUrl(startPositionMs);
    }

    private void updateNavLabels() {
        AppState.QueueEntry it = current();
        boolean live = "live".equals(it.kind);
        boolean ep = "ep".equals(it.kind);
        bPrev.setText(live ? "Canal anterior" : ep ? "Ep. anterior" : "Anterior");
        bNext.setText(live ? "Próximo canal" : ep ? "Próximo ep." : "Próximo");
    }

    private void startUrl(long startPositionMs) {
        AppState.QueueEntry it = current();
        if (urlIndex >= it.urls.size()) {
            osd.setText("Não foi possível reproduzir.\nTente o botão \"Player externo\".");
            return;
        }
        String url = it.urls.get(urlIndex);
        osd.setText("Carregando…");
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)));
        player.prepare();
        if (startPositionMs > 0) player.seekTo(startPositionMs);
        player.setPlayWhenReady(true);
    }

    private void tryNextUrlOrFail() {
        AppState.QueueEntry it = current();
        urlIndex++;
        if (urlIndex < it.urls.size()) { startUrl(0); return; }
        boolean mkv = it.urls.get(it.urls.size() - 1).toLowerCase().contains(".mkv");
        osd.setText((mkv ? "Formato MKV pode não ser suportado neste aparelho." : "Não foi possível reproduzir.")
                + "\nTente o botão \"Player externo\" (VLC, MX Player…).");
    }

    private void step(int d) {
        AppState.QueueEntry it = current();
        boolean live = "live".equals(it.kind);
        int n = AppState.queueIndex + d;
        int size = AppState.queue.size();
        if (live) n = ((n % size) + size) % size;
        if (n < 0 || n >= size) return;
        AppState.queueIndex = n;
        playCurrent(0);
        showControls();
    }

    private void seekBy(long deltaMs) {
        if (player == null) return;
        long pos = player.getCurrentPosition() + deltaMs;
        long dur = player.getDuration();
        if (pos < 0) pos = 0;
        if (dur > 0 && pos > dur) pos = dur;
        player.seekTo(pos);
        showControls();
    }

    private void togglePlay() {
        if (player == null) return;
        if (player.isPlaying()) player.pause(); else player.play();
        showControls();
    }

    private void openExternal() {
        AppState.QueueEntry it = current();
        if (urlIndex >= it.urls.size()) return;
        String url = it.urls.get(urlIndex);
        try {
            player.pause();
            Intent i = new Intent(Intent.ACTION_VIEW);
            boolean hls = url.toLowerCase().contains(".m3u8");
            i.setDataAndType(Uri.parse(url), hls ? "application/x-mpegURL" : "video/*");
            startActivity(Intent.createChooser(i, "Abrir com"));
        } catch (Exception e) {
            Toast.makeText(this, "Nenhum player externo encontrado. Instale o VLC ou o MX Player.", Toast.LENGTH_LONG).show();
        }
    }

    // ---- controles visíveis / auto-ocultar ----

    private void showControls() {
        top.setVisibility(View.VISIBLE);
        ctl.setVisibility(View.VISIBLE);
        View focused = getCurrentFocus();
        if (focused == null || !isDescendant(ctl, focused)) bPlay.requestFocus();
        if (hideRunnable != null) mainHandler.removeCallbacks(hideRunnable);
        hideRunnable = () -> {
            if (player != null && player.isPlaying()) { top.setVisibility(View.GONE); ctl.setVisibility(View.GONE); }
        };
        mainHandler.postDelayed(hideRunnable, 6000);
        startProgressLoop();
    }

    private boolean controlsVisible() { return ctl.getVisibility() == View.VISIBLE; }

    private boolean isDescendant(View parent, View child) {
        ViewParent p = child.getParent();
        while (p != null) { if (p == parent) return true; p = p.getParent(); }
        return false;
    }

    private void startProgressLoop() {
        if (progressRunnable != null) return;
        progressRunnable = new Runnable() {
            @Override public void run() {
                if (player != null && !seekingByUser) {
                    long pos = player.getCurrentPosition(), dur = player.getDuration();
                    tm.setText(fmt(pos) + " / " + fmt(dur));
                    if (dur > 0) seek.setProgress((int) (pos * 1000 / dur));
                }
                mainHandler.postDelayed(this, 500);
            }
        };
        mainHandler.post(progressRunnable);
    }

    private String fmt(long ms) {
        if (ms < 0) return "0:00";
        long totalSec = ms / 1000;
        long h = totalSec / 3600, m = (totalSec % 3600) / 60, s = totalSec % 60;
        if (h > 0) return h + ":" + String.format("%02d", m) + ":" + String.format("%02d", s);
        return m + ":" + String.format("%02d", s);
    }

    // ---- controle remoto ----

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        AppState.QueueEntry it = current();
        boolean live = "live".equals(it.kind);
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                finish();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (live && !controlsVisible()) { step(1); return true; }
                if (!controlsVisible()) { showControls(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (live && !controlsVisible()) { step(-1); return true; }
                if (!controlsVisible()) { showControls(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (!live && !controlsVisible()) { seekBy(-10000); return true; }
                if (!controlsVisible()) { showControls(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (!live && !controlsVisible()) { seekBy(10000); return true; }
                if (!controlsVisible()) { showControls(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (!controlsVisible()) { togglePlay(); showControls(); return true; }
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                togglePlay(); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_CHANNEL_UP:
                step(1); return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
                step(-1); return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                seekBy(30000); return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                seekBy(-30000); return true;
            default:
                break;
        }
        showControls();
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        if (progressRunnable != null) mainHandler.removeCallbacks(progressRunnable);
        if (hideRunnable != null) mainHandler.removeCallbacks(hideRunnable);
        if (player != null) player.release();
        super.onDestroy();
    }
}
