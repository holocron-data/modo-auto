package ar.corsa.modoauto;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** A qué usuario de la tablet hay que pasar según la cuenta elegida. */
public class UsuariosPrueba {
    private static final String PROPIO = "Usted (%s)";
    private static final List<String> LISTA = Arrays.asList("Usuarios", "Activado", "Usuarios y perfiles",
            "Usted (Martín Ezequiel Paz)", "Ana Gómez", "Administrador", "Añadir usuario");

    public static void main(String[] nada) {
        ver("la cuenta del otro usuario", "anabelgomez@example.com", LISTA, "Ana Gómez");
        ver("solo con el nombre", "ana.1990@example.com", LISTA, "Ana Gómez");
        ver("la de quien la está usando, con acento", "1martinp@example.com", LISTA, null);
        ver("una que no es de nadie", "taller@example.com", LISTA, null);
        ver("la misma familia: gana el nombre", "martinpaz@example.com",
                Arrays.asList("Usted (Martín Paz)", "Julia Paz"), null);
        ver("la misma familia, el otro", "juliapaz@example.com",
                Arrays.asList("Usted (Martín Paz)", "Julia Paz"), "Julia Paz");
        ver("si empatan, se queda", "paz@example.com", Arrays.asList("Julia Paz", "Usted (Martín Paz)"), null);
        ver("un solo usuario", "anagomez@example.com", Arrays.asList("Usuarios", "Usted (Martín Paz)"), null);
        ver("el servidor del mail no cuenta", "taller@anagomez.com", LISTA, null);
    }

    private static void ver(String que, String mail, List<String> lista, String esperado) {
        String salio = Usuarios.deQuien(mail, lista, PROPIO);
        if (!Objects.equals(salio, esperado)) {
            throw new AssertionError(que + ": salió " + salio);
        }
        System.out.println("bien: " + que);
    }
}
