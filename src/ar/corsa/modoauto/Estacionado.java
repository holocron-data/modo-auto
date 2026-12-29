package ar.corsa.modoauto;

import android.Manifest;
import android.accounts.Account;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;

import java.util.Locale;
import java.util.TimeZone;

/**
 * Guarda dónde quedó el auto y lo manda al celular como un evento del Calendario de Google, con aviso.
 * Va al calendario de quien maneja; si su cuenta no está en la tablet, se la invita al evento. Al estacionar de nuevo se borra el anterior (siempre uno
 * creado acá), salvo que tuviera invitados: les llegaría un mail de cancelación.
 */
final class Estacionado {
    static final String[] PERMISOS = {
            Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR};
    static final String GOOGLE = "com.google";
    /** Margen para que el evento llegue al celular antes de la hora del aviso. */
    private static final long AVISO_EN_MS = 2 * 60_000;

    private Estacionado() {
    }

    static boolean conPermiso(Context contexto) {
        for (String permiso : PERMISOS) {
            if (contexto.checkSelfPermission(permiso) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    /** La cuenta de Google de este usuario de la tablet, si tiene una sola; si no, null. */
    static String unicaCuenta(Context contexto) {
        if (!conPermiso(contexto)) {
            return null;
        }
        try (Cursor fila = contexto.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                new String[] {CalendarContract.Calendars.ACCOUNT_NAME},
                CalendarContract.Calendars.ACCOUNT_TYPE + "=? AND " + CalendarContract.Calendars.IS_PRIMARY + "=1",
                new String[] {GOOGLE}, null)) {
            return fila != null && fila.getCount() == 1 && fila.moveToFirst() ? fila.getString(0) : null;
        }
    }

    /** Devuelve lo que hay que decirle a quien maneja. */
    static String guardar(Context contexto) {
        Location lugar = Datos.UNICO.ultima;
        if (lugar == null) {
            return "Todavía no hay señal de GPS";
        }
        SharedPreferences memoria = contexto.getSharedPreferences("estacionado", Context.MODE_PRIVATE);
        String punto = String.format(Locale.US, "%.6f,%.6f", lugar.getLatitude(), lugar.getLongitude());
        memoria.edit().putString("punto", punto).putLong("hora", System.currentTimeMillis()).apply();
        if (!conPermiso(contexto)) {
            return "Guardado. Falta el permiso de Calendario para mandarlo al celu";
        }
        return mandar(contexto, memoria, punto)
                ? "Guardado. Te llega al celu"
                : "Guardado, pero no hay una cuenta de Google para mandarlo";
    }

    private static boolean mandar(Context contexto, SharedPreferences memoria, String punto) {
        ContentResolver datos = contexto.getContentResolver();
        String mail = Cuenta.elegida(contexto);
        String[] columnas = {CalendarContract.Calendars._ID, CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.ACCOUNT_TYPE};
        long calendario;
        Account cuenta;
        try (Cursor fila = datos.query(CalendarContract.Calendars.CONTENT_URI, columnas,
                CalendarContract.Calendars.ACCOUNT_TYPE + "=? AND " + CalendarContract.Calendars.IS_PRIMARY + "=1",
                new String[] {GOOGLE}, null)) {
            if (fila == null || !fila.moveToFirst()) {
                return false;
            }
            while (!fila.getString(1).equalsIgnoreCase(mail)) {
                if (!fila.moveToNext()) {
                    fila.moveToFirst();
                    break;
                }
            }
            if (fila.getString(1).equalsIgnoreCase(mail)) {
                mail = null; // Es su propio calendario: no hace falta invitar a nadie.
            }
            calendario = fila.getLong(0);
            cuenta = new Account(fila.getString(1), fila.getString(2));
        }

        long anterior = memoria.getLong("evento", -1);
        if (anterior >= 0) {
            datos.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, anterior), null, null);
        }

        long aviso = System.currentTimeMillis() + AVISO_EN_MS;
        ContentValues evento = new ContentValues();
        evento.put(CalendarContract.Events.CALENDAR_ID, calendario);
        evento.put(CalendarContract.Events.TITLE, "El auto está estacionado acá");
        evento.put(CalendarContract.Events.EVENT_LOCATION, punto);
        evento.put(CalendarContract.Events.DESCRIPTION,
                "https://www.google.com/maps/search/?api=1&query=" + punto);
        evento.put(CalendarContract.Events.DTSTART, aviso);
        evento.put(CalendarContract.Events.DTEND, aviso + 15 * 60_000);
        evento.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
        evento.put(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_FREE);
        evento.put(CalendarContract.Events.HAS_ALARM, mail == null ? 1 : 0);
        evento.put(CalendarContract.Events.HAS_ATTENDEE_DATA, mail == null ? 0 : 1);
        Uri creado = datos.insert(CalendarContract.Events.CONTENT_URI, evento);
        if (creado == null) {
            return false;
        }
        long id = ContentUris.parseId(creado);
        memoria.edit().putLong("evento", mail == null ? id : -1).apply();
        if (mail == null) {
            ponerAviso(datos, id);
        } else {
            invitar(datos, id, mail);
        }

        Bundle ya = new Bundle();
        ya.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true);
        ya.putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true);
        ContentResolver.requestSync(cuenta, CalendarContract.AUTHORITY, ya);
        return true;
    }

    private static void ponerAviso(ContentResolver datos, long id) {
        ContentValues recordatorio = new ContentValues();
        recordatorio.put(CalendarContract.Reminders.EVENT_ID, id);
        recordatorio.put(CalendarContract.Reminders.MINUTES, 0);
        recordatorio.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
        datos.insert(CalendarContract.Reminders.CONTENT_URI, recordatorio);
    }

    private static void invitar(ContentResolver datos, long id, String mail) {
        ContentValues invitado = new ContentValues();
        invitado.put(CalendarContract.Attendees.EVENT_ID, id);
        invitado.put(CalendarContract.Attendees.ATTENDEE_EMAIL, mail);
        invitado.put(CalendarContract.Attendees.ATTENDEE_RELATIONSHIP,
                CalendarContract.Attendees.RELATIONSHIP_ATTENDEE);
        invitado.put(CalendarContract.Attendees.ATTENDEE_TYPE, CalendarContract.Attendees.TYPE_REQUIRED);
        invitado.put(CalendarContract.Attendees.ATTENDEE_STATUS,
                CalendarContract.Attendees.ATTENDEE_STATUS_INVITED);
        datos.insert(CalendarContract.Attendees.CONTENT_URI, invitado);
    }
}
