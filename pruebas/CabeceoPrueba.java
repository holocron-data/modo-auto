package ar.corsa.modoauto;

import java.util.Random;

/** Movimientos simulados, a cuatro cuadros por segundo, lo que da la tablet. */
public class CabeceoPrueba {
    private static final int CUADRO = 250;
    private static int fallas;

    private final Cabeceo cabeceo = new Cabeceo();
    private final Random temblor = new Random(1);
    private long ahora = 1_000;
    private long alarma = -1;

    /** Sostiene la cabeza {@code grados} más abajo (25 son la mitad de la altura) de lo normal. */
    private CabeceoPrueba mover(double grados, long ms) {
        for (long fin = ahora + ms; ahora < fin; ahora += CUADRO) {
            double ruido = temblor.nextGaussian();
            ver(cabeceo.cara(24 * (1 - (grados + ruido) / 50), ahora));
        }
        return this;
    }

    private CabeceoPrueba perder(long ms) {
        for (long fin = ahora + ms; ahora < fin; ahora += CUADRO) {
            ver(cabeceo.sinCara(ahora));
        }
        return this;
    }

    private void ver(Cabeceo.Estado estado) {
        if (estado == Cabeceo.Estado.ALARMA && alarma < 0) {
            alarma = ahora;
        }
    }

    private void espera(String que, boolean suena) {
        boolean bien = (alarma >= 0) == suena;
        fallas += bien ? 0 : 1;
        System.out.println((bien ? "bien   " : "FALLA  ") + que + (suena ? " -> suena" : " -> no suena"));
    }

    private static CabeceoPrueba manejando() {
        return new CabeceoPrueba().mover(0, 10_000);
    }

    public static void main(String[] nada) {
        manejando().mover(0, 600_000).espera("Diez minutos normal", false);
        manejando().mover(40, 2_000).espera("Se le cae la cabeza", true);
        manejando().mover(24, 200).perder(2_000).espera("Se le cae tanto que se pierde la cara", true);
        manejando().mover(40, 900).mover(0, 5_000).espera("Mira abajo un segundo", false);
        CabeceoPrueba tres = manejando();
        for (int i = 0; i < 3; i++) {
            tres.mover(32, 600).mover(0, 8_000);
        }
        tres.espera("Tres cabeceos cortos en medio minuto", true);
        CabeceoPrueba lejos = manejando();
        for (int i = 0; i < 6; i++) {
            lejos.mover(32, 600).mover(0, 40_000);
        }
        lejos.espera("Mira abajo cada 40 segundos", false);
        CabeceoPrueba pozos = manejando();
        for (int i = 0; i < 20; i++) {
            pozos.mover(32, 150).mover(-24, 150).mover(0, 1_500);
        }
        pozos.espera("Veinte pozos seguidos", false);
        manejando().perder(1_800).mover(0, 5_000).espera("Mira un espejo", false);
        manejando().perder(30_000).espera("No le ve la cara", false);
        manejando().mover(10, 150).perder(1_500).espera("Amaga a bajar y se pierde la cara", true);
        CabeceoPrueba cortos = manejando();
        for (int i = 0; i < 3; i++) {
            cortos.mover(10, 150).perder(700).mover(0, 6_000);
        }
        cortos.espera("Tres cabeceos cortos perdiendo la cara", true);
        for (int fase = 0; fase < 1_000; fase += CUADRO) {
            CabeceoPrueba lento = manejando().mover(0, fase).mover(2, 200).mover(6, 200).mover(14, 200);
            if (lento.perder(1_500).alarma < 0) {
                lento.espera("Baja de a poco y se pierde la cara", true);
            }
        }
        CabeceoPrueba suave = manejando();
        for (int i = 1; i <= 24; i++) {
            suave.mover(i, 125); // Tres segundos para bajar la mitad de la altura.
        }
        suave.mover(24, 1_000).espera("Se va durmiendo de a poco", true);
        manejando().mover(16, 20_000).espera("Baja un tercio y se queda", false);
        CabeceoPrueba toque = manejando().mover(10, 150).perder(4_000);
        toque.cabeceo.atender(toque.ahora);
        toque.alarma = -1;
        toque.perder(3_000).mover(0, 10_000).espera("Tocó la pantalla", false);
        toque.mover(40, 2_000).espera("Tocó, y más tarde cabecea de nuevo", true);
        CabeceoPrueba noche = manejando().perder(12_000);
        for (int i = 0; i < 30; i++) {
            noche.perder(5_000).mover(0, 300).mover(10, 150);
        }
        noche.espera("De noche casi no lo ve", false);
        manejando().mover(-40, 5_000).mover(0, 3_000).espera("Levanta la cabeza", false);
        CabeceoPrueba hunde = manejando();
        for (int i = 1; i <= 60; i++) {
            hunde.mover(i * 0.5, 5_000);
        }
        hunde.espera("Se hunde de a poco en el asiento", false);
        manejando().mover(10, 60_000).mover(50, 2_000).espera("Se hundió y después cabecea", true);
        CabeceoPrueba movida = manejando().mover(20, 30_000);
        movida.alarma = -1;
        movida.mover(20, 60_000).espera("Movieron la tablet: se readapta", false);
        System.out.println(fallas == 0 ? "Todo bien" : "Fallaron " + fallas);
        System.exit(fallas == 0 ? 0 : 1);
    }
}
