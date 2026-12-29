package ar.corsa.modoauto;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Escucha cuándo la tablet se enchufa o se desenchufa.
 * Enchufada: prende la pantalla, muestra el inicio y sigue el GPS. Desenchufada: pausa la música y deja dormir
 * la pantalla.
 */
public class Vigia extends Service implements Datos.Oyente {
    private static final String CANAL = "vigia";
    /** Al dar arranque el encendedor se corta un instante: no es que se haya apagado el auto. */
    private static final long ESPERA_DESENCHUFE_MS = 10_000;

    private static final long DORMIR_MS = 60_000;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable alSalir = this::terminarViaje;
    private final Runnable matar = this::matarApps;
    private final Runnable dormir = () -> Bloqueador.bloquear(this);
    private final Parada parada = new Parada();
    private final Exceso exceso = new Exceso();
    private final Asiento asiento = new Asiento();
    private final Runnable vistazo = this::vistazo;
    private final Runnable reintentar = this::reintentar;
    private Ojo ojo;
    private Sueno sueno;
    private boolean esperandoSalir;
    private boolean enViaje;
    private boolean enUso = true;
    /** Pasó a este usuario de la tablet: eso ya dice quién maneja. */
    private boolean yaEligio;
    private Flotantes flotantes;
    private CartelVelocidad cartelVelocidad;
    private PowerManager.WakeLock prendida;
    private View horizontal;

    private static Vigia andando;
    private static boolean inicioALaVista;
    /** Empezó un viaje y todavía no se sabe quién maneja. */
    static boolean faltaConductor;
    /** El viaje se terminó a mano: al volver a abrir la tablet empieza otro, y se pregunta quién maneja. */
    private static boolean terminado;

