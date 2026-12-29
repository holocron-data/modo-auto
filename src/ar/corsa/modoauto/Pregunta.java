package ar.corsa.modoauto;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «¿Estás estacionando?», encima de lo que haya, también con la tablet bloqueada. «Sí» manda el lugar, cierra todo
 * y bloquea. «No» cierra todo y bloquea solo si venía del botón de bloquear o de «Terminar viaje».
 */
public class Pregunta extends Activity {
    private static final String GUARDAR_YA = "guardar";
    private static final String POR_BLOQUEO = "bloqueo";
    private static final String AL_TERMINAR = "terminar";
    private static final long ESPERA_MS = 30_000;
    private static final long RESPUESTA_MS = 4_000;

    /** La que está a la vista, o null. */
    static Pregunta abierta;

    /** La abrió el botón de bloquear: espera la respuesta todo lo que haga falta. */
    boolean porBloqueo;

    /** Con cualquiera de las dos respuestas se termina el viaje. */
    private boolean cierra;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private Estilo estilo;
    private LinearLayout caja;
    private FrameLayout marco;

    static void abrir(Context contexto, boolean guardarYa) {
        // En una ventana, como las apps: si no, queda atrás. Waze, con una ruta, se ve también con la tablet bloqueada.
        contexto.startActivity(pedido(contexto).putExtra(GUARDAR_YA, guardarYa), Costado.alLado(contexto));
    }

    static void abrirPorBloqueo(Context contexto) {
        contexto.startActivity(pedido(contexto).putExtra(POR_BLOQUEO, true), Costado.alLado(contexto));
    }

    static void abrirAlTerminar(Context contexto) {
        contexto.startActivity(pedido(contexto).putExtra(AL_TERMINAR, true), Costado.alLado(contexto));
    }

    static boolean bloqueada(Context contexto) {
        return ((KeyguardManager) contexto.getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked();
    }

    private static Intent pedido(Context contexto) {
        return new Intent(contexto, Pregunta.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    @Override
    @SuppressWarnings("deprecation") // Las banderas de ventana cubren desde Android 7.
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        abierta = this;
        porBloqueo = getIntent().getBooleanExtra(POR_BLOQUEO, false);
        cierra = porBloqueo || getIntent().getBooleanExtra(AL_TERMINAR, false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        estilo = new Estilo(this, true);
        caja = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL);
        caja.setBackground(estilo.tarjeta(estilo.superficie, 28));
        caja.setPadding(estilo.dp(32), estilo.dp(20), estilo.dp(20), estilo.dp(20));
        // La ventana ocupa todo su lugar y la caja va en el medio: si se ajusta a la caja, Samsung a veces la muestra cortada.
        marco = new FrameLayout(this);
        marco.addView(caja, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(marco);
        getWindow().setLayout(-1, -1);
        if (getIntent().getBooleanExtra(GUARDAR_YA, false)) {
            guardar();
            return;
        }
        caja.addView(estilo.texto("¿Estás estacionando?", 28, estilo.tinta, Estilo.MEDIA));
        caja.addView(estilo.opcion("No", estilo.superficie, cierra ? this::cerrarTodo : this::finish), estilo.lugarDeOpcion(32));
        caja.addView(estilo.opcion("Sí", estilo.acento, this::guardar), estilo.lugarDeOpcion(12));
        if (!porBloqueo) {
            marco.setOnClickListener(v -> finish()); // La abrieron sin querer: tocando afuera, el viaje sigue.
            caja.setClickable(true);
            reloj.postDelayed(this::finish, ESPERA_MS);
        }
    }

    private void cerrarTodo() {
        Vigia.cerrarTodo();
        finish();
    }

    private void guardar() {
        marco.setClickable(false);
        reloj.removeCallbacksAndMessages(null);
        caja.removeAllViews();
        Vigia.yaEstaciono();
        TextView respuesta = estilo.texto(Estacionado.guardar(this), 24, estilo.tinta, Estilo.MEDIA);
        respuesta.setPadding(0, estilo.dp(12), estilo.dp(12), estilo.dp(12));
        caja.addView(respuesta);
        // Sin GPS no se guardó nada: queda abierta para volver a probar.
        boolean guardado = Datos.UNICO.ultima != null;
        reloj.postDelayed(guardado || cierra ? this::cerrarTodo : this::finish, RESPUESTA_MS);
    }

    @Override
    protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        if (abierta == this) {
            abierta = null;
        }
        super.onDestroy();
    }
}
