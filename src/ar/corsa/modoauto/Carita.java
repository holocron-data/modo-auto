package ar.corsa.modoauto;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.ImageView;

/** Verde: te ubicó. Gris: no te ve. Roja: está sonando la alarma. Tachada: el aviso de sueño está apagado. */
final class Carita extends ImageView {
    private static final long CADA_MS = 500;

    private final Estilo estilo;
    private final Runnable mirar = this::mirar;

    Carita(Context contexto, Estilo estilo) {
        super(contexto);
        this.estilo = estilo;
        setScaleType(ScaleType.FIT_CENTER);
    }

    void mirar() {
        removeCallbacks(mirar);
        Sueno.Gesto gesto = Sueno.gesto(getContext());
        setImageResource(gesto == Sueno.Gesto.APAGADO ? R.drawable.ic_cara_no : R.drawable.ic_cara);
        setImageTintList(ColorStateList.valueOf(gesto == Sueno.Gesto.TE_VE ? Estilo.VERDE
                : gesto == Sueno.Gesto.DORMIDO ? Estilo.ROJO : estilo.tenue));
        setContentDescription(gesto.texto);
        postDelayed(mirar, CADA_MS);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mirar();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(mirar);
        super.onDetachedFromWindow();
    }
}
