package ar.corsa.modoauto;

/** El auto lleva tres minutos quieto: ¿se pregunta si está estacionando? */
public class AsientoPrueba {
    private static int fallas;
    private final Asiento asiento = new Asiento();
    private long ahora = 1_000;
    private long pregunto = -1;

    private AsientoPrueba() {
        asiento.empezar(ahora);
    }

    private AsientoPrueba pasar(boolean cara, int segundos) {
        for (int i = 0; i < segundos; i++) {
            ahora += 1_000;
            if (cara) {
                asiento.hayCara(ahora);
            }
            if (pregunto < 0 && asiento.preguntar(ahora)) {
                pregunto = ahora;
            }
        }
        return this;
    }

    private void espera(String que, boolean pregunta) {
        boolean bien = (pregunto >= 0) == pregunta;
        fallas += bien ? 0 : 1;
        System.out.println((bien ? "bien   " : "FALLA  ") + que + (pregunta ? " -> pregunta" : " -> no pregunta"));
    }

    public static void main(String[] nada) {
        new AsientoPrueba().pasar(true, 1_200).espera("Veinte minutos de embotellamiento", false);
        new AsientoPrueba().pasar(true, 60).pasar(false, 5).pasar(true, 60).espera("Mira por la ventanilla", false);
        new AsientoPrueba().pasar(true, 60).pasar(false, 10).espera("Se baja del auto", true);
        new AsientoPrueba().pasar(false, 10).espera("De noche no ve a nadie", true);
        AsientoPrueba arranco = new AsientoPrueba().pasar(true, 5);
        arranco.asiento.terminar();
        arranco.pasar(false, 60).espera("El auto volvió a andar", false);
        System.exit(fallas == 0 ? 0 : 1);
    }
}
