package ar.corsa.modoauto;

/** Cuántas veces suena el «pip pip» en cada recorrido, con una lectura por segundo. */
public class ExcesoPrueba {
    private static int fallas;

    private static void espera(String que, int veces, int limite, int... velocidades) {
        Exceso exceso = new Exceso();
        int sono = 0;
        for (int i = 0; i < velocidades.length; i++) {
            sono += exceso.anotar(velocidades[i], limite, i * 1_000L) ? 1 : 0;
        }
        fallas += sono == veces ? 0 : 1;
        System.out.println((sono == veces ? "bien   " : "FALLA  ") + que + " -> suena " + sono);
    }

    public static void main(String[] nada) {
        espera("Dentro del límite", 0, 60, 40, 50, 60, 60, 55);
        espera("Se pasa y sigue pasado", 1, 60, 58, 62, 65, 70, 74, 74, 74, 74, 74, 74, 74, 74, 74, 74);
        espera("Va justo al límite", 1, 60, 60, 61, 60, 59, 61, 60, 61, 59, 61, 60, 61, 60, 61, 60, 61);
        espera("Se pasa, afloja y se pasa de nuevo", 2, 60, 65, 65, 55, 50, 50, 50, 50, 50, 50, 50, 50, 65);
        espera("No se conoce el límite", 0, 0, 90, 100, 120);
        espera("Sin GPS", 0, 60, -1, -1, -1);
        System.exit(fallas == 0 ? 0 : 1);
    }
}
