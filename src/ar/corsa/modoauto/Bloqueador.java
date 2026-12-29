package ar.corsa.modoauto;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** El permiso para bloquear la tablet. No permite nada más: ver res/xml/bloqueador.xml. */
public class Bloqueador extends DeviceAdminReceiver {
    static boolean conPermiso(Context contexto) {
        return politicas(contexto).isAdminActive(new ComponentName(contexto, Bloqueador.class));
    }

    static Intent pedido(Context contexto) {
        return new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(contexto, Bloqueador.class))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Para bloquear la tablet al estacionar.");
    }

    /** Sin el permiso no hace nada: la pantalla se apaga sola al rato. */
    static void bloquear(Context contexto) {
        if (conPermiso(contexto)) {
            politicas(contexto).lockNow();
        }
    }

    private static DevicePolicyManager politicas(Context contexto) {
        return (DevicePolicyManager) contexto.getSystemService(Context.DEVICE_POLICY_SERVICE);
    }
}
