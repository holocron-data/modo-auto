package ar.corsa.modoauto;

import android.content.Context;
import android.graphics.Color;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Aviso de sueño durante el viaje: sigue la cabeza y, si cabecea andando, suena y tapa la pantalla hasta un toque. */
final class Sueno {
    /** Más lento que esto se mira para todos lados: estacionando, en un semáforo, maniobrando. */
    private static final int ANDANDO_KMH = 20;

    /** El detector parpadea: recién pasado este tiempo sin cara se avisa que no te ve. */
    private static final long SE_PERDIO_MS = 3_000;

    enum Gesto {
        TE_VE("Te ve"), NO_TE_VE("No te ve"), DORMIDO("Sonando"), APAGADO("Aviso de sueño apagado");

        final String texto;

        Gesto(String texto) {
            this.texto = texto;
        }
    }

    private static Sueno andando;

    private final Context contexto;
    private final WindowManager ventanas;
    private final Cabeceo cabeceo = new Cabeceo();
    private final Alarma alarma;
    private Cabeceo.Estado anterior;
    private LinearLayout cartel;
    private long vista = -SE_PERDIO_MS;

    Sueno(Context contexto) {
        this.contexto = contexto;
        ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
        alarma = new Alarma(contexto, this::sacarCartel);
        andando = this;
    }

    static Gesto gesto(Context contexto) {
        if (!activo(contexto)) {
            return Gesto.APAGADO;
        }
        if (andando == null) {
            return Gesto.NO_TE_VE;
        }
        return andando.alarma.sonando() ? Gesto.DORMIDO
                : SystemClock.elapsedRealtime() - andando.vista < SE_PERDIO_MS ? Gesto.TE_VE : Gesto.NO_TE_VE;
    }

    static boolean activo(Context contexto) {
        return contexto.getSharedPreferences("sueno", Context.MODE_PRIVATE).getBoolean("activo", true);
    }

    static void activar(Context contexto, boolean si) {
        contexto.getSharedPreferences("sueno", Context.MODE_PRIVATE).edit().putBoolean("activo", si).apply();
    }

    void cuadro(Float altura, int velocidad, long ahora) {
        if (altura != null) {
            vista = ahora;
        }
        if (velocidad < ANDANDO_KMH) {
            return;
        }
        Cabeceo.Estado estado = altura == null ? cabeceo.sinCara(ahora) : cabeceo.cara(altura, ahora);
        if (estado != anterior) {
            anterior = estado;
            Log.i("ModoAuto", String.format(Locale.ROOT, "Cabeza: %s, bajó %.0f", estado, cabeceo.caida()));
        }
        if (estado == Cabeceo.Estado.ALARMA) {
            if (cartel == null) {
                Log.i("ModoAuto", "Alerta de sueño a " + velocidad + " km/h");
            }
            alarma.sonar();
            ponerCartel();
        }
    }

    /** Para verlo por cable, sin que suene. */
    static void mostrar() {
        if (andando != null) {
            andando.ponerCartel();
        }
    }

    private void ponerCartel() {
        if (cartel != null) {
            return;
        }
        Estilo estilo = new Estilo(contexto, true);
        cartel = estilo.caja(LinearLayout.VERTICAL, Gravity.CENTER);
        cartel.setBackgroundColor(Color.parseColor("#EBA01010"));
        cartel.addView(estilo.icono(R.drawable.ic_cara_dormida, Color.WHITE),
                new LinearLayout.LayoutParams(estilo.dp(110), estilo.dp(110)));
        centrado(estilo.texto("Alerta de sueño", 34, Color.WHITE, Estilo.MEDIA), estilo.dp(18));
        centrado(estilo.texto("¡Despertate!", 84, Color.WHITE, Estilo.MEDIA), 0);
        centrado(estilo.texto("Tocá la pantalla para apagar la alarma", 26, Color.WHITE, Estilo.MEDIA), estilo.dp(18));
        cartel.setOnClickListener(v -> {
            Log.i("ModoAuto", "Alerta de sueño: tocó la pantalla");
            cabeceo.atender(SystemClock.elapsedRealtime());
            alarma.cortar();
            sacarCartel(); // En la muestra no suena nada, así que la alarma no lo saca.
        });
        WindowManager.LayoutParams lugar = Flotante.ventana(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lugar.width = lugar.height = WindowManager.LayoutParams.MATCH_PARENT;
        ventanas.addView(cartel, lugar);
    }

    private void centrado(TextView texto, int arriba) {
        texto.setGravity(Gravity.CENTER);
        texto.setPadding(0, arriba, 0, 0);
        cartel.addView(texto, new LinearLayout.LayoutParams(-1, -2));
    }

    private void sacarCartel() {
        if (cartel != null) {
            ventanas.removeView(cartel);
            cartel = null;
        }
    }

    void apagar() {
        andando = null;
        alarma.cortar();
    }
}
