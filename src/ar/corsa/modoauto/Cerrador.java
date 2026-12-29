package ar.corsa.modoauto;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * Cierra o achica las ventanas de las otras apps como lo haría una mano: toca la rayita de arriba y después el botón.
 * Android no deja hacerlo de otra forma. Solo busca esos botones: no lee el contenido de las apps.
 */
public class Cerrador extends AccessibilityService {
    private static final long MENU_MS = 400;
    private static final long CIERRE_MS = 600;
    private static final int VUELTAS = 8;
    /** Al desbloquear o al cerrar una, las demás tardan en aparecer: se da por terminado recién a la tercera sin ver otra. */
    private static final int REINTENTOS = 3;
    private static final long REINTENTO_MS = 500;
    /** Lugar en el menú, contando desde el final: achicar, agrandar, cerrar. */
    private static final int CERRAR = 1;
    private static final int ACHICAR = 3;

    private static Cerrador activo;

    private final Handler hilo = new Handler(Looper.getMainLooper());
    private final List<Runnable> alTerminar = new ArrayList<>();
    private boolean trabajando;

    static boolean puede() {
        return activo != null;
    }

    static boolean hayVentanas() {
        if (activo != null) {
            for (AccessibilityWindowInfo ventana : activo.getWindows()) {
                if (activo.esRayita(ventana)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Si la ventana de más adelante es de una de esas apps. */
    static boolean adelanteHay(Collection<String> apps) {
        if (activo != null) {
            for (AccessibilityWindowInfo ventana : activo.getWindows()) {
                AccessibilityNodeInfo raiz = ventana.getRoot();
                if (ventana.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && raiz != null) {
                    return apps.contains(String.valueOf(raiz.getPackageName()));
                }
            }
        }
        return false;
    }

    /** La que está adelante. Avisa qué app era, o null si no había ninguna para cerrar. */
    static void cerrarUna(Consumer<String> despues) {
        activo.elegirEnLaDeAdelante(CERRAR, despues);
    }

    /** Si ya las está cerrando, espera a que termine. */
    static void cerrarTodas(Runnable despues) {
        activo.alTerminar.add(despues);
        if (!activo.trabajando) {
            activo.trabajando = true;
            activo.seguir(CERRAR, VUELTAS, REINTENTOS);
        }
    }

    /** Las corre para que se vea lo que quedó atrás. */
    static void achicarTodas() {
        if (!activo.trabajando) {
            activo.trabajando = true;
            activo.seguir(ACHICAR, VUELTAS, REINTENTOS);
        }
    }

    private void seguir(int boton, int quedan, int reintentos) {
        elegirEnLaDeAdelante(boton, app -> {
            Log.i("ModoAuto", (boton == CERRAR ? "Cerrar: " : "Achicar: ") + (app == null ? "ninguna" : app));
            if (app != null && quedan > 1) {
                seguir(boton, quedan - 1, REINTENTOS);
                return;
            }
            if (app == null && reintentos > 0) {
                hilo.postDelayed(() -> seguir(boton, quedan, reintentos - 1), REINTENTO_MS);
                return;
            }
            trabajando = false;
            List<Runnable> pendientes = new ArrayList<>(alTerminar);
            alTerminar.clear();
            pendientes.forEach(Runnable::run);
        });
    }

    private void elegirEnLaDeAdelante(int cual, Consumer<String> despues) {
        AccessibilityWindowInfo rayita = rayitaDeAdelante();
        if (rayita == null) {
            despues.accept(null);
            return;
        }
        AccessibilityNodeInfo raiz = rayita.getRoot();
        String app = raiz == null ? "" : String.valueOf(raiz.getPackageName());
        tocar(lugarDe(rayita));
        hilo.postDelayed(() -> {
            AccessibilityNodeInfo boton = botonDelMenu(app, cual);
            if (boton == null || !boton.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                despues.accept(null);
                return;
            }
            hilo.postDelayed(() -> despues.accept(app), CIERRE_MS);
        }, MENU_MS);
    }

    /** Null si no hay ventanas de otras apps, o si algo tapa la rayita: ahí un toque le pegaría a otra cosa. */
    private AccessibilityWindowInfo rayitaDeAdelante() {
        List<AccessibilityWindowInfo> encima = new ArrayList<>();
        for (AccessibilityWindowInfo ventana : getWindows()) { // De la de más adelante a la de más atrás.
            if (esRayita(ventana)) {
                Rect lugar = lugarDe(ventana);
                for (AccessibilityWindowInfo otra : encima) {
                    if (lugarDe(otra).contains(lugar.centerX(), lugar.centerY())) {
                        Log.i("ModoAuto", "Rayita tapada por " + otra.getTitle() + ", tipo " + otra.getType());
                        return null;
                    }
                }
                return ventana;
            }
            encima.add(ventana);
        }
        return null;
    }

    /** Samsung le pone a cada ventana libre otra chiquita arriba, sin título y sin nada adentro. */
    private boolean esRayita(AccessibilityWindowInfo ventana) {
        AccessibilityNodeInfo raiz = ventana.getRoot();
        Rect lugar = lugarDe(ventana);
        float densidad = getResources().getDisplayMetrics().density;
        return ventana.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && ventana.getTitle() == null
                && raiz != null && raiz.getChildCount() == 0 && !getPackageName().contentEquals(raiz.getPackageName())
                && lugar.width() < 100 * densidad && lugar.height() < 60 * densidad;
    }

    private AccessibilityNodeInfo botonDelMenu(String app, int cual) {
        for (AccessibilityWindowInfo ventana : getWindows()) {
            AccessibilityNodeInfo raiz = ventana.getRoot();
            if (raiz == null || ventana.getTitle() != null || !app.contentEquals(raiz.getPackageName())
                    || lugarDe(ventana).height() > 60 * getResources().getDisplayMetrics().density) {
                continue;
            }
            List<AccessibilityNodeInfo> botones = new ArrayList<>();
            juntarBotones(raiz, botones);
            if (botones.size() >= 3) {
                return botones.get(botones.size() - cual);
            }
        }
        return null;
    }

    private static void juntarBotones(AccessibilityNodeInfo nodo, List<AccessibilityNodeInfo> botones) {
        if ("android.widget.ImageButton".contentEquals(String.valueOf(nodo.getClassName()))) {
            botones.add(nodo);
        }
        for (int i = 0; i < nodo.getChildCount(); i++) {
            AccessibilityNodeInfo hijo = nodo.getChild(i);
            if (hijo != null) {
                juntarBotones(hijo, botones);
            }
        }
    }

    private void tocar(Rect lugar) {
        Path punto = new Path();
        punto.moveTo(lugar.centerX(), lugar.centerY());
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(punto, 0, 50)).build(), null, null);
    }

    private static Rect lugarDe(AccessibilityWindowInfo ventana) {
        Rect lugar = new Rect();
        ventana.getBoundsInScreen(lugar);
        return lugar;
    }

    @Override
    protected void onServiceConnected() {
        activo = this;
        Inicio.redibujar();
    }

    @Override
    public void onDestroy() {
        activo = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent aviso) {
        Inicio.cambiaronVentanas();
    }

    @Override
    public void onInterrupt() {
    }
}
