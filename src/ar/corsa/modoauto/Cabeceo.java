package ar.corsa.modoauto;

import java.util.ArrayDeque;

/**
 * Decide si el conductor cabecea, solo con la altura de la cabeza sobre los hombros: no mira los ojos.
 * Aprende la altura normal y cuenta únicamente lo que baja, en porcentaje de esa altura.
 * Al agachar mucho la cabeza se la puede dejar de ver antes de que baje del todo: si la venía
 * viendo bien y se pierde justo mientras bajaba, es un cabeceo. Si se pierde de otra forma o no es claro, no suena.
 * No usa nada de Android, para poder probarlo en la Mac (pruebas/probar.sh).
 */
final class Cabeceo {
    enum Estado { APRENDIENDO, SIN_CARA, NORMAL, ABAJO, ALARMA }

    /** Qué parte de la altura normal tiene que perder. Los cabeceos medidos pierden entre 53 y 85. */
    static final double CAIDA = 40;
    /** Bajar esto de golpe, justo antes de perder la cara, ya es agachar la cabeza. */
    static final double AMAGUE = 12;
    /** Mirar el tablero o la tablet dura menos que esto. */
    static final long ABAJO_MS = 1_200;
    /** Más corto que esto es un pozo. */
    static final long POZO_MS = 300;
    static final int CABECEOS = 3;
    static final long VENTANA_MS = 60_000;
    /** Cuánto la tiene que haber visto antes de perderla, para confiar en que era un cabeceo. */
    private static final long CONFIAR_MS = 1_500;
    private static final long CONFIAR_MAXIMO_MS = 10_000;
    /** Sin volver a verla no se sabe si ya levantó la cabeza: se deja de sonar. */
    private static final long PERDIDA_MS = 6_000;
    private static final long ATENDIDO_MS = 5_000;
    private static final long GOLPE_MS = 1_000;
    private static final long APRENDER_MS = 5_000;
    /** Tiempo en el que la posición normal acompaña un cambio de postura. */
    private static final double SEGUIR_MS = 20_000;
    /** Un hueco más largo que esto entre cuadros no se puede interpretar. */
    private static final long HUECO_MS = 1_500;
    /** Si sigue abajo tanto tiempo, no duerme: se acomodó o movieron la tablet. */
    private static final long REACOMODO_MS = 15_000;

    private final long[] cortos = new long[CABECEOS];
    private int cuantos;
    private double normal;
    private double caida;
    private long anterior = -1;
    private long aprendido;
    private long bajoDesde = -1;
    private long atendidoHasta;
    private long perdidaDesde = -1;
    /** Cuánto se la vio últimamente; sube al verla y baja al perderla. */
    private long vista;
    /** Momento y caída de los últimos cuadros con cara: contra el más alto se mide el amague. */
    private final ArrayDeque<double[]> recientes = new ArrayDeque<>();
    private Estado estado = Estado.APRENDIENDO;

    Estado estado() {
        return estado;
    }

    /** Cuánto bajó respecto de lo normal, en porcentaje. */
    double caida() {
        return caida;
    }

    /** Cabeceos cortos en el último minuto. */
    int cortos(long ahora) {
        int cuenta = 0;
        for (int i = 0; i < Math.min(cuantos, CABECEOS); i++) {
            if (ahora - cortos[i] < VENTANA_MS) {
                cuenta++;
            }
        }
        return cuenta;
    }

    /** Tocó la pantalla: está despierto. Se olvida lo anterior y le da un momento para acomodarse. */
    void atender(long ahora) {
        bajoDesde = -1;
        cuantos = 0;
        atendidoHasta = ahora + ATENDIDO_MS;
        estado = estado == Estado.APRENDIENDO ? estado : Estado.NORMAL;
    }

    /** Un cuadro con cara. {@code altura}: de la cabeza sobre los hombros, en cualquier medida. */
    Estado cara(double altura, long ahora) {
        long paso = paso(ahora);
        if (estado == Estado.APRENDIENDO) {
            // El primer cuadro vale entero; después, promedio de los primeros segundos con cara.
            acercar(altura, aprendido == 0 ? 1 : (double) paso / (aprendido + paso));
            aprendido += Math.max(1, paso);
            if (aprendido >= APRENDER_MS) {
                estado = Estado.NORMAL;
            }
            return estado;
        }
        caida = 100 * (normal - altura) / normal;
        perdidaDesde = -1;
        vista = Math.min(CONFIAR_MAXIMO_MS, vista + paso);
        recientes.addLast(new double[] {ahora, caida});
        while (ahora - recientes.getFirst()[0] > GOLPE_MS) {
            recientes.removeFirst();
        }
        if (ahora < atendidoHasta) {
            return estado = Estado.NORMAL;
        }
        if (caida >= CAIDA) {
            return abajo(ahora);
        }
        if (bajoDesde >= 0) {
            long duro = ahora - bajoDesde;
            bajoDesde = -1;
            if (estado != Estado.ALARMA && duro >= POZO_MS) {
                cortos[cuantos++ % CABECEOS] = ahora;
                if (cortos(ahora) == CABECEOS) {
                    cuantos = 0;
                    return estado = Estado.ALARMA;
                }
            }
        }
        acercar(altura, paso / SEGUIR_MS);
        return estado = Estado.NORMAL;
    }

    private void acercar(double altura, double peso) {
        normal += (altura - normal) * peso;
    }

    /** Un cuadro sin cara. */
    Estado sinCara(long ahora) {
        long paso = paso(ahora);
        if (estado == Estado.APRENDIENDO) {
            return estado;
        }
        if (ahora < atendidoHasta) {
            return estado = Estado.SIN_CARA;
        }
        if (perdidaDesde < 0) {
            perdidaDesde = ahora;
            if (bajoDesde < 0 && vista >= CONFIAR_MS && amago() >= AMAGUE) {
                bajoDesde = ahora;
            }
        }
        vista = Math.max(0, vista - paso / 2);
        if (ahora - perdidaDesde > PERDIDA_MS) {
            bajoDesde = -1;
        }
        return bajoDesde >= 0 ? abajo(ahora) : (estado = Estado.SIN_CARA);
    }

    private double amago() {
        double alta = caida;
        for (double[] cuadro : recientes) {
            alta = Math.min(alta, cuadro[1]);
        }
        return caida - alta;
    }

    private Estado abajo(long ahora) {
        if (bajoDesde < 0) {
            bajoDesde = ahora;
        }
        long lleva = ahora - bajoDesde;
        if (lleva > REACOMODO_MS) {
            reiniciar();
            return estado;
        }
        return estado = lleva >= ABAJO_MS ? Estado.ALARMA : Estado.ABAJO;
    }

    private long paso(long ahora) {
        long paso = anterior < 0 ? 0 : ahora - anterior;
        anterior = ahora;
        if (paso > HUECO_MS) {
            bajoDesde = -1;
            perdidaDesde = -1;
            recientes.clear();
            return 0;
        }
        return paso;
    }

    private void reiniciar() {
        estado = Estado.APRENDIENDO;
        aprendido = 0;
        bajoDesde = -1;
        perdidaDesde = -1;
        vista = 0;
        cuantos = 0;
        caida = 0;
        recientes.clear();
    }
}
