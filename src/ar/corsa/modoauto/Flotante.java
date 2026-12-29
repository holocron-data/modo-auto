package ar.corsa.modoauto;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Una pieza sobre las otras apps. Un toque vuelve al inicio, tres proponen cerrarla y arrastrarla la cambia de lugar en esa app. */
final class Flotante implements View.OnTouchListener {
    static final long ENTRE_TOQUES_MS = 400;
    private static final long ESPERA_MS = 350;
    private static long ultimoToque;

    /** La cerró el usuario: no se muestra hasta que la pida o pase por el inicio. */
    boolean cerrada;

    private final Context contexto;
    private final WindowManager ventanas;
    private final SharedPreferences memoria;
    private final WindowManager.LayoutParams lugar;
    private final String nombre;
    private final Supplier<View> fabrica;
    private final Consumer<Flotante> alTercerToque;
    private View pieza;
    private int toques;
    private final Runnable decidir = this::decidir;
    private float tocoX;
    private float tocoY;
    private int desdeX;
    private int desdeY;
    private boolean agarrada;
    private boolean conDedo;
    private final int deFabricaX;
    private final int deFabricaY;
    private String app;
    private final Runnable agarrar = () -> {
        agarrada = true;
        pieza.setAlpha(0.6f); // Señal de que ya se puede mover.
        pieza.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    };

    Flotante(Context contexto, String nombre, int esquina, int x, int y, Supplier<View> fabrica,
            Consumer<Flotante> alTercerToque) {
        this.contexto = contexto;
        this.nombre = nombre;
        this.fabrica = fabrica;
        this.alTercerToque = alTercerToque;
        ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
        memoria = contexto.getSharedPreferences("posiciones", Context.MODE_PRIVATE);
        lugar = ventana(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        lugar.gravity = esquina;
        deFabricaX = x;
        deFabricaY = y;
        ubicar();
    }

    /** Va al lugar guardado para esa app; si ahí nunca la movieron, al general. Null: no se sabe qué app es. */
    void ponerEn(String cual) {
        if (conDedo || Objects.equals(app, cual)) {
            return;
        }
        app = cual;
        ubicar();
        if (pieza != null) {
            ventanas.updateViewLayout(pieza, lugar);
        }
    }

    private void ubicar() {
        lugar.x = memoria.getInt(clave("X"), memoria.getInt(nombre + "X", deFabricaX));
        lugar.y = memoria.getInt(clave("Y"), memoria.getInt(nombre + "Y", deFabricaY));
    }

    private String clave(String eje) {
        return nombre + eje + (app == null ? "" : ":" + app);
    }

    @SuppressWarnings("deprecation") // TYPE_PHONE: solo Android 7.
    static WindowManager.LayoutParams ventana(int banderas) {
        return new WindowManager.LayoutParams(-2, -2,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                banderas, PixelFormat.TRANSLUCENT);
    }

    static boolean recienTocada() {
        return SystemClock.uptimeMillis() - ultimoToque < ENTRE_TOQUES_MS;
    }

    private void contarToque(View vista) {
        toques++;
        vista.removeCallbacks(decidir);
        if (toques == 3) {
            toques = 0;
            alTercerToque.accept(this);
        } else {
            vista.postDelayed(decidir, ENTRE_TOQUES_MS);
        }
    }

    /** No hubo más toques: uno solo vuelve al inicio. */
    private void decidir() {
        if (toques == 1) {
            contexto.startActivity(new Intent(contexto, Inicio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        toques = 0;
    }

    @SuppressLint("ClickableViewAccessibility")
    void mostrar() {
        if (cerrada || pieza != null || !Settings.canDrawOverlays(contexto)) {
            return;
        }
        pieza = fabrica.get();
        pieza.setOnTouchListener(this);
        ventanas.addView(pieza, lugar);
    }

    void esconder() {
        if (pieza != null) {
            pieza.removeCallbacks(agarrar);
            pieza.removeCallbacks(decidir);
            toques = 0;
            conDedo = false;
            ventanas.removeView(pieza);
            pieza = null;
        }
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouch(View vista, MotionEvent dedo) {
        float dx = dedo.getRawX() - tocoX;
        float dy = dedo.getRawY() - tocoY;
        switch (dedo.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tocoX = dedo.getRawX();
                tocoY = dedo.getRawY();
                desdeX = lugar.x;
                desdeY = lugar.y;
                agarrada = false;
                conDedo = true;
                ultimoToque = SystemClock.uptimeMillis();
                vista.removeCallbacks(decidir);
                vista.postDelayed(agarrar, ESPERA_MS);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!agarrada && Math.hypot(dx, dy) > ViewConfiguration.get(contexto).getScaledTouchSlop()) {
                    vista.removeCallbacks(agarrar);
                    agarrar.run();
                }
                if (agarrada) {
                    lugar.x = desdeX + Math.round(dx);
                    lugar.y = desdeY + Math.round(dy);
                    dejarEnPantalla(vista);
                    ventanas.updateViewLayout(vista, lugar);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                vista.removeCallbacks(agarrar);
                vista.setAlpha(1);
                conDedo = false;
                if (agarrada) {
                    toques = 0;
                    memoria.edit().putInt(clave("X"), lugar.x).putInt(clave("Y"), lugar.y).apply();
                } else if (dedo.getActionMasked() == MotionEvent.ACTION_UP) {
                    contarToque(vista);
                }
                return true;
            default:
                return false;
        }
    }

    @SuppressWarnings("deprecation") // getDefaultDisplay: el reemplazo pide Android 11.
    private void dejarEnPantalla(View vista) {
        Point pantalla = new Point();
        ventanas.getDefaultDisplay().getSize(pantalla);
        int sobra = pantalla.x - vista.getWidth();
        boolean centrada = (lugar.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL;
        int minimo = centrada ? -sobra / 2 : 0;
        lugar.x = Math.max(minimo, Math.min(lugar.x, minimo + sobra));
        lugar.y = Math.max(0, Math.min(lugar.y, pantalla.y - vista.getHeight()));
    }
}
