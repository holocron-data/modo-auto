package ar.corsa.modoauto;

import android.app.Notification;
import android.app.PendingIntent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Toca «Apagar» en el aviso fijo de Waze: con una ruta en marcha no hay otra forma de cerrarlo desde una app.
 * El permiso deja leer todos los avisos, pero acá solo se piden los de Waze, y solo al cerrar todo.
 */
public class Avisos extends NotificationListenerService {
    private static Avisos conectado;

    static void apagarWaze() {
        if (conectado == null) {
            return; // Falta el permiso «Acceso a notificaciones».
        }
        for (StatusBarNotification aviso : conectado.getActiveNotifications()) {
            boolean esElFijo = Inicio.WAZE.equals(aviso.getPackageName())
                    && (aviso.getNotification().flags & Notification.FLAG_FOREGROUND_SERVICE) != 0;
            Notification.Action[] botones = aviso.getNotification().actions;
            if (esElFijo && botones != null && botones.length == 1) {
                try {
                    botones[0].actionIntent.send();
                } catch (PendingIntent.CanceledException yaCerro) {
                    // Waze se cerró en el medio: era lo que se buscaba.
                }
            }
        }
    }

    @Override
    public void onListenerConnected() {
        conectado = this;
    }

    @Override
    public void onListenerDisconnected() {
        conectado = null;
    }
}
