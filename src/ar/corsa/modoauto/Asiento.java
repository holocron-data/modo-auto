package ar.corsa.modoauto;

/**
 * Con el auto quieto, distingue un embotellamiento de estacionar: mientras la cámara vea al conductor no se pregunta.
 * No usa nada de Android, para poder probarlo en la Mac (pruebas/probar.sh).
 */
final class Asiento {
    /** Si en este tiempo no vio a nadie (de noche, por ejemplo), se pregunta como si no hubiera cámara. */
    static final long PRIMERA_MS = 6_000;
    /** Mirar por la ventanilla o para atrás dura menos que esto. */
    static final long SE_FUE_MS = 8_000;

    private long desde = -1;
    private long vista = -1;

    void empezar(long ahora) {
        desde = ahora;
        vista = -1;
    }

    void terminar() {
        desde = -1;
    }

    boolean mirando() {
        return desde >= 0;
    }

    void hayCara(long ahora) {
        vista = ahora;
    }

    /** Devuelve si hay que preguntar. Se consulta cada segundo, lleguen o no imágenes. */
    boolean preguntar(long ahora) {
        return mirando() && (vista < 0 ? ahora - desde >= PRIMERA_MS : ahora - vista >= SE_FUE_MS);
    }
}
