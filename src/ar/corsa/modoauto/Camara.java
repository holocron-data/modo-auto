package ar.corsa.modoauto;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Prueba del aviso de sueño: muestra lo que ve la cámara, sigue la cabeza y hace sonar la alarma si cabecea.
 * No guarda ni manda nada. Solo se abre por cable (ver README).
 */
public class Camara extends Activity implements TextureView.SurfaceTextureListener {
    /** En el orden de {@link Cabeceo.Estado}. */
    private static final String[] TEXTOS = {
        "Mirá al frente: aprendo tu posición", "No veo tu cara", "Despierto", "Cabeza abajo", "Alarma"};

    private final Handler hilo = new Handler(Looper.getMainLooper());
    static boolean abierta;

    private TextureView vista;
    private TextView datos;
    private Estilo estilo;
    private Ojo ojo;
    private final Cabeceo cabeceo = new Cabeceo();
    private Alarma alarma;
    private double maxima;
    private long desdeMaxima;
    private long dibujado;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        estilo = new Estilo(this, true);
        alarma = new Alarma(this, () -> { });
        vista = new TextureView(this);
        datos = estilo.texto("Abriendo la cámara…", 22, estilo.tinta, Estilo.MEDIA);
        datos.setBackground(estilo.tarjeta(estilo.superficie, 20));
        datos.setPadding(estilo.dp(18), estilo.dp(10), estilo.dp(18), estilo.dp(10));
        FrameLayout marco = new FrameLayout(this);
        marco.setBackgroundColor(estilo.fondo);
        // La tablet va horizontal y la cámara saca en 4:3.
        int alto = getResources().getDisplayMetrics().heightPixels;
        marco.addView(vista, new FrameLayout.LayoutParams(alto * 4 / 3, alto, Gravity.CENTER));
        marco.addView(datos, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        marco.setOnClickListener(v -> {
            alarma.cortar();
            cabeceo.atender(SystemClock.elapsedRealtime());
        });
        setContentView(marco);
        if (Ojo.conPermiso(this)) {
            vista.setSurfaceTextureListener(this);
        } else {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int pedido, String[] permisos, int[] respuestas) {
        if (respuestas.length > 0 && respuestas[0] == PackageManager.PERMISSION_GRANTED) {
            recreate();
        } else {
            finish();
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture textura, int ancho, int alto) {
        girar(ancho, alto);
        textura.setDefaultBufferSize(Ojo.ANCHO, Ojo.ALTO);
        ojo = new Ojo(this, new Ojo.Oyente() {
            @Override
            public void cuadro(Float altura) {
                seguir(altura);
            }

            @Override
            public void fallo(String que) {
                datos.setText("Falló la cámara: " + que);
            }
        });
        ojo.abrir(new Surface(textura));
    }

    /** La imagen llega acomodada para la tablet vertical. */
    @SuppressWarnings("deprecation") // getDefaultDisplay: el reemplazo pide Android 11.
    private void girar(int ancho, int alto) {
        int giro = getWindowManager().getDefaultDisplay().getRotation();
        if (giro != Surface.ROTATION_90 && giro != Surface.ROTATION_270) {
            return;
        }
        RectF pantalla = new RectF(0, 0, ancho, alto);
        RectF imagen = new RectF(0, 0, alto, ancho);
        imagen.offset(pantalla.centerX() - imagen.centerX(), pantalla.centerY() - imagen.centerY());
        Matrix matriz = new Matrix();
        matriz.setRectToRect(pantalla, imagen, Matrix.ScaleToFit.FILL);
        matriz.postRotate(giro == Surface.ROTATION_90 ? -90 : 90, pantalla.centerX(), pantalla.centerY());
        vista.setTransform(matriz);
    }

    private void seguir(Float altura) {
        long ahora = SystemClock.elapsedRealtime();
        Cabeceo.Estado estado = altura == null ? cabeceo.sinCara(ahora) : cabeceo.cara(altura, ahora);
        if (estado == Cabeceo.Estado.ALARMA) {
            alarma.sonar();
        }
        // La mayor caída de los últimos segundos queda a la vista, para ajustar cuánto es un cabeceo.
        if (cabeceo.caida() > maxima || ahora - desdeMaxima > 4_000) {
            maxima = cabeceo.caida();
            desdeMaxima = ahora;
        }
        if (ahora - dibujado < 200) {
            return;
        }
        dibujado = ahora;
        datos.setTextColor(alarma.sonando() ? Estilo.ROJO : estilo.tinta);
        datos.setText(alarma.sonando() ? "¡DESPERTATE! Tocá para apagarla" : String.format(Locale.ROOT,
                "%s · bajó %.0f (máx. %.0f) · cabeceos %d", TEXTOS[estado.ordinal()],
                cabeceo.caida(), maxima, cabeceo.cortos(ahora)));
        Log.i("Cabeceo", String.format(Locale.ROOT, "%s caida=%.0f cara=%s alarma=%b", estado, cabeceo.caida(),
                altura == null ? "no" : String.valueOf(Math.round(altura)), alarma.sonando()));
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture textura, int ancho, int alto) {
        girar(ancho, alto);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture textura) {
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture textura) {
    }

    /** Sin el tacómetro y la cápsula, que tapan la cara. */
    @Override
    protected void onStart() {
        super.onStart();
        abierta = true;
        Vigia.revisar();
    }

    /** Al salir se apaga: la cámara nunca queda mirando de fondo. */
    @Override
    protected void onStop() {
        abierta = false;
        Vigia.revisar();
        alarma.cortar();
        if (ojo != null) {
            ojo.cerrar();
            ojo = null;
        }
        super.onStop();
        if (Ojo.conPermiso(this)) {
            finish();
        }
    }
}
