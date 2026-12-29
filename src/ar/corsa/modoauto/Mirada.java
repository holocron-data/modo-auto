package ar.corsa.modoauto;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.Image;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Cuánto baja la cabeza respecto de los hombros, con el detector de Google adentro de la tablet: a diferencia de una
 * cara, sigue viendo la cabeza cuando se agacha. Usar siempre desde un mismo hilo.
 */
final class Mirada {
    /** De 0 a 1. Con el 0,5 de fábrica cuesta más con poca luz. */
    private static final float SEGURIDAD = 0.3f;
    /** Los hombros se tienen que ver claro: son la referencia. */
    private static final float HOMBROS_CLAROS = 0.5f;
    private static final int NARIZ = 0;
    private static final int HOMBRO_A = 11;
    private static final int HOMBRO_B = 12;

    private final PoseLandmarker detector;
    private int[] puntos;
    private byte[] fila;
    private Bitmap gris;

    Mirada(Context contexto) {
        detector = PoseLandmarker.createFromOptions(contexto, PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(SEGURIDAD)
                .setMinPosePresenceConfidence(SEGURIDAD)
                .setMinTrackingConfidence(SEGURIDAD)
                .build());
    }

    /** Cuánto queda la nariz por encima de los hombros, en centésimas del alto de la imagen; null si no se ve claro. */
    Float mirar(Image imagen, boolean alReves, long ahora) {
        List<List<NormalizedLandmark>> gente = detector.detectForVideo(
                new BitmapImageBuilder(enGris(imagen, alReves)).build(), ahora).landmarks();
        if (gente.isEmpty()) {
            return null;
        }
        List<NormalizedLandmark> cuerpo = gente.get(0);
        NormalizedLandmark a = cuerpo.get(HOMBRO_A);
        NormalizedLandmark b = cuerpo.get(HOMBRO_B);
        float claros = Math.min(a.visibility().orElse(0f), b.visibility().orElse(0f));
        // Fuera de la imagen los inventa.
        boolean adentro = Math.max(a.y(), b.y()) <= 1;
        return claros < HOMBROS_CLAROS || !adentro ? null : ((a.y() + b.y()) / 2 - cuerpo.get(NARIZ).y()) * 100;
    }

    /** Alcanza con el brillo: convertir el color costaría tiempo y no mejora nada. */
    private Bitmap enGris(Image imagen, boolean alReves) {
        int ancho = imagen.getWidth();
        int alto = imagen.getHeight();
        if (gris == null) {
            gris = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888);
            puntos = new int[ancho * alto];
            fila = new byte[ancho];
        }
        Image.Plane brillo = imagen.getPlanes()[0];
        ByteBuffer datos = brillo.getBuffer();
        for (int y = 0; y < alto; y++) {
            datos.position(y * brillo.getRowStride());
            datos.get(fila, 0, ancho);
            for (int x = 0; x < ancho; x++) {
                int claro = fila[x] & 0xFF;
                int donde = y * ancho + x;
                puntos[alReves ? puntos.length - 1 - donde : donde] = 0xFF000000 | claro << 16 | claro << 8 | claro;
            }
        }
        gris.setPixels(puntos, 0, ancho, 0, 0, ancho, alto);
        return gris;
    }

    void cerrar() {
        detector.close();
    }
}
