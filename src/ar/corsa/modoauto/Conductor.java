package ar.corsa.modoauto;

import android.content.Context;
import android.content.SharedPreferences;

/** Quién maneja. Se elige al empezar cada viaje. Los nombres y el mail están en res/values/personal.xml. */
enum Conductor {
    /** La cuenta de Google de la tablet: el evento ya es suyo, no hace falta invitarlo. */
    UNO(R.string.conductor_uno, 0),
    DOS(R.string.conductor_dos, R.string.mail_dos);

    private final int nombre;
    private final int mail;

    Conductor(int nombre, int mail) {
        this.nombre = nombre;
        this.mail = mail;
    }

    String nombre(Context contexto) {
        return contexto.getString(nombre);
    }

    /** A quién invitar, o null. */
    String mail(Context contexto) {
        return mail == 0 ? null : contexto.getString(mail);
    }

    static Conductor actual(Context contexto) {
        return valueOf(memoria(contexto).getString("cual", UNO.name()));
    }

    void elegir(Context contexto) {
        memoria(contexto).edit().putString("cual", name()).apply();
    }

    private static SharedPreferences memoria(Context contexto) {
        return contexto.getSharedPreferences("conductor", Context.MODE_PRIVATE);
    }
}
