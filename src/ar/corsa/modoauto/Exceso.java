package ar.corsa.modoauto;

/** Decide cuándo hacer «pip pip»: una vez por cada vez que se pasa del límite, no todo el tiempo. */
final class Exceso {
    /** Hay que bajar esto del límite para que vuelva a avisar: si no, sonaría sin parar yendo justo al límite. */
    private static final int AFLOJAR_KMH = 3;
    /** El límite puede cambiar a cada cuadra. */
    private static final long ENTRE_AVISOS_MS = 10_000;

    private boolean pasado;
    private long ultimo = -ENTRE_AVISOS_MS;

    /** Con cada velocidad; {@code limite} 0 es que no se conoce. Devuelve si hay que avisar. */
    boolean anotar(int velocidad, int limite, long ahora) {
        if (limite <= 0 || velocidad <= limite - AFLOJAR_KMH) {
            pasado = false;
            return false;
        }
        if (velocidad <= limite || pasado || ahora - ultimo < ENTRE_AVISOS_MS) {
            return false;
        }
        pasado = true;
        ultimo = ahora;
        return true;
    }
}
