package ar.corsa.modoauto;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * De qué usuario de la tablet es una cuenta de Google. Android no se lo dice a una app: se compara el nombre de cada
 * usuario con el mail. «Ana Paz» es la de anapaz@ y también la de ana.p@.
 */
final class Usuarios {
    /** Con menos letras, una palabra aparece en cualquier mail. */
    private static final int LETRAS = 3;

    private Usuarios() {
    }

    /**
     * El nombre del otro usuario al que hay que pasar, o null si la cuenta es de este o de ninguno.
     *
     * @param textos lo que muestra la lista de usuarios de la tablet
     * @param propio cómo muestra al que se está usando, por ejemplo «Usted (%s)»
     */
    static String deQuien(String mail, List<String> textos, String propio) {
        String cuenta = simple(mail.split("@")[0]);
        String mejor = null;
        int puntos = 0;
        for (String texto : textos) {
            int suyos = parecido(cuenta, texto);
            boolean esEste = esPropio(texto, propio);
            if (suyos > puntos || suyos == puntos && suyos > 0 && esEste) { // Si empatan, no se cambia de usuario.
                puntos = suyos;
                mejor = esEste ? null : texto;
            }
        }
        return mejor;
    }

    static boolean esPropio(String texto, String propio) {
        int nombre = propio.indexOf("%");
        String antes = propio.substring(0, nombre);
        return !antes.isEmpty() && texto.startsWith(antes);
    }

    private static int parecido(String cuenta, String nombre) {
        int letras = 0;
        for (String palabra : nombre.split("[^\\p{L}]+")) {
            String corta = simple(palabra);
            if (corta.length() >= LETRAS && cuenta.contains(corta)) {
                letras += corta.length();
            }
        }
        return letras;
    }

    private static String simple(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }
}
