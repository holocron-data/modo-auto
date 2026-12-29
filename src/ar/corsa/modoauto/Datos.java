package ar.corsa.modoauto;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lo que se sabe del viaje: velocidad, localidad, clima y tiempo. Se lee desde el hilo principal. */
final class Datos implements LocationListener {
    interface Oyente {
        void cambiaron();
    }

    static final Datos UNICO = new Datos();

    private static final long SIN_SENAL_MS = 6_000;
    private static final long CLIMA_CADA_MS = 20 * 60_000;
    private static final long REINTENTO_MS = 60_000;
    private static final float LOCALIDAD_CADA_M = 700;
    private static final int LECTURAS_IGUALES = 3;

    /** km/h; negativa si no hay señal de GPS. */
    int velocidad = -1;
    /** Límite de la calle en km/h; 0 si no se sabe. */
    int limite;
    /** Último lugar conocido; queda guardado al terminar el viaje. */
    Location ultima;
    String localidad = "";
    Integer temperatura;
    int iconoClima;

    private final Set<Oyente> oyentes = new CopyOnWriteArraySet<>();
    private final Handler hilo = new Handler(Looper.getMainLooper());
    private final ExecutorService afuera = Executors.newSingleThreadExecutor();
    private final Runnable latido = this::controlarSenal;
    private Context contexto;
    private Limites limites;
    private int limiteLeido;
    private int repetidos;
    private boolean activo;
    private long comienzo;
    private Location dondeLocalidad;
    private long ultimaMs;
    private long proximoClima;
    private long proximaLocalidad;

    void escuchar(Oyente oyente) {
        oyentes.add(oyente);
        oyente.cambiaron();
    }

    void dejar(Oyente oyente) {
        oyentes.remove(oyente);
    }