    private final BroadcastReceiver enchufe = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent aviso) {
            if (!enUso) {
                return;
            }
            if (Intent.ACTION_POWER_CONNECTED.equals(aviso.getAction())) {
                boolean fueUnCorte = esperandoSalir;
                esperandoSalir = false;
                reloj.removeCallbacks(alSalir);
                if (!fueUnCorte) {
                    empezarViaje();
                }
            } else {
                esperandoSalir = true;
                reloj.removeCallbacks(alSalir);
                reloj.postDelayed(alSalir, ESPERA_DESENCHUFE_MS);
            }
        }
    };

    /** Con dos usuarios en la tablet, Android deja andando los dos Modo auto: el que no se usa no hace nada. */
    private final BroadcastReceiver usuario = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent aviso) {
            enUso = Intent.ACTION_USER_FOREGROUND.equals(aviso.getAction());
            Log.i("ModoAuto", enUso ? "Volvió a este usuario" : "Pasó a otro usuario");
            if (!enUso) {
                dejarElLugar();
            } else if (enchufada(contexto)) {
                yaEligio = Cuenta.yaSeSabe(contexto);
                empezarViaje();
            }
        }
    };

    private final BroadcastReceiver bloqueo = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent aviso) {
            if (!enUso) {
                return;
            }
            if (Intent.ACTION_USER_PRESENT.equals(aviso.getAction())) {
                reloj.removeCallbacks(matar);
                Inicio.redibujar();
                if (Pregunta.abierta == null) {
                    pantallaPrendida(enViaje);
                }
                taparConLaPregunta();
                if (!faltaConductor) {
                    Inicio.cerrarSobrantes(Vigia.this, () -> { });
                }
                return;
            }
            // En viaje la pantalla no se apaga sola: si la manteníamos prendida, la apagaron con el botón.
            boolean conElBoton = prendida.isHeld();
            pantallaPrendida(false);
            dejarDeMirar();
            if (Pregunta.abierta != null && Pregunta.abierta.porBloqueo) {
                Pregunta.abierta.finish(); // Lo apretaron otra vez, sin contestar.
            } else if (conElBoton && !faltaConductor) {
                parada.termino();
                Pregunta.abrirPorBloqueo(Vigia.this);
            }
        }
    };

    @Override
    public void cambiaron() {
        int velocidad = Datos.UNICO.velocidad;
        if (exceso.anotar(velocidad, Datos.UNICO.limite, SystemClock.elapsedRealtime())) {
            Log.i("ModoAuto", "Pip pip: " + velocidad + " en una de " + Datos.UNICO.limite);
            PipPip.sonar();
            if (Settings.canDrawOverlays(this)) {
                cartelVelocidad.mostrar(Datos.UNICO.limite);
            }
        }
        if (asiento.mirando() && velocidad > 0) {
            dejarDeMirar();
            parada.sigueViaje();
        }
        if (parada.anotar(velocidad, SystemClock.elapsedRealtime())) {
            mirarAsiento();
        }
    }

    /** Lleva rato quieto. Si el conductor sigue sentado es un embotellamiento: se pregunta recién cuando se va. */
    private void mirarAsiento() {
        if (!Ojo.conPermiso(this)) {
            Pregunta.abrir(this, false);
            return;
        }
        asiento.empezar(SystemClock.elapsedRealtime());
        acomodarOjo();
        reloj.removeCallbacks(vistazo);
        reloj.postDelayed(vistazo, 1_000);
    }

    private void vistazo() {
        if (asiento.preguntar(SystemClock.elapsedRealtime())) {
            dejarDeMirar();
            Pregunta.abrir(this, false);
        } else {
            reloj.postDelayed(vistazo, 1_000);
        }
    }

    private void dejarDeMirar() {
        reloj.removeCallbacks(vistazo);
        asiento.terminar();
        acomodarOjo();
    }

    /** La cámara se prende solo en viaje, para el aviso de sueño o para saber si el conductor sigue sentado. */
    private void acomodarOjo() {
        reloj.removeCallbacks(reintentar);
        boolean conSueno = enViaje && !faltaConductor && prendida.isHeld() && Sueno.activo(this);
        if (!conSueno && sueno != null) {
            sueno.apagar();
            sueno = null;
        } else if (conSueno && sueno == null) {
            sueno = new Sueno(this);
        }
        boolean hace = (conSueno || asiento.mirando()) && !Camara.abierta && Ojo.conPermiso(this);
        if (!hace && ojo != null) {
            ojo.cerrar();
            ojo = null;
        } else if (hace && ojo == null) {
            ojo = new Ojo(this, new Ojo.Oyente() {
                @Override
                public void cuadro(Float altura) {
                    vio(altura);
                }

                @Override
                public void fallo(String que) {
                    Log.w("ModoAuto", "Cámara: " + que); // Sin caras, la pregunta sale igual en unos segundos.
                    reloj.postDelayed(reintentar, 10_000);
                }
            });
            ojo.abrir();
        }
    }

    private void vio(Float altura) {
        long ahora = SystemClock.elapsedRealtime();
        if (altura != null) {
            asiento.hayCara(ahora);
        }
        if (sueno != null) {
            sueno.cuadro(altura, Datos.UNICO.velocidad, ahora);
        }
    }

    private void reintentar() {
        if (ojo != null) {
            ojo.cerrar();
            ojo = null;
        }
        acomodarOjo();
    }

    /** Cambió algo de lo que dependen la cámara o lo flotante: el botón de la home, el conductor, la prueba. */
    static void revisar() {
        if (andando != null) {
            andando.acomodar();
        }
    }

    private static boolean enchufada(Context contexto) {
        Intent bateria = contexto.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return bateria != null && bateria.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    static void arrancar(Context contexto) {
        if (andando == null) {
            // Antes de que arranque el servicio, para que el inicio ya se dibuje con la pregunta.
            faltaConductor = enchufada(contexto);
        }
        Intent servicio = new Intent(contexto, Vigia.class);
        if (Build.VERSION.SDK_INT >= 26) {
            contexto.startForegroundService(servicio);
        } else {
            contexto.startService(servicio);
        }
    }

    /** La cápsula y el velocímetro aparecen solo cuando hay otra app adelante. */
    static void inicioVisible(boolean visible) {
        inicioALaVista = visible;
        if (andando != null) {
            andando.acomodar();
        }
    }

    /** Ya guardó el lugar: en este viaje no hace falta preguntar. */
    static void yaEstaciono() {
        if (andando != null) {
            andando.parada.termino();
            andando.dejarDeMirar();
        }
    }

    /** Ya se sabe quién maneja. */
    static void empezoElViaje() {
        faltaConductor = false;
        terminado = false;
        Inicio.enPantalla = Inicio.WAZE;
        revisar();
    }

    /** Pausa la música, cierra las otras apps y bloquea la tablet. */
    static void cerrarTodo() {
        if (andando != null) {
            andando.cerrarApps();
        }
    }

    private void cerrarApps() {
        parada.termino();
        dejarDeMirar();
        pantallaPrendida(false);
        tecla(this, KeyEvent.KEYCODE_MEDIA_PAUSE);
        // Con la tablet bloqueada no se ven las ventanas: se cierran al desbloquearla.
        Inicio.olvidarApps(this);
        mostrarInicio();
        if (Pregunta.bloqueada(this)) {
            apagarTodo();
        } else {
            Inicio.cerrarSobrantes(this, this::apagarTodo);
        }
    }

    private void apagarTodo() {
        Avisos.apagarWaze();
        // Android solo deja cerrar lo que ya no está a la vista.
        reloj.postDelayed(() -> {
            matarApps();
            terminado = true;
            faltaConductor = true;
            Bloqueador.bloquear(this);
        }, 1_500);
        reloj.postDelayed(matar, 10_000); // Por si alguna tardó en soltar el GPS o la música.
    }

    /** Suelta el GPS, la cámara y la memoria. Al volver empieza otro viaje. */
    private void dejarElLugar() {
        Cargando.terminar();
        reloj.removeCallbacksAndMessages(null);
        esperandoSalir = false;
        enViaje = false;
        terminado = true;
        faltaConductor = true;
        parada.termino();
        dejarDeMirar();
        pantallaPrendida(false);
        if (Pregunta.abierta != null) {
            Pregunta.abierta.finish();
        }
        Inicio.olvidarApps(this);
        acomodar();
        reloj.postDelayed(matar, 3_000);
    }

    private void matarApps() {
        ActivityManager apps = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        for (String app : new String[] {Inicio.WAZE, Inicio.MAPS, Inicio.SPOTIFY}) {
            apps.killBackgroundProcesses(app);
        }
    }

    private void acomodar() {
        if (enViaje) {
            Datos.UNICO.empezar(this);
        } else {
            Datos.UNICO.terminar();
        }
        if (enViaje && !inicioALaVista && !Camara.abierta) {
            flotantes.mostrar();
        } else {
            flotantes.esconder();
        }
        acomodarOjo();
    }

    static void tecla(Context contexto, int codigo) {
        AudioManager audio = (AudioManager) contexto.getSystemService(AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, codigo));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, codigo));
    }

    @Override
    @SuppressWarnings("deprecation") // Sigue siendo la forma de dejar prendida la pantalla desde un servicio.
    public void onCreate() {
        super.onCreate();
        startForeground(1, aviso());
        IntentFilter filtro = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        filtro.addAction(Intent.ACTION_POWER_DISCONNECTED);
        registerReceiver(enchufe, filtro);
        IntentFilter pantalla = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        pantalla.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(bloqueo, pantalla);
        IntentFilter cambio = new IntentFilter(Intent.ACTION_USER_BACKGROUND);
        cambio.addAction(Intent.ACTION_USER_FOREGROUND);
        registerReceiver(usuario, cambio);
        prendida = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "modoauto:viaje");
        prendida.setReferenceCounted(false);
        Datos.UNICO.escuchar(this);
        flotantes = new Flotantes(this);
        cartelVelocidad = new CartelVelocidad(this);
        fijarHorizontal();
        enViaje = enchufada(this);
        pantallaPrendida(enViaje);
        andando = this;
        if (enViaje) {
            Inicio.enPantalla = Inicio.WAZE;
        }
        acomodar();
        // La tablet siempre se prende en el usuario principal: si arranca en otro, es que recién pasaron a ese.
        yaEligio = !((UserManager) getSystemService(USER_SERVICE)).isSystemUser() && Cuenta.yaSeSabe(this);
        taparConLaPregunta();
    }

    /**
     * Una ventana de un punto, que no se ve ni se toca, pide la pantalla horizontal para todas las apps: el ajuste de la
     * tablet se pierde al pasar de un usuario a otro, y cada giro rearma la barra y las ventanas.
     */
    private void fijarHorizontal() {
        if (horizontal != null || !Settings.canDrawOverlays(this)) {
            return;
        }
        WindowManager.LayoutParams lugar = new WindowManager.LayoutParams(1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        lugar.gravity = Gravity.TOP | Gravity.START;
        lugar.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        horizontal = new View(this);
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(horizontal, lugar);
    }

    @Override
    public int onStartCommand(Intent pedido, int banderas, int id) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        enViaje = false;
        cartelVelocidad.sacar();
        if (horizontal != null) {
            ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(horizontal);
            horizontal = null;
        }
        dejarDeMirar();
        reloj.removeCallbacks(alSalir);
        unregisterReceiver(enchufe);
        unregisterReceiver(bloqueo);
        unregisterReceiver(usuario);
        Datos.UNICO.dejar(this);
        andando = null;
        pantallaPrendida(false);
        flotantes.esconder();
        Datos.UNICO.terminar();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent pedido) {
        return null;
    }

    @SuppressWarnings("deprecation") // Sigue siendo la forma de prender la pantalla desde un servicio.
    private void empezarViaje() {
        reloj.removeCallbacks(matar);
        reloj.removeCallbacks(dormir);
        enViaje = true;
        pantallaPrendida(true);
        faltaConductor = true;
        if (Pregunta.abierta != null) {
            Pregunta.abierta.finish(); // Era del viaje anterior.
        }
        acomodar();
        PowerManager energia = (PowerManager) getSystemService(POWER_SERVICE);
        energia.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "modoauto:enchufe").acquire(5_000);
        Inicio.enPantalla = Inicio.WAZE; // Se abre apenas digan quién maneja.
        mostrarInicio();
        taparConLaPregunta();
    }

    /** Con la tablet bloqueada, el inicio pide la clave y la pregunta sale al desbloquear. */
    private void taparConLaPregunta() {
        if (!faltaConductor || Pregunta.bloqueada(this)) {
            return;
        }
        if (yaEligio) {
            yaEligio = false;
            Cargando.mostrar(this, 1);
            empezoElViaje();
            Datos.UNICO.contarDesdeAhora();
            mostrarInicio();
        } else {
            Cuenta.preguntar(this);
        }
    }

    private void terminarViaje() {
        esperandoSalir = false;
        enViaje = false;
        pantallaPrendida(false);
        faltaConductor = terminado;
        acomodar();
        tecla(this, KeyEvent.KEYCODE_MEDIA_PAUSE);
        // Waze mantiene la pantalla prendida y nada lo puede esconder: se apaga la tablet.
        reloj.postDelayed(dormir, DORMIR_MS);
        // Si quedó una sin contestar, se vuelve a abrir con tiempo límite para no gastar la batería.
        boolean mirando = asiento.mirando();
        dejarDeMirar();
        if (parada.termino() || mirando || Pregunta.abierta != null) {
            Pregunta.abrir(this, false);
        }
    }

    /** Maps sin ruta y Spotify dejan que la pantalla se apague: en viaje no tiene que pasar. */
    private void pantallaPrendida(boolean si) {
        if (si) {
            prendida.acquire();
        } else {
            prendida.release();
        }
        acomodarOjo();
    }

    private void mostrarInicio() {
        startActivity(Inicio.pedido(this));
    }

    @SuppressWarnings("deprecation") // Notification.Builder sin canal: solo Android 7.
    private Notification aviso() {
        Notification.Builder armado;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL, "Vigilar el enchufe", NotificationManager.IMPORTANCE_MIN);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(canal);
            armado = new Notification.Builder(this, CANAL);
        } else {
            armado = new Notification.Builder(this).setPriority(Notification.PRIORITY_MIN);
        }
        PendingIntent abrir = PendingIntent.getActivity(
                this, 0, new Intent(this, Inicio.class), PendingIntent.FLAG_IMMUTABLE);
        return armado
                .setSmallIcon(R.drawable.icono)
                .setContentTitle("Modo auto listo")
                .setContentText("Se abre al enchufar la tablet")
                .setContentIntent(abrir)
                .setOngoing(true)
                .build();
    }
}
