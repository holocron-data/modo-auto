package ar.corsa.modoauto;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Range;
import android.view.Surface;
import android.view.WindowManager;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** La cámara delantera y hacia dónde apunta la cabeza. No guarda ni manda ninguna imagen. */
final class Ojo {
    interface Oyente {
        /** Varias veces por segundo: cuánto bajó la cabeza (ver Mirada), o null si no la ve claro. */
        void cuadro(Float altura);

        void fallo(String que);
    }

    static final int ANCHO = 640;
    static final int ALTO = 480;
    /** Para un cabeceo sobra; mirar más seguido pone lenta la tablet. */
    private static final long CADA_MS = 300;
    private static final Range<Integer> CUADROS = new Range<>(15, 15);
    /** Las caras se buscan fuera del hilo de la pantalla. */
    private static final Handler FONDO = fondo();

    private final Context contexto;
    private final Oyente oyente;
    private final Handler hilo = new Handler(Looper.getMainLooper());
    private CameraDevice camara;
    private ImageReader lector;
    private Mirada mirada; // Solo la toca FONDO.
    private long ultima;
    private volatile boolean cerrado;

    Ojo(Context contexto, Oyente oyente) {
        this.contexto = contexto;
        this.oyente = oyente;
    }

    static boolean conPermiso(Context contexto) {
        return contexto.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    void abrir() {
        abrir(null);
    }

    private void mirar(Image imagen) {
        long ahora = SystemClock.elapsedRealtime();
        if (cerrado || ahora - ultima < CADA_MS) {
            return;
        }
        ultima = ahora;
        Float altura;
        try {
            if (mirada == null) {
                mirada = new Mirada(contexto);
            }
            altura = mirada.mirar(imagen, alReves(), ahora);
        } catch (RuntimeException falla) {
            hilo.post(() -> avisarFalla(falla.getMessage()));
            return;
        }
        hilo.post(() -> {
            if (!cerrado) {
                oyente.cuadro(altura);
            }
        });
    }

    private void avisarFalla(String que) {
        if (!cerrado) {
            oyente.fallo(que);
        }
    }

    /** El sensor queda al revés si se da vuelta la tablet. */
    @SuppressWarnings("deprecation") // getDefaultDisplay: el reemplazo pide Android 11.
    private boolean alReves() {
        WindowManager ventanas = (WindowManager) contexto.getSystemService(Context.WINDOW_SERVICE);
        return ventanas.getDefaultDisplay().getRotation() == Surface.ROTATION_270;
    }

    private static Handler fondo() {
        HandlerThread hilo = new HandlerThread("ojo", Process.THREAD_PRIORITY_BACKGROUND);
        hilo.start();
        return new Handler(hilo.getLooper());
    }

    /** {@code pantalla}: dónde mostrar la imagen, o null. */
    @SuppressLint("MissingPermission") // Quien la usa pregunta antes por conPermiso().
    void abrir(Surface pantalla) {
        lector = ImageReader.newInstance(ANCHO, ALTO, ImageFormat.YUV_420_888, 2);
        lector.setOnImageAvailableListener(cual -> {
            Image imagen = cual.acquireLatestImage();
            if (imagen != null) {
                mirar(imagen);
                imagen.close();
            }
        }, FONDO);
        List<Surface> destinos = pantalla == null ? Collections.singletonList(lector.getSurface())
                : Arrays.asList(lector.getSurface(), pantalla);
        CameraManager camaras = (CameraManager) contexto.getSystemService(Context.CAMERA_SERVICE);
        try {
            for (String id : camaras.getCameraIdList()) {
                Integer lado = camaras.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
                if (lado != null && lado == CameraCharacteristics.LENS_FACING_FRONT) {
                    camaras.openCamera(id, alAbrir(destinos), hilo);
                    return;
                }
            }
            oyente.fallo("no hay cámara delantera");
        } catch (CameraAccessException | SecurityException falla) {
            oyente.fallo(falla.getMessage());
        }
    }

    private CameraDevice.StateCallback alAbrir(List<Surface> destinos) {
        return new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice abierta) {
                if (cerrado) {
                    abierta.close();
                    return;
                }
                camara = abierta;
                try {
                    empezar(destinos);
                } catch (CameraAccessException falla) {
                    oyente.fallo(falla.getMessage());
                }
            }

            @Override
            public void onDisconnected(CameraDevice cual) {
                cual.close();
                oyente.fallo("la usó otra app");
            }

            @Override
            public void onError(CameraDevice cual, int error) {
                cual.close();
                oyente.fallo("error " + error);
            }
        };
    }

    @SuppressWarnings("deprecation") // createCaptureSession: la forma nueva pide Android 9.
    private void empezar(List<Surface> destinos) throws CameraAccessException {
        CaptureRequest.Builder pedido = camara.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
        destinos.forEach(pedido::addTarget);
        pedido.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, CUADROS);
        camara.createCaptureSession(destinos, new CameraCaptureSession.StateCallback() {
            @Override
            public void onConfigured(CameraCaptureSession sesion) {
                if (cerrado) {
                    return;
                }
                try {
                    sesion.setRepeatingRequest(pedido.build(), null, null);
                } catch (CameraAccessException | IllegalStateException falla) {
                    oyente.fallo(falla.getMessage());
                }
            }

            @Override
            public void onConfigureFailed(CameraCaptureSession sesion) {
                oyente.fallo("no aceptó la configuración");
            }
        }, hilo);
    }

    void cerrar() {
        cerrado = true;
        if (camara != null) {
            camara.close();
            camara = null;
        }
        if (lector != null) {
            lector.close();
        }
        FONDO.post(() -> {
            if (mirada != null) {
                mirada.cerrar();
                mirada = null;
            }
        });
    }
}
