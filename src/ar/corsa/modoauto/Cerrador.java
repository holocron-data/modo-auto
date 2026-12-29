package ar.corsa.modoauto;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Cierra o achica las ventanas de las otras apps como lo haría una mano: toca la rayita de arriba y después el botón.
 * También pasa de un usuario de la tablet a otro desde los ajustes. Android no deja hacerlo de otra forma. Solo busca
 * esos botones: no lee el contenido de las apps.
 */
public class Cerrador extends AccessibilityService {
    private static final long MENU_MS = 400;
    /** Con la tablet cargada el menú tarda, y volver a tocar la rayita lo cierra: conviene esperarlo. */
    private static final int VUELTAS_MENU = 7;
    private static final long CIERRE_MS = 600;
    private static final int VUELTAS = 8;
    /** Al desbloquear o al cerrar una, las demás tardan en aparecer: se da por terminado recién a la tercera sin ver otra. */
    private static final int REINTENTOS = 3;
    private static final long REINTENTO_MS = 500;
    /** Lugar en el menú, contando desde el final: achicar, agrandar, cerrar. */
    private static final int CERRAR = 1;
    private static final int ACHICAR = 3;

    private static final String AJUSTES = "com.android.settings";
    private static final int VUELTAS_AJUSTES = 25;
    private static final long VUELTA_AJUSTES_MS = 300;

    private static Cerrador activo;

    private final Handler hilo = new Handler(Looper.getMainLooper());
    private final List<Runnable> alTerminar = new ArrayList<>();
    private boolean trabajando;

    static boolean puede() {
        return activo != null;
    }

    static boolean trabajando() {
        return activo != null && activo.trabajando;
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

    /** De qué app es la ventana de más adelante; null si no se sabe. */
    static String adelante() {
        if (activo != null) {
            for (AccessibilityWindowInfo ventana : activo.getWindows()) {
                AccessibilityNodeInfo raiz = ventana.getRoot();
                if (ventana.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && raiz != null) {
                    return String.valueOf(raiz.getPackageName());
                }
            }
        }
        return null;
    }

    /** La ventana libre de esa app está adelante y ocupa también el lugar de la barra. */
    static boolean tapaLaBarra(String app) {
        AccessibilityWindowInfo rayita = activo == null ? null : activo.rayitaDeAdelante();
        if (rayita == null || rayita.getRoot() == null || !app.contentEquals(rayita.getRoot().getPackageName())) {
            return false;
        }
        for (AccessibilityWindowInfo ventana : activo.getWindows()) {
            AccessibilityNodeInfo raiz = ventana.getRoot();
            if (raiz != null && app.contentEquals(raiz.getPackageName()) && !activo.esRayita(ventana)) {
                return lugarDe(ventana).left
                        < Costado.ANCHO_DP / 2 * activo.getResources().getDisplayMetrics().density;
            }
        }
        return false;
    }

    /** Si ya las está cerrando, espera a que termine. */
    static void cerrarTodas(Runnable despues) {
        activo.alTerminar.add(despues);
        if (!activo.trabajando) {
            activo.trabajando = true;
            activo.seguir(CERRAR, VUELTAS, REINTENTOS);
        }
    }

    /** Cierra solo esa, cuando quede adelante. Si ya se están cerrando todas, espera a que termine. */
    static void cerrar(String app, Runnable despues) {
        activo.alTerminar.add(despues);
        if (!activo.trabajando) {
            activo.trabajando = true;
            activo.cerrarCuandoAparezca(app, VUELTAS);
        }
    }

    private void cerrarCuandoAparezca(String app, int quedan) {
        AccessibilityWindowInfo rayita = rayitaDeAdelante();
        AccessibilityNodeInfo raiz = rayita == null ? null : rayita.getRoot();
        if (raiz != null && app.contentEquals(raiz.getPackageName())) {
            elegirEnLaDeAdelante(CERRAR, cerrada -> {
                Log.i("ModoAuto", "Cerrar solo " + app + ": " + (cerrada != null));
                if (cerrada == null && quedan > 0) { // El menú no llegó a abrirse.
                    cerrarCuandoAparezca(app, Math.min(quedan - 1, 2));
                } else {
                    avisarQueTermino();
                }
            });
        } else if (quedan > 0) {
            hilo.postDelayed(() -> cerrarCuandoAparezca(app, quedan - 1), REINTENTO_MS);
        } else {
            Log.i("ModoAuto", "Cerrar solo " + app + ": no apareció");
            avisarQueTermino();
        }
    }

    private void avisarQueTermino() {
        trabajando = false;
        List<Runnable> pendientes = new ArrayList<>(alTerminar);
        alTerminar.clear();
        pendientes.forEach(Runnable::run);
    }

    /**
     * Las corre para que se vea lo que quedó atrás. Si a la primera no hay ninguna adelante no insiste: lo nuevo ya se ve,
     * y al cerrarlo se achicaría la app que lo pidió, por ejemplo en medio de un inicio de sesión.
     */
    static void achicarTodas() {
        if (!activo.trabajando) {
            activo.trabajando = true;
            activo.seguir(ACHICAR, VUELTAS, 0);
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
            avisarQueTermino();
        });
    }

