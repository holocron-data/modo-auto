package ar.corsa.modoauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Deja la vigilancia del enchufe andando después de reiniciar la tablet. */
public class AlPrender extends BroadcastReceiver {
    @Override
    public void onReceive(Context contexto, Intent aviso) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(aviso.getAction())) {
            Vigia.arrancar(contexto);
        }
    }
}
