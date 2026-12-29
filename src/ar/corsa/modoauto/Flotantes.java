package ar.corsa.modoauto;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;

/**
 * El tacómetro y la cápsula sobre las otras apps. Tres toques sobre uno proponen cerrarlo; con algo cerrado,
 * tres toques en cualquier lado proponen mostrarlo. Al pasar por el inicio vuelven los dos. Cada app tiene su lugar.
 */
final class Flotantes {
    private static final int TOQUES = 3;
    private static final long PROPUESTA_MS = 6_000;
    private static final long ENTRE_MIRADAS_MS = 500;

    private final Context contexto;
    private final WindowManager ventanas;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Estilo estilo;
    private final Flotante capsula;
    private final Flotante tacometro;
    private final Adelante adelante;
    private final Runnable seguirApp = this::seguirApp;
    private final Runnable retirarPropuesta = this::retirarPropuesta;
    private final Runnable proponerVolver = this::proponerVolver;
    private View propuesta;
    private View vigilante;
    private int toques;
    private long ultimoToque;

    Flotantes(Context contexto) {
        this.contexto = contexto;
        ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
        // Siempre oscuras: se leen igual sobre un mapa claro.
        estilo = new Estilo(contexto, true);
        adelante = new Adelante(contexto);
        capsula = new Flotante(contexto, "capsula", Gravity.TOP | Gravity.CENTER_HORIZONTAL,
                estilo.dp(25), estilo.dp(36), this::armarCapsula, pieza -> proponerCerrar(pieza, "la cápsula"));
        tacometro = new Flotante(contexto, "velocimetro", Gravity.TOP | Gravity.LEFT,
                estilo.dp(796), estilo.dp(68), () -> new Velocimetro(contexto, estilo),
                pieza -> proponerCerrar(pieza, "el tacómetro"));
    }

    private View armarCapsula() {
        Barra barra = new Barra(contexto, estilo, true);
        barra.setPadding(estilo.dp(20), estilo.dp(4), estilo.dp(4), estilo.dp(4));
        barra.setBackground(estilo.tarjeta(estilo.superficie, 24));
        return barra;
    }

    void mostrar() {
        seguirApp(); // Antes de dibujarlas, para que aparezcan ya en su lugar.
        capsula.mostrar();
        tacometro.mostrar();
    }

    /** Se puede pasar de una app a otra sin volver al inicio, y Android no avisa: hay que mirar. */
    private void seguirApp() {
        reloj.removeCallbacks(seguirApp);
        String app = adelante.app();
        capsula.ponerEn(app);
        tacometro.ponerEn(app);
        reloj.postDelayed(seguirApp, ENTRE_MIRADAS_MS);
    }

    void esconder() {
        reloj.removeCallbacks(seguirApp);
        retirarPropuesta();
        dejarDeVigilar();
        capsula.esconder();
        tacometro.esconder();
        capsula.cerrada = false;
        tacometro.cerrada = false;
    }

    private void proponerCerrar(Flotante pieza, String cual) {
        proponer("¿Cerrar " + cual + "?", "Cerrar", () -> {
            pieza.esconder();
            pieza.cerrada = true;
            vigilar();
        });
    }

    private void proponerVolver() {
        // Los toques sobre la pieza que sigue abierta son para esa pieza.
        if (propuesta != null || Flotante.recienTocada()) {
            return;
        }
        String cual = !tacometro.cerrada ? "la cápsula" : !capsula.cerrada ? "el tacómetro" : "los dos";
        proponer("¿Mostrar " + cual + "?", "Mostrar", () -> {
            dejarDeVigilar();
            capsula.cerrada = false;
            tacometro.cerrada = false;
            mostrar();
        });
    }

    private void proponer(String pregunta, String si, Runnable accion) {
        retirarPropuesta();
        LinearLayout caja = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL);
        caja.setBackground(estilo.tarjeta(estilo.superficie, 28));
        caja.setPadding(estilo.dp(28), estilo.dp(16), estilo.dp(16), estilo.dp(16));
        caja.addView(estilo.texto(pregunta, 24, estilo.tinta, Estilo.MEDIA));
        caja.addView(estilo.opcion("No", estilo.superficie, this::retirarPropuesta), estilo.lugarDeOpcion(28));
        caja.addView(estilo.opcion(si, estilo.acento, () -> {
            retirarPropuesta();
            accion.run();
        }), estilo.lugarDeOpcion(12));

        WindowManager.LayoutParams lugar = Flotante.ventana(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lugar.gravity = Gravity.CENTER;
        ventanas.addView(caja, lugar);
        propuesta = caja;
        reloj.postDelayed(retirarPropuesta, PROPUESTA_MS);
    }

    private void retirarPropuesta() {
        reloj.removeCallbacks(retirarPropuesta);
        if (propuesta != null) {
            ventanas.removeView(propuesta);
            propuesta = null;
        }
    }

    /** Un punto invisible que se entera de que hubo un toque afuera; Android no le dice dónde ni en qué. */
    private void vigilar() {
        if (vigilante != null) {
            return;
        }
        WindowManager.LayoutParams lugar = Flotante.ventana(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH);
        lugar.gravity = Gravity.BOTTOM | Gravity.LEFT;
        lugar.width = 1;
        lugar.height = 1;
        toques = 0;
        vigilante = new View(contexto);
        vigilante.setOnTouchListener((vista, toque) -> {
            if (toque.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                contarToque();
            }
            return true;
        });
        ventanas.addView(vigilante, lugar);
    }

    private void contarToque() {
        long ahora = SystemClock.uptimeMillis();
        toques = ahora - ultimoToque > Flotante.ENTRE_TOQUES_MS ? 1 : toques + 1;
        ultimoToque = ahora;
        if (toques == TOQUES) {
            toques = 0;
            // Un instante después, para que la pieza tocada (si fue una) ya se haya enterado.
            reloj.removeCallbacks(proponerVolver);
            reloj.postDelayed(proponerVolver, 100);
        }
    }

    private void dejarDeVigilar() {
        reloj.removeCallbacks(proponerVolver);
        if (vigilante != null) {
            ventanas.removeView(vigilante);
            vigilante = null;
        }
    }
}
