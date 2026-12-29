package ar.corsa.modoauto;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;

import java.util.HashSet;
import java.util.Set;

/**
 * Qué app está a la vista. Android lo cuenta solo con el permiso «Acceso a datos de uso»; sin él nunca se sabe.
 * Lo que lee no se guarda ni sale de la tablet.
 */
final class Adelante {
    private static final long PRIMERA_VEZ_MS = 24 * 60 * 60_000;
    /** Se vuelve a leer un poco de lo anterior: Android puede anotar un cambio con demora. */
    private static final long REPASO_MS = 3_000;

    private final UsageStatsManager uso;
    /** Pantallas de inicio, Modo auto incluida: «Recientes» es parte de una y no cuenta como cambiar de app. */
    private final Set<String> inicios = new HashSet<>();
    private long desde = System.currentTimeMillis() - PRIMERA_VEZ_MS;
    private String app;

    Adelante(Context contexto) {
        uso = (UsageStatsManager) contexto.getSystemService(Context.USAGE_STATS_SERVICE);
        for (ResolveInfo cual : contexto.getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            inicios.add(cual.activityInfo.packageName);
        }
    }

    /** El paquete de la última app que pasó adelante, sin contar las pantallas de inicio; null si no se sabe. */
    @SuppressWarnings("deprecation") // MOVE_TO_FOREGROUND: el nombre nuevo, con el mismo valor, pide Android 10.
    String app() {
        long ahora = System.currentTimeMillis();
        UsageEvents eventos = uso.queryEvents(desde, ahora);
        String ultima = null;
        UsageEvents.Event evento = new UsageEvents.Event();
        while (eventos != null && eventos.getNextEvent(evento)) {
            if (evento.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                ultima = evento.getPackageName();
            }
        }
        if (ultima != null && !inicios.contains(ultima)) {
            app = ultima;
        }
        desde = ahora - REPASO_MS;
        return app;
    }
}
