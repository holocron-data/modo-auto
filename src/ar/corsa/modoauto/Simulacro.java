package ar.corsa.modoauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;

/**
 * Pruebas por cable, sin salir a la calle: le da a la app un punto como si viniera del GPS. No cambia la
 * ubicación de la tablet. Solo lo puede usar adb (pide el permiso DUMP). Ver «Probar sin salir» en README.md.
 */
public class Simulacro extends BroadcastReceiver {
    @Override
    public void onReceive(Context contexto, Intent pedido) {
        if (pedido.getBooleanExtra("cargando", false)) {
            Cargando.mostrar(contexto, 0);
            return;
        }
        if (!Datos.UNICO.enMarcha()) {
            return;
        }
        if (pedido.getBooleanExtra("sueno", false)) {
            Sueno.mostrar();
            return;
        }
        Location punto = new Location(LocationManager.GPS_PROVIDER);
        punto.setLatitude(Double.parseDouble(pedido.getStringExtra("lat")));
        punto.setLongitude(Double.parseDouble(pedido.getStringExtra("lon")));
        punto.setSpeed(pedido.getIntExtra("kmh", 0) / 3.6f);
        punto.setBearing(pedido.getIntExtra("rumbo", 0));
        Datos.UNICO.onLocationChanged(punto);
    }
}
