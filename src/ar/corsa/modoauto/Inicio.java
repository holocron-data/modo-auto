package ar.corsa.modoauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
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
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.List;

/** Pantalla de inicio: a dónde ir y qué app abrir. */
public class Inicio extends Activity {
    static final String WAZE = "com.waze";
    static final String MAPS = "com.google.android.apps.maps";
    static final String SPOTIFY = "com.spotify.music";

    private static final String[] APPS = {WAZE, MAPS, SPOTIFY};
    private static final String[] NOMBRES = {"Waze", "Maps", "Spotify"};
    private static final long UN_MES_MS = 30L * 24 * 60 * 60 * 1000;

    private static final int PEDIDO_DESTINO = 1;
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

    @Override
    @SuppressWarnings("deprecation") // Las banderas de ventana cubren desde Android 7.
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        int margen = Math.round(18 * getResources().getDisplayMetrics().density);
        raiz.setPadding(margen, margen / 2, margen, margen);
        setContentView(raiz);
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

    /** Se enchufó la tablet con el inicio ya abierto. */
    @Override
    protected void onNewIntent(Intent pedido) {
        super.onNewIntent(pedido);
        dibujar();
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
        }
    }

    /** Es la pantalla de inicio: «atrás» no sale a ningún lado. */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
    }

    // --- Pantalla ---

    private void dibujar() {
        estilo = new Estilo(this, Estilo.esOscuro(this));
        raiz.removeAllViews();
        raiz.setBackgroundColor(estilo.fondo);
        View encabezado = encabezado(); // Aunque no se vea: ahí se anotan los avisos de batería y red.
        if (Vigia.faltaConductor) {
            preguntarQuienManeja();
        } else {
            mostrarBotones(encabezado);
        }
        mostrarParlante();
        mostrarInternet();
        mostrarCarga(registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    private void mostrarBotones(View encabezado) {
        raiz.addView(encabezado, new LinearLayout.LayoutParams(-1, estilo.dp(56)));
        LinearLayout.LayoutParams medio = new LinearLayout.LayoutParams(-1, estilo.dp(128));
        medio.setMargins(0, estilo.dp(12), 0, estilo.dp(14));
        raiz.addView(destinos(), medio);
        raiz.addView(aplicaciones(), new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private View encabezado() {
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL);
        fila.setPadding(estilo.dp(8), 0, 0, 0);
        fila.addView(new Barra(this, estilo, false), new LinearLayout.LayoutParams(0, -1, 1));
        if (bloqueo().isKeyguardLocked()) {
            sumarCandado(fila);
        }
        sumarActualizacion(fila);
        parlante = estado(R.drawable.ic_parlante, v -> abrir(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        internet = estado(R.drawable.ic_internet, v -> elegirWifi());
        carga = estado(R.drawable.ic_bateria, v -> revisar());
        TextView ajustes = estado(R.drawable.ic_ajustes, v -> revisar());
        pintar(ajustes, true, "", "Ajustes");
        Carita carita = new Carita(this, estilo);
        int aire = estilo.dp(12);
        carita.setPadding(aire, aire, aire, aire);
        carita.setOnClickListener(v -> { // Con un toque se apaga o se prende el aviso de sueño.
            Sueno.activar(this, !Sueno.activo(this));
            Vigia.revisar();
            carita.mirar();
        });
        fila.addView(carita, new LinearLayout.LayoutParams(estilo.dp(48), estilo.dp(48)));
        for (TextView aviso : new TextView[] {parlante, internet, carga, ajustes}) {
            LinearLayout.LayoutParams lugar = new LinearLayout.LayoutParams(-2, estilo.dp(48));
            lugar.setMarginStart(estilo.dp(8));
            fila.addView(aviso, lugar);
        }
        return fila;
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

    /** Al empezar el viaje ocupa toda la pantalla: no hay nada más hasta que alguien conteste. */
    private void preguntarQuienManeja() {
        TextView pregunta = estilo.texto("¿Quién maneja?", 44, estilo.tinta, Estilo.MEDIA);
        pregunta.setGravity(Gravity.CENTER);
        raiz.addView(pregunta, new LinearLayout.LayoutParams(-1, estilo.dp(140)));
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
        for (Conductor quien : Conductor.values()) {
            sumar(fila, estilo.boton(R.drawable.ic_volante, quien.nombre(this), 120, 44, true), 1, v -> {
                quien.elegir(this);
                Vigia.faltaConductor = false;
                Vigia.revisar();
                Datos.UNICO.contarDesdeAhora();
                dibujar();
                conTabletDesbloqueada(this::dibujar);
            });
        }
        raiz.addView(fila, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private View destinos() {
        LinearLayout fila = estilo.caja(LinearLayout.HORIZONTAL, Gravity.CENTER);
        LinearLayout pregunta = estilo.boton(R.drawable.ic_mic, "¿A dónde vamos?", 38, 30, false);
        pregunta.setBackground(estilo.tarjeta(estilo.acento, 26));
        ((ImageView) pregunta.getChildAt(0)).setImageTintList(ColorStateList.valueOf(Color.WHITE));
        ((TextView) pregunta.getChildAt(1)).setTextColor(Color.WHITE);
        sumar(fila, pregunta, 1.9f, v -> preguntarDestino());
        sumar(fila, estilo.boton(R.drawable.ic_casa, "Casa", 36, 26, false), 1, v -> navegar("favorite=home"));
        sumar(fila, estilo.boton(R.drawable.ic_ruta, getString(R.string.destino), 36, 26, false), 1.1f,
                v -> navegar("q=" + Uri.encode(getString(R.string.destino_busqueda))));
        sumar(fila, estilo.boton(R.drawable.ic_estacionar, "Estacioné", 36, 26, false), 1.2f,
                v -> Pregunta.abrir(this, true));
        return fila;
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
        pintar(internet, hayInternet, hayInternet ? "Wifi" : "Conectar wifi", "Internet");
        if (hayInternet) { // A diferencia de los otros, tiene que verse como botón.
            internet.setTextColor(estilo.tinta);
            internet.setCompoundDrawableTintList(ColorStateList.valueOf(estilo.tinta));
            internet.setBackground(estilo.tarjeta(estilo.superficie, 24));
        }
    }

    /** Desde Android 10 la lista de redes se abre como un panel, sin salir del inicio. */
    private void elegirWifi() {
        abrir(new Intent(Build.VERSION.SDK_INT >= 29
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
        cual.setCompoundDrawablePadding(texto.isEmpty() ? 0 : estilo.dp(8));
        cual.setBackground(estilo.tarjeta(bien ? estilo.fondo : Estilo.AVISO, 24));
    }

    private TextView estado(int icono, View.OnClickListener alTocar) {
        TextView vista = estilo.texto("", 18, estilo.tenue, Estilo.MEDIA);
        ponerIcono(vista, icono);
        vista.setGravity(Gravity.CENTER);
        vista.setPadding(estilo.dp(13), 0, estilo.dp(13), 0);
        vista.setOnClickListener(alTocar);
        return vista;
    }

    private void ponerIcono(TextView vista, int icono) {
        Drawable dibujo = getDrawable(icono);
        dibujo.setBounds(0, 0, estilo.dp(24), estilo.dp(24));
        vista.setCompoundDrawables(dibujo, null, null, null);
    }

    // --- Acciones ---

    private void abrirApp(String paquete) {
        Intent app = getPackageManager().getLaunchIntentForPackage(paquete);
        abrir(app != null ? app
                : new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + paquete)));
    }

    /** Escucha la dirección y la busca en Waze. */
    private void preguntarDestino() {
        conTabletDesbloqueada(() -> {
            try {
                startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "¿A dónde vamos?"), PEDIDO_DESTINO);
            } catch (ActivityNotFoundException sinVoz) {
                avisarQueNoSePuede();
            }
        });
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent datos) {
        super.onActivityResult(pedido, resultado, datos);
        if (pedido != PEDIDO_DESTINO || resultado != RESULT_OK || datos == null) {
            return;
        }
        List<String> frases = datos.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (frases != null && !frases.isEmpty()) {
            navegar("q=" + Uri.encode(frases.get(0)));
        }
    }

    private void navegar(String destino) {
        abrir(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://waze.com/ul?" + destino + "&navigate=yes")).setPackage(WAZE));
    }

    private void abrir(Intent destino) {
        conTabletDesbloqueada(() -> {
            try {
                startActivity(destino.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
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
        new AlertDialog.Builder(this)
                .setMessage("Falta una app para hacer eso. Tocá el ícono de ajustes, arriba a la derecha.")
                .setPositiveButton("Cerrar", null)
                .show();
    }

    /** Dice si la tablet sirve para la V1 y qué falta configurar. */
    private void revisar() {
        boolean abreSola = Settings.canDrawOverlays(this);
        AlertDialog.Builder ventana = new AlertDialog.Builder(this)
                .setTitle("Revisar la tablet")
                .setMessage("Modelo: " + Build.MODEL
                        + "\nAndroid: " + Build.VERSION.RELEASE
                        + "\nGPS propio: " + siNo(getPackageManager()
                                .hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS))
                        + "\nWaze instalado: " + siNo(instalada(WAZE))
                        + "\nGoogle Maps instalado: " + siNo(instalada(MAPS))
                        + "\nSpotify instalado: " + siNo(instalada(SPOTIFY))
                        + "\nSe abre sola al enchufar: " + siNo(abreSola))
                .setNegativeButton("Cerrar", null)
                .setNeutralButton("Ajustes de la tablet", (v, i) -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        if (abreSola) {
            ventana.setPositiveButton("Actualizar apps", (v, i) -> abrirApp("com.android.vending"));
        } else {
            ventana.setPositiveButton("Permitir que se abra sola", (v, i) -> abrir(new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        }
        ventana.show();
    }

    private boolean instalada(String paquete) {
        return getPackageManager().getLaunchIntentForPackage(paquete) != null;
    }

    private static String siNo(boolean valor) {
        return valor ? "sí" : "NO";
    }

    // --- Ayudas ---

    private KeyguardManager bloqueo() {
        return (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
    }

    private AudioManager audio() {
        return (AudioManager) getSystemService(AUDIO_SERVICE);
    }

    private ConnectivityManager conexion() {
        return (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
    }
}
