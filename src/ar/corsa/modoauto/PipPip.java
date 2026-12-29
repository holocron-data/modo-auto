package ar.corsa.modoauto;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/** Dos pitidos suaves, por el mismo canal que la música: suben y bajan con ella. */
final class PipPip {
    private static final int MUESTRAS = 44_100;
    /** El parlante Bluetooth se duerme sin música y se come el principio: primero va un silencio. */
    private static final double SILENCIO_S = 0.6;
    private static final double PIP_S = 0.13;
    private static final double PAUSA_S = 0.11;
    private static final double COLA_S = 0.3;
    /** Sube y baja de a poco, para que no haga «clac». */
    private static final double BORDE_S = 0.012;
    private static final double TONO_HZ = 1_050;
    private static final double VOLUMEN = 0.95;

    private PipPip() {
    }

    static void sonar() {
        short[] onda = onda();
        AudioTrack pista = new AudioTrack(
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                new AudioFormat.Builder()
                        .setSampleRate(MUESTRAS)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                onda.length * 2, AudioTrack.MODE_STATIC, 0);
        pista.write(onda, 0, onda.length);
        pista.play();
        new Handler(Looper.getMainLooper()).postDelayed(pista::release, onda.length * 1_000L / MUESTRAS + 500);
    }

    private static short[] onda() {
        double dura = SILENCIO_S + 2 * PIP_S + PAUSA_S + COLA_S;
        short[] onda = new short[(int) (dura * MUESTRAS)];
        for (double empieza : new double[] {SILENCIO_S, SILENCIO_S + PIP_S + PAUSA_S}) {
            int desde = (int) (empieza * MUESTRAS);
            int largo = (int) (PIP_S * MUESTRAS);
            for (int i = 0; i < largo; i++) {
                double t = (double) i / MUESTRAS;
                double borde = Math.min(1, Math.min(t, PIP_S - t) / BORDE_S);
                onda[desde + i] = (short) (Short.MAX_VALUE * VOLUMEN * borde * Math.sin(2 * Math.PI * TONO_HZ * t));
            }
        }
        return onda;
    }
}
