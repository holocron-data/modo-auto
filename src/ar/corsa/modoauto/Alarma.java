package ar.corsa.modoauto;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;

/** Suena fuerte por el canal de alarma, encima de la música, y al terminar deja el volumen como estaba. */
final class Alarma {
    /** Aunque levante la cabeza enseguida, tiene que alcanzar para despertarlo. */
    private static final long MINIMO_MS = 3_000;

    private final AudioManager audio;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable cortar = this::cortar;
    private final Runnable alCortar;
    private ToneGenerator tono;
    private int volumenAnterior;

    Alarma(Context contexto, Runnable alCortar) {
        this.alCortar = alCortar;
        audio = (AudioManager) contexto.getSystemService(Context.AUDIO_SERVICE);
    }

    /** Se llama mientras dure el peligro: cada llamada estira el sonido. */
    void sonar() {
        reloj.removeCallbacks(cortar);
        reloj.postDelayed(cortar, MINIMO_MS);
        if (tono != null) {
            return;
        }
        volumenAnterior = audio.getStreamVolume(AudioManager.STREAM_ALARM);
        audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        tono = new ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME);
        tono.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK);
    }

    boolean sonando() {
        return tono != null;
    }

    void cortar() {
        reloj.removeCallbacks(cortar);
        if (tono == null) {
            return;
        }
        tono.release();
        tono = null;
        audio.setStreamVolume(AudioManager.STREAM_ALARM, volumenAnterior, 0);
        alCortar.run();
    }
}
