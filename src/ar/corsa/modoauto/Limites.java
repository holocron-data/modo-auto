package ar.corsa.modoauto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** Límites de velocidad de OpenStreetMap, guardados en la app: no necesita internet. Ver limites/bajar.py. */
final class Limites {
    private static final int ENCABEZADO = 32;
    private static final int TRAMO = 9;
    private static final double METROS_POR_GRADO = 111_320;
    /** Error habitual del GPS más medio ancho de avenida. */
    private static final double LEJOS_M = 30;

    private final ByteBuffer datos;
    private final double sur;
    private final double oeste;
    private final double celda;
    private final int filas;
    private final int columnas;
    private final int tramos;

    Limites(InputStream entrada) throws IOException {
        ByteArrayOutputStream todo = new ByteArrayOutputStream(Math.max(1024, entrada.available()));
        byte[] bloque = new byte[1 << 16];
        for (int leidos = entrada.read(bloque); leidos >= 0; leidos = entrada.read(bloque)) {
            todo.write(bloque, 0, leidos);
        }
        datos = ByteBuffer.wrap(todo.toByteArray());
        sur = datos.getDouble();
        oeste = datos.getDouble();
        celda = datos.getDouble();
        filas = datos.getInt();
        columnas = datos.getInt();
        tramos = ENCABEZADO + 4 * (filas * columnas + 1);
    }

    /** Límite en km/h de la calle más cercana que va en el mismo rumbo; 0 si no se sabe. */
    int en(double latitud, double longitud, double rumbo) {
        int fila = (int) Math.floor((latitud - sur) / celda);
        int columna = (int) Math.floor((longitud - oeste) / celda);
        double achique = Math.cos(Math.toRadians(latitud));
        double mejor = LEJOS_M;
        int limite = 0;
        for (int f = Math.max(0, fila - 1); f <= Math.min(filas - 1, fila + 1); f++) {
            for (int c = Math.max(0, columna - 1); c <= Math.min(columnas - 1, columna + 1); c++) {
                int cual = ENCABEZADO + 4 * (f * columnas + c);
                double y = (latitud - sur - f * celda) * METROS_POR_GRADO;
                double x = (longitud - oeste - c * celda) * METROS_POR_GRADO * achique;
                for (int t = datos.getInt(cual); t < datos.getInt(cual + 4); t++) {
                    int lugar = tramos + t * TRAMO;
                    double metros = METROS_POR_GRADO / 1e5;
                    double puntaje = puntaje(y, x, rumbo,
                            datos.getShort(lugar) * metros, datos.getShort(lugar + 2) * metros * achique,
                            datos.getShort(lugar + 4) * metros, datos.getShort(lugar + 6) * metros * achique);
                    if (puntaje < mejor) {
                        mejor = puntaje;
                        limite = datos.get(lugar + 8) & 0xFF;
                    }
                }
            }
        }
        return limite;
    }

    /** Metros hasta el tramo, más un castigo si va para otro lado: así una calle que cruza no confunde. */
    private static double puntaje(double y, double x, double rumbo, double y1, double x1, double y2, double x2) {
        double dy = y2 - y1;
        double dx = x2 - x1;
        double largo2 = dy * dy + dx * dx;
        double avance = largo2 == 0 ? 0 : Math.max(0, Math.min(1, ((y - y1) * dy + (x - x1) * dx) / largo2));
        double distancia = Math.hypot(y - y1 - avance * dy, x - x1 - avance * dx);
        double angulo = Math.abs(Math.toDegrees(Math.atan2(dx, dy)) - rumbo) % 180;
        return distancia + Math.min(angulo, 180 - angulo) * 0.7;
    }
}