    static void taparConCargando() {
        Cargando.mostrar(activo, 0);
    }

    enum Pase { HECHO, NO_TIENE, NO_SE_PUDO }

    /**
     * Pasa al usuario de la tablet que es dueño de esa cuenta, tocando su nombre y «Cambiar a…» en los ajustes, que ya
     * tienen que estar abiertos en la lista de usuarios. Los dos textos tienen que coincidir enteros: no toca otra cosa.
     */
    static void pasarAlDe(String mail, Consumer<Pase> despues) {
        String propio = activo.textoDeAjustes("user_you");
        String cambiar = activo.textoDeAjustes("user_switch_to_user");
        if (propio == null || cambiar == null) {
            despues.accept(Pase.NO_SE_PUDO);
            return;
        }
        activo.esperar(textos -> textos.stream().anyMatch(t -> Usuarios.esPropio(t, propio)), VUELTAS_AJUSTES, lista -> {
            String nombre = lista == null ? null : Usuarios.deQuien(mail, lista, propio);
            if (nombre == null) {
                despues.accept(lista == null ? Pase.NO_SE_PUDO : Pase.NO_TIENE);
                return;
            }
            String boton = cambiar.replace("%s", nombre).replace("%1$s", nombre);
            activo.tocarEnAjustes(nombre);
            activo.esperar(textos -> textos.contains(boton), VUELTAS_AJUSTES, detalle -> despues.accept(
                    detalle != null && activo.tocarEnAjustes(boton) ? Pase.HECHO : Pase.NO_SE_PUDO));
        });
    }

    /** Lo que muestran los ajustes cuando se cumple, o null si no pasa a tiempo. */
    private void esperar(Predicate<List<String>> listo, int quedan, Consumer<List<String>> despues) {
        List<String> textos = new ArrayList<>();
        for (AccessibilityNodeInfo nodo : textosDeAjustes()) {
            textos.add(nodo.getText().toString());
        }
        if (listo.test(textos)) {
            despues.accept(textos);
        } else if (quedan == 0) {
            despues.accept(null);
        } else {
            hilo.postDelayed(() -> esperar(listo, quedan - 1, despues), VUELTA_AJUSTES_MS);
        }
    }

    private boolean tocarEnAjustes(String texto) {
        for (AccessibilityNodeInfo nodo : textosDeAjustes()) {
            if (texto.contentEquals(nodo.getText())) {
                AccessibilityNodeInfo renglon = nodo;
                while (renglon != null && !renglon.isClickable()) {
                    renglon = renglon.getParent();
                }
                return renglon != null && renglon.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
        }
        return false;
    }

    private List<AccessibilityNodeInfo> textosDeAjustes() {
        List<AccessibilityNodeInfo> textos = new ArrayList<>();
        for (AccessibilityWindowInfo ventana : getWindows()) {
            AccessibilityNodeInfo raiz = ventana.getRoot();
            if (raiz != null && AJUSTES.contentEquals(raiz.getPackageName())) {
                juntarTextos(raiz, textos);
            }
        }
        return textos;
    }

    private static void juntarTextos(AccessibilityNodeInfo nodo, List<AccessibilityNodeInfo> textos) {
        if (nodo.getText() != null) {
            textos.add(nodo);
        }
        for (int i = 0; i < nodo.getChildCount(); i++) {
            AccessibilityNodeInfo hijo = nodo.getChild(i);
            if (hijo != null) {
                juntarTextos(hijo, textos);
            }
        }
    }

    /** El texto tal como lo escribe esta tablet, en su idioma. */
    private String textoDeAjustes(String cual) {
        try {
            Resources ajustes = getPackageManager().getResourcesForApplication(AJUSTES);
            int numero = ajustes.getIdentifier(cual, "string", AJUSTES);
            return numero == 0 ? null : ajustes.getString(numero);
        } catch (PackageManager.NameNotFoundException falta) {
            return null;
        }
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
        tocarEnElMenu(app, cual, VUELTAS_MENU, despues);
    }

    private void tocarEnElMenu(String app, int cual, int quedan, Consumer<String> despues) {
        hilo.postDelayed(() -> {
            AccessibilityNodeInfo boton = botonDelMenu(app, cual);
            if (boton != null && boton.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                hilo.postDelayed(() -> despues.accept(app), CIERRE_MS);
            } else if (quedan > 0) {
                tocarEnElMenu(app, cual, quedan - 1, despues);
            } else {
                despues.accept(null);
            }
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
        Vigia.arrancar(this); // Al actualizarse, o si Android la cerró, no espera a que toquen Inicio.
        Cargando.mudar(this);
        Inicio.redibujar();
    }

    @Override
    public void onDestroy() {
        Cargando.terminar();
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
