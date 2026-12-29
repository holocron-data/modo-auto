package ar.corsa.modoauto;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Pantalla de inicio: la barra fija a la izquierda y las apps en el resto. */
public class Inicio extends Activity {
    static final String WAZE = "com.waze";
    static final String MAPS = "com.google.android.apps.maps";
    static final String SPOTIFY = "com.spotify.music";

    private static final String[] APPS = {WAZE, MAPS, SPOTIFY};
    private static final String[] NOMBRES = {"Waze", "Maps", "Spotify"};
    /** Lo que puede tardar la tablet en achicar las ventanas después de cambiar el color. */
    private static final long ACHICA_MS = 10_000;
    private static final long UN_MES_MS = 30L * 24 * 60 * 60 * 1000;

    private static final int PEDIDO_UBICACION = 2;
    private static final int PEDIDO_CALENDARIO = 3;
    private static final int PEDIDO_CAMARA = 13;

    private final Handler hilo = new Handler(Looper.getMainLooper());
    private LinearLayout raiz;
    private TextView parlante;
    private TextView internet;
    private TextView carga;
    private Estilo estilo;
    private boolean hayInternet;
    private boolean permisosPedidos;
    private boolean oscuro;
    private long achicaHasta;
    private final Runnable reponer = () -> {
        if (hasWindowFocus()) {
            reponerApps();
        }
    };
    /** La app que va al lado de la barra; null si no hay ninguna. */
    static String enPantalla;
    /** Las que quedaron en una ventana, de la más vieja a la última. Se guarda: las ventanas siguen si Modo auto se reinicia. */
    private static final Set<String> ABIERTAS = new LinkedHashSet<>();

