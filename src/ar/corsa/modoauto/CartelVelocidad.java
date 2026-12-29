package ar.corsa.modoauto;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «Velocidad máxima superada», unos segundos encima de lo que haya. No recibe toques: no estorba en Waze. */
final class CartelVelocidad {
    private static final long DURA_MS = 2_500;

    private final Context contexto;
    private final WindowManager ventanas;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable sacar = this::sacar;
    private LinearLayout cartel;

    CartelVelocidad(Context contexto) {
        this.contexto = contexto;
        ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
    }

    void mostrar(int limite) {
        sacar();
        Estilo estilo = new Estilo(contexto, true);
        cartel = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(estilo.superficie);
        fondo.setCornerRadius(estilo.dp(28));
        fondo.setStroke(estilo.dp(2), Estilo.ROJO);
        cartel.setBackground(fondo);
        cartel.setPadding(estilo.dp(16), estilo.dp(14), estilo.dp(28), estilo.dp(14));

        TextView maxima = estilo.texto(String.valueOf(limite), limite < 100 ? 28 : 22, estilo.tinta, Estilo.MEDIA);
        maxima.setGravity(Gravity.CENTER);
        GradientDrawable aro = new GradientDrawable();
        aro.setShape(GradientDrawable.OVAL);
        aro.setStroke(estilo.dp(5), Estilo.ROJO);
        maxima.setBackground(aro);
        cartel.addView(maxima, new LinearLayout.LayoutParams(estilo.dp(62), estilo.dp(62)));
        TextView texto = estilo.texto("Velocidad máxima superada", 28, estilo.tinta, Estilo.MEDIA);
        texto.setPadding(estilo.dp(18), 0, 0, 0);
        cartel.addView(texto);

        WindowManager.LayoutParams lugar = Flotante.ventana(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        lugar.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lugar.x = estilo.dp(25); // Justo debajo de la cápsula.
        lugar.y = estilo.dp(90);
        lugar.windowAnimations = android.R.style.Animation_Toast;
        ventanas.addView(cartel, lugar);
        reloj.postDelayed(sacar, DURA_MS);
    }

    void sacar() {
        reloj.removeCallbacks(sacar);
        if (cartel != null) {
            ventanas.removeView(cartel);
            cartel = null;
        }
    }
}
