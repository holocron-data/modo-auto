package ar.corsa.modoauto;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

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

        LinearLayout accesos = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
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
        // Samsung no deja que una app cambie el modo: se elige arriba de todo en esa pantalla y Modo auto lo sigue.
        sumar(accesos, oscuro ? R.drawable.ic_sol : R.drawable.ic_luna, oscuro ? "Pasar a claro" : "Pasar a oscuro",
                v -> abrir(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        sumar(accesos, R.drawable.ic_ajustes, "Ajustes de la tablet", v -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        sumar(accesos, R.drawable.ic_actualizar, "Actualizar apps",
                v -> abrir(getPackageManager().getLaunchIntentForPackage("com.android.vending")));
        todo.addView(accesos, new LinearLayout.LayoutParams(-1, estilo.dp(260)));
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

    private void sumar(LinearLayout fila, int icono, String nombre, View.OnClickListener alTocar) {
        LinearLayout boton = estilo.boton(icono, nombre, 64, 22, true);
        TextView texto = (TextView) boton.getChildAt(1);
        texto.setSingleLine(false);
        texto.setLines(2); // Todos con dos renglones, para que los dibujos queden a la misma altura.
        texto.setGravity(Gravity.CENTER_HORIZONTAL);
        boton.setPadding(estilo.dp(10), 0, estilo.dp(10), 0);
        boton.setOnClickListener(alTocar);
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(0, -1, 1);
        lugar.setMarginStart(fila.getChildCount() > 0 ? estilo.dp(14) : 0);
        fila.addView(boton, lugar);
    }

    private void abrir(Intent destino) {
        if (destino != null) {
            startActivity(destino.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY), Costado.alLado(this));
            finish();
        }
    }
}
