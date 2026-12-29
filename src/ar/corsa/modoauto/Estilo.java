package ar.corsa.modoauto;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colores y piezas de la interfaz, en versión oscura o clara según el modo de la tablet. */
final class Estilo {
    static final Typeface MEDIA = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final int AVISO = Color.parseColor("#FFB454");
    static final int VERDE = Color.parseColor("#4CD07D");
    static final int ROJO = Color.parseColor("#FF5A52");

    final int fondo;
    final int superficie;
    final int borde;
    final int tinta;
    final int tenue;
    final int acento;
    private final Context contexto;

    Estilo(Context contexto, boolean oscuro) {
        this.contexto = contexto;
        fondo = Color.parseColor(oscuro ? "#08090B" : "#E9EBEE");
        superficie = Color.parseColor(oscuro ? "#15171B" : "#FFFFFF");
        borde = Color.parseColor(oscuro ? "#24272D" : "#D5D9DF");
        tinta = Color.parseColor(oscuro ? "#F4F5F7" : "#111317");
        tenue = Color.parseColor(oscuro ? "#8D939D" : "#5B616B");
        acento = Color.parseColor(oscuro ? "#4F8DFF" : "#1F66E5");
    }

    /** Si la tablet está en modo oscuro. */
    static boolean esOscuro(Context contexto) {
        return (contexto.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    int dp(float valor) {
        return Math.round(valor * contexto.getResources().getDisplayMetrics().density);
    }

    TextView texto(String contenido, float tamano, int color, Typeface letra) {
        TextView vista = new TextView(contexto);
        vista.setText(contenido);
        vista.setTextSize(tamano);
        vista.setTextColor(color);
        vista.setTypeface(letra);
        vista.setFontFeatureSettings("tnum"); // Números de ancho fijo: la velocidad no baila.
        vista.setIncludeFontPadding(false);
        vista.setSingleLine(true);
        return vista;
    }

    ImageView icono(int recurso, int color) {
        ImageView vista = new ImageView(contexto);
        vista.setImageResource(recurso);
        vista.setImageTintList(ColorStateList.valueOf(color));
        return vista;
    }

    RippleDrawable tarjeta(int relleno, float radio) {
        GradientDrawable forma = new GradientDrawable();
        forma.setColor(relleno);
        forma.setCornerRadius(dp(radio));
        forma.setStroke(dp(1), relleno == superficie ? borde : relleno);
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#33888888")), forma, null);
    }

    LinearLayout caja(int orientacion, int gravedad) {
        LinearLayout caja = new LinearLayout(contexto);
        caja.setOrientation(orientacion);
        caja.setGravity(gravedad);
        return caja;
    }

    /** Botón con ícono y el nombre debajo o al lado. */
    LinearLayout boton(int icono, String nombre, float ladoIcono, float letra, boolean apilado) {
        LinearLayout boton = caja(apilado ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL, Gravity.CENTER);
        boton.setBackground(tarjeta(superficie, 26));
        boton.setContentDescription(nombre);
        boton.addView(icono(icono, tinta), new LinearLayout.LayoutParams(dp(ladoIcono), dp(ladoIcono)));
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(-2, -2);
        lugar.setMargins(apilado ? 0 : dp(14), apilado ? dp(20) : 0, 0, 0);
        boton.addView(texto(nombre, letra, tinta, MEDIA), lugar);
        return boton;
    }

    /** Botón de una pregunta: «No», «Sí», «Cerrar». */
    TextView opcion(String nombre, int color, Runnable alTocar) {
        TextView boton = texto(nombre, 22, tinta, MEDIA);
        boton.setGravity(Gravity.CENTER);
        boton.setMinWidth(dp(104));
        boton.setPadding(dp(24), 0, dp(24), 0);
        boton.setBackground(tarjeta(color, 20));
        boton.setOnClickListener(v -> alTocar.run());
        return boton;
    }

    LinearLayout.LayoutParams lugarDeOpcion(float izquierda) {
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(-2, dp(64));
        lugar.setMarginStart(dp(izquierda));
        return lugar;
    }
}
