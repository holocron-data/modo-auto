package ar.corsa.modoauto;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/**
 * La barra fija de la izquierda: hora, clima, tiempo de viaje, localidad y velocímetro. Lo demás lo agrega el inicio.
 * Las apps se abren en una ventana que ocupa el resto de la pantalla.
 */
final class Costado extends LinearLayout implements Datos.Oyente {
    static final float ANCHO_DP = 150;
    /** Dónde empieza la app: arriba queda aire para que se vea y se toque su rayita, que es la que la cierra. */
    static final float ARRIBA_DP = 34;
    /** Samsung no deja poner una ventana más arriba: ahí va su rayita. */
    private static final float ARRIBA_MINIMO_DP = 24;
    /** Aire abajo y a la derecha, para que se vea entero el marco de la app. */
    private static final float MARGEN_DP = 10;
    /** ActivityOptions no tiene un método público para pedir una ventana libre: se le pasa el dato a mano. */
    private static final String MODO = "android.activity.windowingMode";
    private static final int VENTANA_LIBRE = 5;

    private final ImageView iconoClima;
    private final TextView temperatura;
    private final TextView viaje;
    private final TextView localidad;

    Costado(Context contexto, Estilo estilo) {
        super(contexto);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);

        TextClock hora = new TextClock(contexto);
        hora.setFormat24Hour("HH:mm");
        hora.setFormat12Hour("HH:mm");
        hora.setTextSize(34);
        hora.setTypeface(Estilo.MEDIA);
        hora.setTextColor(estilo.tinta);
        hora.setFontFeatureSettings("tnum");
        hora.setIncludeFontPadding(false);
        hora.setGravity(Gravity.CENTER);
        addView(hora);

        LinearLayout clima = estilo.caja(HORIZONTAL, Gravity.CENTER);
        iconoClima = estilo.icono(R.drawable.ic_nube, estilo.tenue);
        clima.addView(iconoClima, new LayoutParams(estilo.dp(18), estilo.dp(18)));
        temperatura = estilo.texto("", 16, estilo.tinta, Estilo.MEDIA);
        temperatura.setPadding(estilo.dp(4), 0, estilo.dp(10), 0);
        clima.addView(temperatura);
        viaje = estilo.texto("", 16, estilo.tenue, Estilo.MEDIA);
        clima.addView(viaje);
        addView(clima, new LayoutParams(-2, estilo.dp(26)));

        localidad = estilo.texto("", 14, estilo.tenue, Estilo.MEDIA);
        localidad.setMaxWidth(estilo.dp(ANCHO_DP - 20));
        localidad.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(localidad, new LayoutParams(-2, estilo.dp(20)));

        addView(new Velocimetro(contexto, estilo), new LayoutParams(estilo.dp(122), estilo.dp(122)));
    }

    /** Cómo abrir una app para que ocupe lo que deja la barra. Null: esta tablet solo las abre en pantalla completa. */
    static Bundle alLado(Context contexto) {
        return ventana(contexto, ANCHO_DP, ARRIBA_DP, MARGEN_DP);
    }

    /** Encima de todo, barra incluida. */
    static Bundle completa(Context contexto) {
        return ventana(contexto, 0, ARRIBA_MINIMO_DP, 0);
    }

    @SuppressWarnings("deprecation") // getDefaultDisplay: el reemplazo pide Android 11.
    private static Bundle ventana(Context contexto, float izquierda, float arriba, float aire) {
        if (!contexto.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) {
            return null;
        }
        Point pantalla = new Point();
        ((WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(pantalla);
        int ancho = Math.max(pantalla.x, pantalla.y); // El inicio es siempre horizontal.
        int alto = Math.min(pantalla.x, pantalla.y);
        float densidad = contexto.getResources().getDisplayMetrics().density;
        int margen = Math.round(aire * densidad);
        Bundle opciones = ActivityOptions.makeBasic()
                .setLaunchBounds(new Rect(Math.round(izquierda * densidad), Math.round(arriba * densidad), ancho - margen, alto - margen))
                .toBundle();
        opciones.putInt(MODO, VENTANA_LIBRE);
        return opciones;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Datos.UNICO.escuchar(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        Datos.UNICO.dejar(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void cambiaron() {
        Datos datos = Datos.UNICO;
        int siHay = datos.temperatura != null ? View.VISIBLE : View.GONE;
        iconoClima.setVisibility(siHay);
        temperatura.setVisibility(siHay);
        if (datos.temperatura != null) {
            iconoClima.setImageResource(datos.iconoClima);
            temperatura.setText(datos.temperatura + "°");
        }
        viaje.setText(datos.textoTiempo());
        localidad.setText(datos.localidad);
    }
}