    static boolean conPermiso(Context contexto) {
        return contexto.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    boolean enMarcha() {
        return activo;
    }

    void empezar(Context donde) {
        contexto = donde.getApplicationContext();
        if (activo || !conPermiso(contexto)) {
            return;
        }
        activo = true;
        cargarLimites();
        comienzo = SystemClock.elapsedRealtime();
        try {
            LocationManager gps = (LocationManager) contexto.getSystemService(Context.LOCATION_SERVICE);
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000, 0, this, Looper.getMainLooper());
            // La red ubica en segundos: sirve para localidad y clima mientras el GPS busca satélites.
            if (gps.getAllProviders().contains(LocationManager.NETWORK_PROVIDER)) {
                gps.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 30_000, 0, this, Looper.getMainLooper());
            }
        } catch (SecurityException sinPermiso) {
            Log.w("ModoAuto", "Sin permiso de ubicación", sinPermiso);
        }
        latido.run();
    }

    private void cargarLimites() {
        if (limites != null) {
            return;
        }
        afuera.execute(() -> {
            try (InputStream archivo = contexto.getAssets().open("limites.bin")) {
                Limites leidos = new Limites(archivo);
                hilo.post(() -> limites = leidos);
            } catch (IOException falta) {
                Log.w("ModoAuto", "Sin límites de velocidad", falta);
            }
        });
    }

    void terminar() {
        if (!activo) {
            return;
        }
        activo = false;
        ((LocationManager) contexto.getSystemService(Context.LOCATION_SERVICE)).removeUpdates(this);
        hilo.removeCallbacks(latido);
        velocidad = -1;
        limite = 0;
        avisar();
    }

    @Override
    public void onLocationChanged(Location lugar) {
        if (LocationManager.GPS_PROVIDER.equals(lugar.getProvider())) {
            ultima = lugar;
            anotarVelocidad(lugar);
            anotarLimite(lugar);
        } else if (ultima == null) {
            ultima = lugar;
        }
        actualizarLocalidad(lugar);
        actualizarClima(lugar);
        avisar();
    }

    private void anotarVelocidad(Location lugar) {
        int kmh = Math.round(lugar.getSpeed() * 3.6f);
        velocidad = kmh < 3 ? 0 : kmh; // Quieto, el GPS tiembla uno o dos km/h.
        ultimaMs = SystemClock.elapsedRealtime();
    }

    /**
     * Quieto, el GPS no sabe para dónde apunta el auto: se deja el límite que había. Un límite nuevo vale recién
     * cuando se repite: al lado de una autopista, un salto del GPS cae en la colectora.
     */
    private void anotarLimite(Location lugar) {
        if (limites != null && lugar.hasBearing() && velocidad >= 8) {
            int leido = limites.en(lugar.getLatitude(), lugar.getLongitude(), lugar.getBearing());
            repetidos = leido == limiteLeido ? repetidos + 1 : 1;
            limiteLeido = leido;
            if (repetidos >= LECTURAS_IGUALES) {
                limite = leido;
            }
        }
    }

    private void controlarSenal() {
        if (velocidad >= 0 && SystemClock.elapsedRealtime() - ultimaMs > SIN_SENAL_MS) {
            velocidad = -1;
            limite = 0;
        }
        avisar();
        hilo.postDelayed(latido, 2_000);
    }

    private void actualizarLocalidad(Location lugar) {
        long ahora = SystemClock.elapsedRealtime();
        boolean cerca = dondeLocalidad != null && dondeLocalidad.distanceTo(lugar) < LOCALIDAD_CADA_M;
        if (cerca || ahora < proximaLocalidad) {
            return;
        }
        proximaLocalidad = ahora + 15_000;
        afuera.execute(() -> {
            try {
                List<Address> cercanas = new Geocoder(contexto, new Locale("es", "AR"))
                        .getFromLocation(lugar.getLatitude(), lugar.getLongitude(), 1);
                if (cercanas == null || cercanas.isEmpty()) {
                    return;
                }
                String nombre = nombreDe(cercanas.get(0));
                hilo.post(() -> {
                    localidad = nombre;
                    dondeLocalidad = lugar;
                    avisar();
                });
            } catch (IOException sinInternet) {
                Log.i("ModoAuto", "Localidad sin respuesta: " + sinInternet.getMessage());
            }
        });
    }

    private static String nombreDe(Address lugar) {
        for (String nombre : new String[] {
                lugar.getSubLocality(), lugar.getLocality(), lugar.getSubAdminArea(), lugar.getAdminArea()}) {
            if (nombre != null && !nombre.isEmpty()) {
                return nombre;
            }
        }
        return "";
    }

    private void actualizarClima(Location lugar) {
        long ahora = SystemClock.elapsedRealtime();
        if (ahora < proximoClima) {
            return;
        }
        proximoClima = ahora + REINTENTO_MS;
        // Se manda la zona redondeada a unos 10 km, no el lugar exacto.
        String direccion = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=%.1f&longitude=%.1f&current=temperature_2m,weather_code,is_day",
                lugar.getLatitude(), lugar.getLongitude());
        afuera.execute(() -> {
            try {
                JSONObject actual = new JSONObject(bajar(direccion)).getJSONObject("current");
                int grados = (int) Math.round(actual.getDouble("temperature_2m"));
                int icono = iconoDe(actual.getInt("weather_code"), actual.getInt("is_day") == 1);
                hilo.post(() -> {
                    temperatura = grados;
                    iconoClima = icono;
                    proximoClima = SystemClock.elapsedRealtime() + CLIMA_CADA_MS;
                    avisar();
                });
            } catch (IOException | JSONException falla) {
                Log.i("ModoAuto", "Clima sin respuesta: " + falla.getMessage());
            }
        });
    }

    private static String bajar(String direccion) throws IOException {
        HttpURLConnection pedido = (HttpURLConnection) new URL(direccion).openConnection();
        pedido.setConnectTimeout(15_000);
        pedido.setReadTimeout(30_000);
        try (InputStream entrada = pedido.getInputStream();
                Scanner lector = new Scanner(entrada, "UTF-8").useDelimiter("\\A")) {
            return lector.hasNext() ? lector.next() : "";
        } finally {
            pedido.disconnect();
        }
    }

    /** Códigos de clima de la OMM, los que usa Open-Meteo. */
    static int iconoDe(int codigo, boolean esDeDia) {
        if (codigo <= 1) {
            return esDeDia ? R.drawable.ic_sol : R.drawable.ic_luna;
        } else if (codigo <= 3) {
            return R.drawable.ic_nube;
        } else if (codigo <= 48) {
            return R.drawable.ic_niebla;
        } else if (codigo >= 95) {
            return R.drawable.ic_tormenta;
        } else if ((codigo >= 71 && codigo <= 77) || codigo == 85 || codigo == 86) {
            return R.drawable.ic_nieve;
        }
        return R.drawable.ic_lluvia;
    }

    /** El viaje empieza cuando alguien dice que maneja, no al enchufar la tablet. */
    void contarDesdeAhora() {
        comienzo = SystemClock.elapsedRealtime();
        avisar();
    }

    String textoTiempo() {
        long minutos = comienzo == 0 ? 0 : (SystemClock.elapsedRealtime() - comienzo) / 60_000;
        return minutos < 60 ? minutos + " min" : minutos / 60 + " h " + minutos % 60 + " min";
    }

    private void avisar() {
        for (Oyente oyente : oyentes) {
            oyente.cambiaron();
        }
    }

    // Android 7 a 10 llaman a estos métodos y fallan si no existen.
    @Override
    public void onStatusChanged(String proveedor, int estado, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(String proveedor) {
    }

    @Override
    public void onProviderDisabled(String proveedor) {
    }
}
