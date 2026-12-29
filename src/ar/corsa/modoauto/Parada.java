package ar.corsa.modoauto;

/** Decide cuándo vale la pena preguntar si se está estacionando: una sola vez por cada vez que se anduvo. */
final class Parada {
    static final long QUIETO_MS = 3 * 60_000;
    /** Más rápido que esto es el auto andando, y no la tablet en la mano. */
    private static final int ANDANDO_KMH = 15;

    private boolean anduvo;
    private long quietoDesde = -1;

    /** Con cada velocidad (negativa: sin señal). Devuelve si hay que preguntar porque lleva rato quieto. */
    boolean anotar(int velocidad, long ahora) {
        if (velocidad < 0) {
            return false;
        }
        if (velocidad > 0) {
            anduvo |= velocidad >= ANDANDO_KMH;
            quietoDesde = -1;
            return false;
        }
        if (quietoDesde < 0) {
            quietoDesde = ahora;
        }
        return ahora - quietoDesde >= QUIETO_MS && termino();
    }

    /** Era un embotellamiento: cuando vuelva a quedar quieto, se pregunta de nuevo. */
    void sigueViaje() {
        anduvo = true;
    }

    /** Al bloquear la tablet o apagar el auto. Devuelve si hay que preguntar. */
    boolean termino() {
        boolean preguntar = anduvo;
        anduvo = false;
        return preguntar;
    }
}
