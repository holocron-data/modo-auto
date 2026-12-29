package ar.corsa.modoauto;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * Tacómetro, en la barra o flotante: un arco que se llena con la velocidad y el número grande en el centro. Abajo,
 * en chiquito, el límite de la calle; si no se sabe, no aparece.
 */
final class Velocimetro extends View implements Datos.Oyente {
    private static final float LADO_DP = 150;
    private static final int TOPE = 180;
    private static final int MARCA_CADA = 20;
    private static final float DESDE = 135;
    private static final float RECORRIDO = 270;

    private final Estilo estilo;
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animacion;
    private int velocidad = -1;
    private int limite;
    private float aguja;
    /** Se dibuja siempre de este tamaño y se achica entero. */
    private final int lado;

    Velocimetro(Context contexto, Estilo estilo) {
        super(contexto);
        this.estilo = estilo;
        lado = estilo.dp(LADO_DP);
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeCap(Paint.Cap.ROUND);
        letra.setTextAlign(Paint.Align.CENTER);
        letra.setFontFeatureSettings("tnum");
    }

    @Override
    protected void onMeasure(int ancho, int alto) {
        setMeasuredDimension(resolveSize(lado, ancho), resolveSize(lado, alto));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Datos.UNICO.escuchar(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        Datos.UNICO.dejar(this);
        if (animacion != null) {
            animacion.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    public void cambiaron() {
        if (limite != Datos.UNICO.limite) {
            limite = Datos.UNICO.limite;
            invalidate();
        }
        if (velocidad == Datos.UNICO.velocidad) {
            return;
        }
        velocidad = Datos.UNICO.velocidad;
        setContentDescription(velocidad < 0 ? "Sin señal de GPS" : velocidad + " km/h");
        if (animacion != null) {
            animacion.cancel();
        }
        // El GPS avisa una vez por segundo: el arco se desliza en vez de saltar.
        animacion = ValueAnimator.ofFloat(aguja, Math.max(0, Math.min(velocidad, TOPE)));
        animacion.setDuration(600);
        animacion.addUpdateListener(paso -> {
            aguja = (float) paso.getAnimatedValue();
            invalidate();
        });
        animacion.start();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas lienzo) {
        lienzo.scale(getWidth() / (float) lado, getHeight() / (float) lado);
        float centro = lado / 2f;
        relleno.setColor(estilo.fondo);
        lienzo.drawCircle(centro, centro, centro - estilo.dp(1), relleno);
        trazo.setStrokeWidth(estilo.dp(1));
        trazo.setColor(estilo.borde);
        lienzo.drawCircle(centro, centro, centro - estilo.dp(1), trazo);

        dibujarArco(lienzo, TOPE, estilo.borde);
        if (aguja > 0) {
            dibujarArco(lienzo, aguja, seExcede() ? Estilo.ROJO : estilo.acento);
        }
        dibujarMarcas(lienzo, centro);

        letra.setTypeface(Estilo.MEDIA);
        letra.setColor(velocidad < 0 ? estilo.tenue : seExcede() ? Estilo.ROJO : estilo.tinta);
        letra.setTextSize(estilo.dp(50));
        lienzo.drawText(velocidad < 0 ? "–" : String.valueOf(velocidad), centro, centro + estilo.dp(10), letra);
        letra.setColor(estilo.tenue);
        letra.setTextSize(estilo.dp(14));
        lienzo.drawText("km/h", centro, centro + estilo.dp(29), letra);
        if (limite > 0) {
            dibujarLimite(lienzo, centro);
        }
    }

    /** En el hueco que deja el arco abajo. */
    private void dibujarLimite(Canvas lienzo, float centro) {
        int color = seExcede() ? Estilo.ROJO : estilo.tinta;
        float y = centro + estilo.dp(53);
        trazo.setStrokeWidth(estilo.dp(2));
        trazo.setColor(color);
        lienzo.drawCircle(centro, y, estilo.dp(16), trazo);
        letra.setTypeface(Estilo.MEDIA);
        letra.setColor(color);
        letra.setTextSize(estilo.dp(limite < 100 ? 17 : 14));
        lienzo.drawText(String.valueOf(limite), centro, y + estilo.dp(limite < 100 ? 6 : 5), letra);
    }

    private boolean seExcede() {
        return limite > 0 && velocidad > limite;
    }

    private void dibujarArco(Canvas lienzo, float hasta, int color) {
        float borde = estilo.dp(11);
        trazo.setStrokeWidth(estilo.dp(7));
        trazo.setColor(color);
        lienzo.drawArc(borde, borde, lado - borde, lado - borde,
                DESDE, RECORRIDO * hasta / TOPE, false, trazo);
    }

    private void dibujarMarcas(Canvas lienzo, float centro) {
        trazo.setStrokeWidth(estilo.dp(1.5f));
        for (int marca = 0; marca <= TOPE; marca += MARCA_CADA) {
            trazo.setColor(velocidad >= 0 && marca <= aguja ? estilo.tinta : estilo.tenue);
            lienzo.save();
            lienzo.rotate(DESDE + RECORRIDO * marca / TOPE, centro, centro);
            lienzo.drawLine(lado - estilo.dp(24), centro, lado - estilo.dp(19), centro, trazo);
            lienzo.restore();
        }
    }
}
