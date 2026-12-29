package ar.corsa.modoauto;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «¿Quién maneja?» encima de las apps que hayan quedado abiertas: ellas tapan al inicio, que hace la misma pregunta. */
public class Quien extends Activity {
    static View pregunta(Context contexto, Estilo estilo, Runnable alElegir) {
        LinearLayout todo = estilo.caja(LinearLayout.VERTICAL, Gravity.CENTER);
        int margen = estilo.dp(18);
        todo.setPadding(margen, margen / 2, margen, margen);
        todo.setBackgroundColor(estilo.fondo);
        TextView pregunta = estilo.texto("¿Quién maneja?", 44, estilo.tinta, Estilo.MEDIA);
        pregunta.setGravity(Gravity.CENTER);
        todo.addView(pregunta, new LinearLayout.LayoutParams(-1, estilo.dp(140)));
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
        for (Conductor quien : Conductor.values()) {
            View boton = estilo.boton(R.drawable.ic_volante, quien.nombre(contexto), 120, 44, true);
            boton.setOnClickListener(v -> {
                quien.elegir(contexto);
                Vigia.faltaConductor = false;
                Vigia.revisar();
                Datos.UNICO.contarDesdeAhora();
                alElegir.run();
            });
            LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(0, -1, 1);
            lugar.setMarginStart(fila.getChildCount() > 0 ? estilo.dp(14) : 0);
            fila.addView(boton, lugar);
        }
        todo.addView(fila, new LinearLayout.LayoutParams(-1, 0, 1));
        return todo;
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        setContentView(pregunta(this, new Estilo(this, Estilo.esOscuro(this)), () -> {
            startActivity(Inicio.pedido(this));
            finish();
        }));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!Vigia.faltaConductor) {
            finish(); // Ya contestaron en el inicio, con la tablet bloqueada.
        }
    }

    /** Si el botón Inicio la achica, que no quede de globito. */
    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            finish();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
    }
}
