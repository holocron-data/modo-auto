package ar.corsa.modoauto;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Los accesos a los ajustes: la cuenta de quien maneja, claro u oscuro, los de la tablet y la actualización de las apps. */
public class Configuracion extends Activity {
    static Configuracion abierta;

    private Estilo estilo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        abierta = this;
        boolean oscuro = Estilo.esOscuro(this);
        estilo = new Estilo(this, oscuro);
        LinearLayout todo = estilo.caja(LinearLayout.VERTICAL, Gravity.CENTER);
        todo.setBackgroundColor(estilo.fondo);
        int margen = estilo.dp(28);
        todo.setPadding(margen, margen, margen, margen);

        List<View> accesos = new ArrayList<>();
        if (!Settings.canDrawOverlays(this)) {
            sumar(accesos, R.drawable.ic_candado, "Permitir que se abra sola", v -> abrir(new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        }
        if (!Cerrador.puede()) {
            sumar(accesos, R.drawable.ic_candado, "Permitir cerrar apps", v -> abrir(new Intent(
                    Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        }
        sumar(accesos, R.drawable.ic_volante, "Cambiar de cuenta", v -> {
            Cuenta.preguntar(this);
            finish();
        });
        // Android no deja que una app borre una cuenta: se elige en la pantalla de la tablet, que pide confirmar.
        sumar(accesos, R.drawable.ic_borrar, "Eliminar cuenta", v -> abrir(new Intent(Settings.ACTION_SYNC_SETTINGS)
                .putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[] {Estacionado.GOOGLE})));
        // Cada usuario de la tablet tiene su Waze, su Maps y su Spotify. Solo Android puede pasar de uno a otro.
        if (UserManager.supportsMultipleUsers()) {
            sumar(accesos, R.drawable.ic_usuarios, "Cambiar de usuario",
                    v -> abrir(new Intent("android.settings.USER_SETTINGS")));
        }
        // Samsung no deja que una app cambie el modo: se elige arriba de todo en esa pantalla y Modo auto lo sigue.
        sumar(accesos, oscuro ? R.drawable.ic_sol : R.drawable.ic_luna, oscuro ? "Pasar a claro" : "Pasar a oscuro",
                v -> abrir(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        sumar(accesos, R.drawable.ic_ajustes, "Ajustes de la tablet", v -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        sumar(accesos, R.drawable.ic_actualizar, "Actualizar apps",
                v -> abrir(getPackageManager().getLaunchIntentForPackage("com.android.vending")));
        int porFila = (accesos.size() + 1) / 2;
        for (int i = 0; i < accesos.size(); i += porFila) {
            LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
            for (View acceso : accesos.subList(i, Math.min(i + porFila, accesos.size()))) {
                LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(0, -1, 1);
                lugar.setMarginStart(fila.getChildCount() > 0 ? estilo.dp(14) : 0);
                fila.addView(acceso, lugar);
            }
            LinearLayout.LayoutParams alto = new LinearLayout.LayoutParams(-1, estilo.dp(200));
            alto.topMargin = i > 0 ? estilo.dp(14) : 0;
            todo.addView(fila, alto);
        }
        setContentView(todo);
    }

    @Override
    protected void onDestroy() {
        if (abierta == this) {
            abierta = null;
        }
        super.onDestroy();
    }

    /** Si el botón Inicio la achica, que no quede de globito. */
    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            finish();
        }
    }

    private void sumar(List<View> accesos, int icono, String nombre, View.OnClickListener alTocar) {
        LinearLayout boton = estilo.boton(icono, nombre, 64, 22, true);
        TextView texto = (TextView) boton.getChildAt(1);
        texto.setSingleLine(false);
        texto.setLines(2); // Todos con dos renglones, para que los dibujos queden a la misma altura.
        texto.setGravity(Gravity.CENTER_HORIZONTAL);
        boton.setPadding(estilo.dp(10), 0, estilo.dp(10), 0);
        boton.setOnClickListener(alTocar);
        accesos.add(boton);
    }

    private void abrir(Intent destino) {
        if (destino != null) {
            // Sin empezar de cero, si ya hay otra pantalla de ajustes abierta Android muestra esa.
            startActivity(destino.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
                    | Intent.FLAG_ACTIVITY_NO_HISTORY), Costado.alLado(this));
            finish();
        }
    }
}