    private final BroadcastReceiver bateria = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent aviso) {
            mostrarCarga(aviso);
        }
    };

    private final AudioDeviceCallback salidas = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] agregados) {
            mostrarParlante();
        }

        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] quitados) {
            mostrarParlante();
        }
    };

    private final ConnectivityManager.NetworkCallback red = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onCapabilitiesChanged(Network cual, NetworkCapabilities puede) {
            avisar(puede.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
        }

        @Override
        public void onLost(Network cual) {
            avisar(false);
        }

        private void avisar(boolean hay) {
            hilo.post(() -> {
                hayInternet = hay;
                mostrarInternet();
            });
        }
    };

    /** Igual al del botón Inicio: así hay una sola pantalla de inicio y no dos. */
    static Intent pedido(Context contexto) {
        return new Intent(contexto, Inicio.class).setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @Override
    @SuppressWarnings("deprecation") // Las banderas de ventana cubren desde Android 7.
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        raiz = new LinearLayout(this);
        setContentView(raiz);
        Collections.addAll(ABIERTAS, TextUtils.split(ventanas(this).getString("abiertas", ""), ","));
        Vigia.arrancar(this);
        ponerFondoLiso();
    }

    /** Una vez por arranque y con la tablet desbloqueada: si no, el pedido queda escondido y tapa el inicio. */
    private void pedirPermisos() {
        if (permisosPedidos || bloqueo().isKeyguardLocked()) {
            return;
        }
        permisosPedidos = true;
        if (!Datos.conPermiso(this)) {
            requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, PEDIDO_UBICACION);
        } else if (!Estacionado.conPermiso(this)) {
            requestPermissions(Estacionado.PERMISOS, PEDIDO_CALENDARIO);
        } else if (Sueno.activo(this) && !Ojo.conPermiso(this)) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, PEDIDO_CAMARA);
        } else if (!Bloqueador.conPermiso(this)) {
            startActivity(Bloqueador.pedido(this));
        }
    }

    /** Una sola vez: fondo casi negro en la tablet y en la pantalla de bloqueo. */
    private void ponerFondoLiso() {
        SharedPreferences memoria = getSharedPreferences("fondo", MODE_PRIVATE);
        if (memoria.getBoolean("puesto", false)) {
            return;
        }
        Bitmap liso = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        liso.eraseColor(new Estilo(this, true).fondo);
        try {
            WallpaperManager.getInstance(this).setBitmap(
                    liso, null, false, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
            memoria.edit().putBoolean("puesto", true).apply();
        } catch (IOException falla) {
            Log.w("ModoAuto", "No se pudo cambiar el fondo", falla);
        }
    }

    @Override
    public void onRequestPermissionsResult(int pedido, String[] permisos, int[] respuestas) {
        super.onRequestPermissionsResult(pedido, permisos, respuestas);
        Vigia.inicioVisible(true);
    }

    @Override
    protected void onStart() {
        super.onStart();
        hayInternet = false;
        dibujar();
        Vigia.inicioVisible(true);
        registerReceiver(bateria, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        audio().registerAudioDeviceCallback(salidas, hilo);
        conexion().registerDefaultNetworkCallback(red);
        pedirPermisos();
    }

    /** Android solo deja usar la cámara con otra app adelante si el servicio se pidió con esta pantalla a la vista. */
    @Override
    protected void onResume() {
        super.onResume();
        Vigia.arrancar(this);
    }

    /** Al pasar de claro a oscuro, o al revés, la tablet achica las ventanas igual que el botón Inicio. */
    @Override
    public void onConfigurationChanged(Configuration nueva) {
        super.onConfigurationChanged(nueva);
        boolean cambioElColor = oscuro != Estilo.esOscuro(this);
        dibujar();
        if (cambioElColor) {
            achicaHasta = SystemClock.elapsedRealtime() + ACHICA_MS;
            reponerSiQuedoSolo();
        }
    }

    private void reponerSiQuedoSolo() {
        hilo.removeCallbacks(reponer);
        hilo.postDelayed(reponer, 400);
    }

    /** Se enchufó la tablet con el inicio ya abierto, o tocaron el botón Inicio: la app sigue al lado de la barra. */
    @Override
    protected void onNewIntent(Intent pedido) {
        super.onNewIntent(pedido);
        dibujar();
        reponerApps();
    }

    @Override
    protected void onStop() {
        Vigia.inicioVisible(false);
        unregisterReceiver(bateria);
        audio().unregisterAudioDeviceCallback(salidas);
        conexion().unregisterNetworkCallback(red);
        super.onStop();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onWindowFocusChanged(boolean conFoco) {
        super.onWindowFocusChanged(conFoco);
        if (conFoco) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
            // Recién cambiado el color, pasar al frente quiere decir que la tablet achicó las apps.
            if (SystemClock.elapsedRealtime() < achicaHasta) {
                reponerSiQuedoSolo();
            }
        }
    }

    /** Es la pantalla de inicio: «atrás» no sale a ningún lado. */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
    }

    // --- Pantalla ---

    private void dibujar() {
        oscuro = Estilo.esOscuro(this);
        estilo = new Estilo(this, oscuro);
        raiz.removeAllViews();
        raiz.setBackgroundColor(estilo.fondo);
        View costado = costado(); // Aunque no se vea: ahí se anotan los avisos de batería y red.
        if (Vigia.faltaConductor) {
            raiz.addView(Quien.pregunta(this, estilo, this::empezar), new LinearLayout.LayoutParams(-1, -1));
        } else {
            raiz.addView(costado, new LinearLayout.LayoutParams(estilo.dp(Costado.ANCHO_DP), -1));
            raiz.addView(resto(), new LinearLayout.LayoutParams(0, -1, 1));
        }
        mostrarParlante();
        mostrarInternet();
        mostrarCarga(registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    /** Siempre a la vista: los datos arriba, las apps en el medio y los indicadores abajo. */
    private View costado() {
        Costado costado = new Costado(this, estilo);
        costado.setPadding(estilo.dp(8), estilo.dp(12), estilo.dp(8), estilo.dp(8));
        sumarAlCostado(costado, R.drawable.ic_navegar, "Waze", WAZE, v -> abrirApp(WAZE));
        sumarAlCostado(costado, R.drawable.ic_mapa, "Maps", MAPS, v -> abrirApp(MAPS));
        sumarAlCostado(costado, R.drawable.ic_musica, "Spotify", SPOTIFY, v -> abrirApp(SPOTIFY));
        sumarAlCostado(costado, R.drawable.ic_estacionar, "Estacioné", null, v -> Pregunta.abrir(this, false));

        Carita carita = new Carita(this, estilo);
        int aire = estilo.dp(10);
        carita.setPadding(aire, aire, aire, aire);
        carita.setOnClickListener(v -> { // Con un toque se apaga o se prende el aviso de sueño.
            Sueno.activar(this, !Sueno.activo(this));
            Vigia.revisar();
            carita.mirar();
        });
        parlante = estado(R.drawable.ic_parlante, v -> abrirDePaso(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        internet = estado(R.drawable.ic_internet, v -> elegirWifi());
        carga = estado(R.drawable.ic_bateria, v -> abrirDePaso(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        TextView ajustes = estado(R.drawable.ic_ajustes, v -> abrir(new Intent(this, Configuracion.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)));
        pintar(ajustes, true, "", "Ajustes");
        costado.addView(filaDeEstado(carita, parlante, internet), new LinearLayout.LayoutParams(-1, estilo.dp(44)));
        costado.addView(filaDeEstado(carga, ajustes), new LinearLayout.LayoutParams(-1, estilo.dp(44)));
        return costado;
    }

    private void sumarAlCostado(LinearLayout costado, int icono, String nombre, String app, View.OnClickListener alTocar) {
        boolean elegida = app != null && app.equals(enPantalla);
        ImageView boton = estilo.icono(icono, elegida ? Color.WHITE : estilo.tinta);
        boton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int aire = estilo.dp(11);
        boton.setPadding(aire, aire, aire, aire);
        boton.setBackground(estilo.tarjeta(elegida ? estilo.acento : estilo.superficie, 18));
        boton.setContentDescription(nombre);
        boton.setOnClickListener(alTocar);
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(estilo.dp(112), 0, 1);
        lugar.setMargins(0, estilo.dp(8), 0, 0);
        costado.addView(boton, lugar);
    }

    private View filaDeEstado(View... cuales) {
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
        for (View cual : cuales) {
            fila.addView(cual, new LinearLayout.LayoutParams(cual == carga ? -2 : estilo.dp(44), -1));
        }
        return fila;
    }

    /** Lo que se ve cuando no hay ninguna app abierta. */
    private View resto() {
        LinearLayout resto = estilo.caja(LinearLayout.VERTICAL, Gravity.CENTER);
        int margen = estilo.dp(18);
        resto.setPadding(0, margen, margen, margen);
        LinearLayout avisos = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL | Gravity.END);
        if (bloqueo().isKeyguardLocked()) {
            sumarCandado(avisos);
        }
        sumarActualizacion(avisos);
        if (avisos.getChildCount() > 0) {
            avisos.setPadding(0, 0, 0, estilo.dp(12));
            resto.addView(avisos, new LinearLayout.LayoutParams(-1, -2));
        }
        resto.addView(aplicaciones(), new LinearLayout.LayoutParams(-1, 0, 1));
        return resto;
    }

    /** Esta pantalla se ve también encima del bloqueo, y ahí Android no deja usar los gestos para llegar al PIN. */
    private void sumarCandado(LinearLayout fila) {
        TextView candado = estado(R.drawable.ic_candado, v -> conTabletDesbloqueada(this::dibujar));
        pintar(candado, false, "Desbloquear", "Tablet bloqueada");
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(-2, estilo.dp(48));
        lugar.setMarginEnd(estilo.dp(8));
        fila.addView(candado, lugar);
    }

    /**
     * Android no dice si salió una versión nueva: se avisa cuando una app lleva un mes sin cambios.
     * Al tocar el aviso se abre su página en Play Store, y no vuelve a aparecer por un mes.
     */
    private void sumarActualizacion(LinearLayout fila) {
        SharedPreferences avisadas = getSharedPreferences("actualizaciones", MODE_PRIVATE);
        long haceUnMes = System.currentTimeMillis() - UN_MES_MS;
        for (int i = 0; i < APPS.length; i++) {
            String app = APPS[i];
            if (fechaDe(app) > haceUnMes || avisadas.getLong(app, 0) > haceUnMes) {
                continue;
            }
            TextView aviso = estado(R.drawable.ic_actualizar, v -> {
                avisadas.edit().putLong(app, System.currentTimeMillis()).apply();
                abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + app)));
            });
            pintar(aviso, true, "Actualizar " + NOMBRES[i], "");
            fila.addView(aviso, new LinearLayout.LayoutParams(-2, estilo.dp(48)));
            return; // De a uno, para no llenar la barra.
        }
    }

    /** Última vez que se instaló o actualizó. Si no está instalada, no hay nada que actualizar. */
    private long fechaDe(String app) {
        try {
            return getPackageManager().getPackageInfo(app, 0).lastUpdateTime;
        } catch (PackageManager.NameNotFoundException falta) {
            return Long.MAX_VALUE;
        }
    }

    private View aplicaciones() {
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
        sumar(fila, estilo.boton(R.drawable.ic_navegar, "Waze", 96, 30, true), 1, v -> abrirApp(WAZE));
        sumar(fila, estilo.boton(R.drawable.ic_mapa, "Maps", 96, 30, true), 1, v -> abrirApp(MAPS));
        sumar(fila, estilo.boton(R.drawable.ic_musica, "Spotify", 96, 30, true), 1, v -> abrirApp(SPOTIFY));
        return fila;
    }

    private void sumar(LinearLayout fila, View boton, float peso, View.OnClickListener alTocar) {
        boton.setOnClickListener(alTocar);
        LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(0, -1, peso);
        if (fila.getChildCount() > 0) {
            lugar.setMarginStart(estilo.dp(14));
        }
        fila.addView(boton, lugar);
    }

    private void mostrarParlante() {
        boolean conectado = false;
        for (AudioDeviceInfo salida : audio().getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            conectado |= salida.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP;
        }
        ponerIcono(parlante, conectado ? R.drawable.ic_parlante : R.drawable.ic_parlante_no);
        pintar(parlante, true, "", conectado ? "Parlante conectado" : "Parlante desconectado");
        if (!conectado) {
            parlante.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ROJO));
        }
    }

    private void mostrarInternet() {
        pintar(internet, hayInternet, "", hayInternet ? "Con wifi" : "Conectar wifi");
    }

    /** Desde Android 10 la lista de redes se abre como un panel, sin salir del inicio. */
    private void elegirWifi() {
        abrirDePaso(new Intent(Build.VERSION.SDK_INT >= 29
                ? Settings.Panel.ACTION_WIFI : Settings.ACTION_WIFI_SETTINGS));
    }

    private void mostrarCarga(Intent aviso) {
        boolean enchufada = aviso != null && aviso.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        int nivel = aviso == null ? 0 : aviso.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        ponerIcono(carga, enchufada ? R.drawable.ic_bateria_carga : R.drawable.ic_bateria);
        pintar(carga, enchufada, nivel + "%", enchufada ? "Cargando" : "Batería");
    }

    /** Bien: ícono discreto. Mal: ámbar y con texto, para que se note. */
    private void pintar(TextView cual, boolean bien, String texto, String descripcion) {
        int color = bien ? estilo.tenue : Color.parseColor("#1A1204");
        cual.setText(texto);
        cual.setContentDescription(descripcion + " " + texto);
        cual.setTextColor(color);
        cual.setCompoundDrawableTintList(ColorStateList.valueOf(color));
        cual.setCompoundDrawablePadding(texto.isEmpty() ? 0 : estilo.dp(6));
        cual.setBackground(estilo.tarjeta(bien ? estilo.fondo : Estilo.AVISO, 24));
    }

    private TextView estado(int icono, View.OnClickListener alTocar) {
        TextView vista = estilo.texto("", 16, estilo.tenue, Estilo.MEDIA);
        ponerIcono(vista, icono);
        vista.setGravity(Gravity.CENTER);
        vista.setPadding(estilo.dp(10), 0, estilo.dp(10), 0);
        vista.setOnClickListener(alTocar);
        return vista;
    }

    private void ponerIcono(TextView vista, int icono) {
        Drawable dibujo = getDrawable(icono);
        dibujo.setBounds(0, 0, estilo.dp(24), estilo.dp(24));
        vista.setCompoundDrawables(dibujo, null, null, null);
    }

    // --- Acciones ---

    /** Ya se sabe quién maneja. */
    private void empezar() {
        dibujar();
        conTabletDesbloqueada(() -> {
            dibujar();
            if (enPantalla != null) {
                abrirApp(enPantalla);
            }
        });
    }

    /** El botón Inicio achica las ventanas a un globito que tapa la barra: se vuelven a abrir todas, la última arriba. */
    private void reponerApps() {
        if (Vigia.faltaConductor || enPantalla == null || bloqueo().isKeyguardLocked()) {
            return;
        }
        for (String app : ABIERTAS) {
            Intent atras = getPackageManager().getLaunchIntentForPackage(app);
            if (atras != null && !app.equals(enPantalla)) {
                abrir(atras);
            }
        }
        abrirApp(enPantalla);
    }

    private void abrirApp(String paquete) {
        enPantalla = paquete;
        ABIERTAS.remove(paquete);
        ABIERTAS.add(paquete);
        ventanas(this).edit().putString("abiertas", TextUtils.join(",", ABIERTAS)).apply();
        dibujar();
        Intent app = getPackageManager().getLaunchIntentForPackage(paquete);
        abrir(app != null ? app
                : new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + paquete)));
    }

    /** Un ajuste: se cierra solo al salir, así no queda de globito. */
    private void abrirDePaso(Intent destino) {
        abrir(destino.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY));
    }

    private void abrir(Intent destino) {
        conTabletDesbloqueada(() -> {
            try {
                startActivity(destino.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Costado.alLado(this));
            } catch (ActivityNotFoundException falta) {
                avisarQueNoSePuede();
            }
        });
    }

    /** Con la tablet bloqueada pide la clave primero: si no, lo abierto queda escondido detrás. */
    private void conTabletDesbloqueada(Runnable accion) {
        if (Build.VERSION.SDK_INT < 26 || !bloqueo().isKeyguardLocked()) {
            accion.run();
            return;
        }
        bloqueo().requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override
            public void onDismissSucceeded() {
                accion.run();
            }
        });
    }

    private void avisarQueNoSePuede() {
        Toast.makeText(this, "Falta una app para hacer eso", Toast.LENGTH_LONG).show();
    }

    // --- Ayudas ---

    private KeyguardManager bloqueo() {
        return (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
    }

    /** Al estacionar se cierran todas: en el próximo viaje no hay que reponer ninguna. */
    static void olvidarApps(Context contexto) {
        enPantalla = null;
        ABIERTAS.clear();
        ventanas(contexto).edit().clear().apply();
    }

    private static SharedPreferences ventanas(Context contexto) {
        return contexto.getSharedPreferences("ventanas", MODE_PRIVATE);
    }

    private AudioManager audio() {
        return (AudioManager) getSystemService(AUDIO_SERVICE);
    }

    private ConnectivityManager conexion() {
        return (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
    }
}
