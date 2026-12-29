package ar.corsa.modoauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** Hora, clima y localidad; en la cápsula flotante, también tiempo de viaje, carita, internet, batería y estacionar. */
final class Barra extends LinearLayout implements Datos.Oyente {
    private final ImageView iconoClima;
    private final TextView temperatura;
    private final TextView localidad;
    private final TextView viaje;
    private final ImageView internet;
    private final ImageView pila;
    private final TextView carga;
    private final Estilo estilo;
    private final boolean flotante;

    private final BroadcastReceiver bateria = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent aviso) {
            boolean enchufada = aviso.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            int color = enchufada ? estilo.tenue : Estilo.AVISO;
            pila.setImageResource(enchufada ? R.drawable.ic_bateria_carga : R.drawable.ic_bateria);
            pila.setContentDescription(enchufada ? "Cargando" : "Batería");
            pila.setImageTintList(ColorStateList.valueOf(color));
            carga.setTextColor(color);
            carga.setText(aviso.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) + "%");
        }
    };

    private final ConnectivityManager.NetworkCallback red = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onCapabilitiesChanged(Network cual, NetworkCapabilities puede) {
            boolean hay = puede.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            post(() -> mostrarInternet(hay));
        }

        @Override
        public void onLost(Network cual) {
            post(() -> mostrarInternet(false));
        }
    };

    Barra(Context contexto, Estilo estilo, boolean flotante) {
        super(contexto);
        this.estilo = estilo;
        this.flotante = flotante;
        setGravity(Gravity.CENTER_VERTICAL);
        float letra = flotante ? 18 : 22;

        TextClock hora = new TextClock(contexto);
        hora.setFormat24Hour("HH:mm");
        hora.setFormat12Hour("HH:mm");
        hora.setTextSize(flotante ? 20 : 34);
        hora.setTypeface(Estilo.MEDIA);
        hora.setTextColor(estilo.tinta);
        hora.setFontFeatureSettings("tnum");
        hora.setIncludeFontPadding(false);
        addView(hora);

        iconoClima = estilo.icono(R.drawable.ic_nube, estilo.tenue);
        addView(iconoClima, flotante ? cuadrado(estilo, 16, 22) : cuadrado(estilo, 24, 26));
        temperatura = estilo.texto("", letra, estilo.tinta, Estilo.MEDIA);
        addView(temperatura, separado(estilo, 6));
        localidad = estilo.texto("", letra, estilo.tenue, Estilo.MEDIA);
        localidad.setMaxWidth(estilo.dp(flotante ? 110 : 300));
        localidad.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(localidad, separado(estilo, flotante ? 16 : 24));

        viaje = estilo.texto("", letra, estilo.tenue, Estilo.MEDIA);
        if (flotante) {
            addView(viaje, separado(estilo, 16));
        }

        internet = estilo.icono(R.drawable.ic_internet, estilo.tenue);
        pila = estilo.icono(R.drawable.ic_bateria, estilo.tenue);
        carga = estilo.texto("", letra, estilo.tenue, Estilo.MEDIA);
        if (flotante) {
            addView(new Carita(contexto, estilo), cuadrado(estilo, 16, 21));
            addView(internet, cuadrado(estilo, 14, 21));
            addView(pila, cuadrado(estilo, 14, 23));
            addView(carga, separado(estilo, 6));
            addView(botonEstacionar(), cuadrado(estilo, 14, 40));
        }
    }

    private View botonEstacionar() {
        ImageView boton = estilo.icono(R.drawable.ic_estacionar, estilo.tinta);
        int aire = estilo.dp(9);
        boton.setPadding(aire, aire, aire, aire);
        boton.setBackground(estilo.tarjeta(estilo.borde, 20));
        boton.setContentDescription("Estacionar");
        boton.setOnClickListener(v -> Pregunta.abrir(getContext(), false));
        return boton;
    }

    private static LayoutParams separado(Estilo estilo, float izquierda) {
        LayoutParams lugar = new LayoutParams(-2, -2);
        lugar.setMarginStart(estilo.dp(izquierda));
        return lugar;
    }

    private static LayoutParams cuadrado(Estilo estilo, float izquierda, float lado) {
        LayoutParams lugar = separado(estilo, izquierda);
        lugar.width = lugar.height = estilo.dp(lado);
        return lugar;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Datos.UNICO.escuchar(this);
        if (flotante) {
            getContext().registerReceiver(bateria, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            mostrarInternet(conexion().getActiveNetwork() != null);
            conexion().registerDefaultNetworkCallback(red);
        }
    }

    private ConnectivityManager conexion() {
        return (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    private void mostrarInternet(boolean hay) {
        internet.setImageTintList(ColorStateList.valueOf(hay ? estilo.tenue : Estilo.AVISO));
        internet.setContentDescription(hay ? "Con internet" : "Sin internet");
    }

    @Override
    protected void onDetachedFromWindow() {
        Datos.UNICO.dejar(this);
        if (flotante) {
            getContext().unregisterReceiver(bateria);
            conexion().unregisterNetworkCallback(red);
        }
        super.onDetachedFromWindow();
    }

    @Override
    public void cambiaron() {
        Datos datos = Datos.UNICO;
        boolean hayClima = datos.temperatura != null;
        iconoClima.setVisibility(hayClima ? View.VISIBLE : View.GONE);
        temperatura.setVisibility(hayClima ? View.VISIBLE : View.GONE);
        if (hayClima) {
            iconoClima.setImageResource(datos.iconoClima);
            temperatura.setText(datos.temperatura + "°");
        }
        localidad.setText(datos.localidad);
        localidad.setVisibility(datos.localidad.isEmpty() ? View.GONE : View.VISIBLE);
        viaje.setText(datos.textoTiempo());
    }
}
