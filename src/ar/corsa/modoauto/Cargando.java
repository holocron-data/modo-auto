package ar.corsa.modoauto;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** El volante girando y una frase que cambia, encima de todo, mientras se pasa al usuario de quien maneja. */
final class Cargando {
    private static final String[] FRASES = {
        "Estamos configurando todo", "Preparando navegación", "Abriendo tus apps", "Ya falta menos"};
    private static final long FRASE_MS = 2_200;
    private static final long FUNDIDO_MS = 250;
    private static final long VUELTA_MS = 2_400;
    /** Si algo sale mal, no tiene que quedar tapando la tablet. */
    private static final long MAXIMO_MS = 14_000;

    private static final Handler HILO = new Handler(Looper.getMainLooper());
    @SuppressLint("StaticFieldLeak") // Se suelta al terminar, a lo sumo en MAXIMO_MS.
    private static View vista;
    private static WindowManager ventanas;
    private static TextView frase;
    private static int cual;

    private Cargando() {
    }

    /** @param desde la primera frase: del otro lado del cambio siguen las que faltan. */
    static void mostrar(Context contexto, int desde) {
        terminar();
        cual = desde;
        poner(contexto);
        if (vista != null) {
            HILO.postDelayed(Cargando::cambiarFrase, FRASE_MS);
            HILO.postDelayed(Cargando::terminar, MAXIMO_MS);
        }
    }

    /**
     * Desde el servicio de Accesibilidad se sigue viendo qué apps hay detrás; de la otra forma, no. Al cambiar de usuario
     * el servicio tarda un poco más en arrancar: ahí se pasa de una a otra.
     */
    static void mudar(AccessibilityService servicio) {
        if (vista != null) {
            ventanas.removeView(vista);
            poner(servicio);
        }
    }

    static void terminar() {
        HILO.removeCallbacksAndMessages(null);
        if (vista != null) {
            ventanas.removeView(vista);
            vista = null;
        }
    }

    private static void poner(Context contexto) {
        boolean servicio = contexto instanceof AccessibilityService;
        vista = null;
        if (!servicio && !Settings.canDrawOverlays(contexto)) {
            return;
        }
        ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
        View nueva = armar(contexto);
        WindowManager.LayoutParams lugar = new WindowManager.LayoutParams(-1, -1,
                servicio ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                        : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.OPAQUE);
        ventanas.addView(nueva, lugar);
        vista = nueva;
    }

    private static View armar(Context contexto) {
        Estilo estilo = new Estilo(contexto, Estilo.esOscuro(contexto));
        LinearLayout todo = estilo.caja(LinearLayout.VERTICAL, Gravity.CENTER);
        todo.setBackgroundColor(estilo.fondo);
        ImageView volante = estilo.icono(R.drawable.ic_volante, estilo.tinta);
        todo.addView(volante, new LinearLayout.LayoutParams(estilo.dp(132), estilo.dp(132)));
        RotateAnimation girar = new RotateAnimation(0, 360,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        girar.setDuration(VUELTA_MS);
        girar.setInterpolator(new LinearInterpolator());
        girar.setRepeatCount(Animation.INFINITE);
        volante.startAnimation(girar);
        frase = estilo.texto(FRASES[cual], 32, estilo.tinta, Estilo.MEDIA);
        frase.setGravity(Gravity.CENTER);
        frase.setPadding(0, estilo.dp(36), 0, 0);
        todo.addView(frase, new LinearLayout.LayoutParams(-1, -2));
        return todo;
    }

    private static void cambiarFrase() {
        cual = cual + 1 < FRASES.length ? cual + 1 : 1; // La primera no vuelve: parecería que empezó de nuevo.
        TextView esta = frase;
        esta.animate().alpha(0).setDuration(FUNDIDO_MS).withEndAction(() -> {
            esta.setText(FRASES[cual]);
            esta.animate().alpha(1).setDuration(FUNDIDO_MS);
        });
        HILO.postDelayed(Cargando::cambiarFrase, FRASE_MS);
    }
}
