package ar.corsa.modoauto;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.UserManager;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;

/**
 * «¿Quién maneja?»: el selector de cuentas de Google, al empezar cada viaje o desde la configuración. Muestra las de la
 * tablet, con la última ya marcada, y deja agregar otra. Si la cuenta es de otro usuario de la tablet, pasa a ese. La clave se escribe en la pantalla de Google: Modo auto solo
 * recibe el nombre de la cuenta.
 */
public class Cuenta extends Activity {
    private static final int PEDIDO = 1;
    /** Las cuentas que ya se sabe que no son de otro usuario de la tablet. */
    private static final String ACA = "aca:";

    /** Hasta que se elija una o se cancele, nada la tiene que tapar. */
    static Cuenta abierta;

    /** La de quien maneja, o null si nunca se eligió una. */
    static String elegida(Context contexto) {
        return memoria(contexto).getString("cuenta", null);
    }

    /** Al pasar a otro usuario de la tablet no hace falta preguntar, salvo que tenga varias cuentas y ninguna elegida. */
    static boolean yaSeSabe(Context contexto) {
        String unica = elegida(contexto) == null ? Estacionado.unicaCuenta(contexto) : null;
        if (unica != null) {
            memoria(contexto).edit().putString("cuenta", unica).apply();
        }
        return elegida(contexto) != null;
    }

    /** En una ventana encima de todo, barra incluida. Si ya está abierta, la trae adelante. */
    static void preguntar(Context contexto) {
        contexto.startActivity(new Intent(contexto, Cuenta.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Costado.completa(contexto));
    }

    @Override
    @SuppressWarnings("deprecation") // startActivityForResult: el reemplazo es de una biblioteca que no se usa.
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        abierta = this;
        // La letra del selector es chica para el auto: la pregunta va también en grande, detrás.
        Estilo estilo = new Estilo(this, Estilo.esOscuro(this));
        TextView pregunta = estilo.texto("¿Quién maneja?", 44, estilo.tinta, Estilo.MEDIA);
        pregunta.setGravity(Gravity.CENTER_HORIZONTAL);
        pregunta.setPadding(0, estilo.dp(48), 0, 0);
        pregunta.setBackgroundColor(estilo.fondo);
        setContentView(pregunta);
        if (estado == null) {
            String ultima = elegida(this);
            startActivityForResult(AccountManager.newChooseAccountIntent(
                    ultima == null ? null : new Account(ultima, Estacionado.GOOGLE), null,
                    new String[] {Estacionado.GOOGLE}, "¿Quién maneja?", null, null, null), PEDIDO);
        }
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent datos) {
        super.onActivityResult(pedido, resultado, datos);
        abierta = null;
        String mail = resultado == RESULT_OK && datos != null
                ? datos.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) : null;
        // Si la cierra sin elegir, el viaje empieza igual con la última.
        if (mail == null || !puedeSerDeOtro(mail)) {
            seguirAca(mail);
            return;
        }
        Cerrador.taparConCargando();
        startActivity(new Intent("android.settings.USER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY), Costado.alLado(this));
        Cerrador.pasarAlDe(mail, pase -> {
            Log.i("ModoAuto", "Usuario de la cuenta elegida: " + pase);
            if (pase == Cerrador.Pase.HECHO) {
                if (mail.equals(elegida(this))) {
                    memoria(this).edit().remove("cuenta").apply(); // La que se marca acá es la de este usuario.
                }
                finish();
                return;
            }
            if (pase == Cerrador.Pase.NO_TIENE) {
                memoria(this).edit().putBoolean(ACA + mail, true).apply();
            }
            seguirAca(mail);
        });
    }

    /** Cada usuario de la tablet tiene su Waze, su Maps y su Spotify. Desde la configuración se vuelve a mirar siempre. */
    private boolean puedeSerDeOtro(String mail) {
        return Cerrador.puede() && UserManager.supportsMultipleUsers()
                && (!Vigia.faltaConductor || !memoria(this).getBoolean(ACA + mail, false));
    }

    private void seguirAca(String mail) {
        Cargando.terminar();
        if (mail != null) {
            memoria(this).edit().putString("cuenta", mail).apply();
        }
        if (Vigia.faltaConductor) { // Si no, la cambiaron desde la configuración: el viaje sigue igual.
            Vigia.empezoElViaje();
            Datos.UNICO.contarDesdeAhora();
        }
        startActivity(Inicio.pedido(this));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (abierta == this) {
            abierta = null;
        }
        super.onDestroy();
    }

    private static SharedPreferences memoria(Context contexto) {
        return contexto.getSharedPreferences("conductor", Context.MODE_PRIVATE);
    }
}
