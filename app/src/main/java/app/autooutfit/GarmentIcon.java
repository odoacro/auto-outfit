package app.autooutfit;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import app.autooutfit.Model.Cat;

import java.util.ArrayList;
import java.util.List;

/**
 * Silueta de una prenda según su tipo, rellena con el color de la prenda y perfilada con un color
 * que contrasta al menos 3:1 con el fondo. Las formas están en una caja de 48x48 y se escalan.
 * Generado desde una sola definición de formas; para cambiar una forma, cambia sus coordenadas aquí.
 */
public final class GarmentIcon extends Drawable {
    private static final float BOX = 48f;

    private final Path body = new Path();
    private final List<Path> details = new ArrayList<>();
    private final Path scaledBody = new Path();
    private final List<Path> scaledDetails = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GarmentIcon(Cat cat, int rgb, int edgeColor) {
        build(cat);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFF000000 | rgb);
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(edgeColor);
        edge.setStrokeJoin(Paint.Join.ROUND);
        edge.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < details.size(); i++) scaledDetails.add(new Path());
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float scale = Math.min(b.width(), b.height()) / BOX;
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(b.left + (b.width() - BOX * scale) / 2f, b.top + (b.height() - BOX * scale) / 2f);
        body.transform(m, scaledBody);
        for (int i = 0; i < details.size(); i++) details.get(i).transform(m, scaledDetails.get(i));
        edge.setStrokeWidth(Math.max(1.5f, 1.5f * scale));
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawPath(scaledBody, fill);
        canvas.drawPath(scaledBody, edge);
        for (Path p : scaledDetails) canvas.drawPath(p, edge);
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        edge.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
        edge.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    private Path detail() {
        Path p = new Path();
        details.add(p);
        return p;
    }

    private void build(Cat cat) {
        Path b = body;
        Path d;
        switch (cat) {
            case CAMISETA:
                b.moveTo(16f, 8f);
                b.lineTo(20f, 8f);
                b.quadTo(24f, 12f, 28f, 8f);
                b.lineTo(32f, 8f);
                b.lineTo(42f, 15f);
                b.lineTo(38f, 22f);
                b.lineTo(34f, 20f);
                b.lineTo(34f, 41f);
                b.lineTo(14f, 41f);
                b.lineTo(14f, 20f);
                b.lineTo(10f, 22f);
                b.lineTo(6f, 15f);
                b.close();
                d = detail();
                d.moveTo(20f, 8f);
                d.quadTo(24f, 13f, 28f, 8f);
                break;
            case CAMISA:
                b.moveTo(17f, 7f);
                b.lineTo(21f, 6f);
                b.lineTo(24f, 10f);
                b.lineTo(27f, 6f);
                b.lineTo(31f, 7f);
                b.lineTo(38f, 12f);
                b.lineTo(41f, 34f);
                b.lineTo(37f, 35f);
                b.lineTo(34f, 19f);
                b.lineTo(34f, 42f);
                b.lineTo(14f, 42f);
                b.lineTo(14f, 19f);
                b.lineTo(11f, 35f);
                b.lineTo(7f, 34f);
                b.lineTo(10f, 12f);
                b.close();
                d = detail();
                d.moveTo(21f, 6f);
                d.lineTo(24f, 13f);
                d.lineTo(27f, 6f);
                d = detail();
                d.moveTo(24f, 13f);
                d.lineTo(24f, 42f);
                break;
            case JERSEY:
                b.moveTo(18f, 8f);
                b.quadTo(24f, 13f, 30f, 8f);
                b.lineTo(37f, 11f);
                b.lineTo(42f, 33f);
                b.lineTo(37f, 35f);
                b.lineTo(34f, 21f);
                b.lineTo(34f, 41f);
                b.lineTo(14f, 41f);
                b.lineTo(14f, 21f);
                b.lineTo(11f, 35f);
                b.lineTo(6f, 33f);
                b.lineTo(11f, 11f);
                b.close();
                d = detail();
                d.moveTo(18f, 8f);
                d.quadTo(24f, 15f, 30f, 8f);
                d = detail();
                d.moveTo(14f, 37f);
                d.lineTo(34f, 37f);
                break;
            case PANTALON:
                b.moveTo(14f, 6f);
                b.lineTo(34f, 6f);
                b.lineTo(36f, 43f);
                b.lineTo(27f, 43f);
                b.lineTo(24f, 17f);
                b.lineTo(21f, 43f);
                b.lineTo(12f, 43f);
                b.close();
                d = detail();
                d.moveTo(14f, 10f);
                d.lineTo(34f, 10f);
                break;
            case CHAQUETA:
                b.moveTo(16f, 7f);
                b.lineTo(21f, 6f);
                b.lineTo(24f, 9f);
                b.lineTo(27f, 6f);
                b.lineTo(32f, 7f);
                b.lineTo(39f, 12f);
                b.lineTo(42f, 36f);
                b.lineTo(37f, 37f);
                b.lineTo(35f, 21f);
                b.lineTo(35f, 43f);
                b.lineTo(13f, 43f);
                b.lineTo(13f, 21f);
                b.lineTo(11f, 37f);
                b.lineTo(6f, 36f);
                b.lineTo(9f, 12f);
                b.close();
                d = detail();
                d.moveTo(24f, 9f);
                d.lineTo(24f, 43f);
                d = detail();
                d.moveTo(16f, 16f);
                d.lineTo(21f, 16f);
                d.lineTo(21f, 21f);
                d.lineTo(16f, 21f);
                d.close();
                d = detail();
                d.moveTo(27f, 16f);
                d.lineTo(32f, 16f);
                d.lineTo(32f, 21f);
                d.lineTo(27f, 21f);
                d.close();
                d = detail();
                d.moveTo(15f, 30f);
                d.lineTo(21f, 30f);
                d.lineTo(21f, 37f);
                d.lineTo(15f, 37f);
                d.close();
                d = detail();
                d.moveTo(27f, 30f);
                d.lineTo(33f, 30f);
                d.lineTo(33f, 37f);
                d.lineTo(27f, 37f);
                d.close();
                break;
            case AMERICANA:
                b.moveTo(16f, 7f);
                b.lineTo(21f, 6f);
                b.lineTo(24f, 10f);
                b.lineTo(27f, 6f);
                b.lineTo(32f, 7f);
                b.lineTo(39f, 12f);
                b.lineTo(42f, 36f);
                b.lineTo(37f, 37f);
                b.lineTo(35f, 21f);
                b.lineTo(35f, 43f);
                b.lineTo(13f, 43f);
                b.lineTo(13f, 21f);
                b.lineTo(11f, 37f);
                b.lineTo(6f, 36f);
                b.lineTo(9f, 12f);
                b.close();
                d = detail();
                d.moveTo(20f, 7f);
                d.lineTo(22f, 16f);
                d.lineTo(20f, 18f);
                d.lineTo(24f, 28f);
                d.lineTo(28f, 18f);
                d.lineTo(26f, 16f);
                d.lineTo(28f, 7f);
                d = detail();
                d.moveTo(24f, 28f);
                d.lineTo(24f, 43f);
                d = detail();
                d.moveTo(15f, 33f);
                d.lineTo(20f, 33f);
                break;
            case CALZADO:
                b.moveTo(6f, 30f);
                b.quadTo(6f, 21f, 13f, 21f);
                b.lineTo(20f, 21f);
                b.quadTo(24f, 26f, 31f, 27f);
                b.lineTo(38f, 28f);
                b.quadTo(43f, 29f, 43f, 34f);
                b.lineTo(43f, 38f);
                b.lineTo(6f, 38f);
                b.close();
                d = detail();
                d.moveTo(6f, 34f);
                d.lineTo(43f, 34f);
                d = detail();
                d.moveTo(18f, 24f);
                d.lineTo(21f, 27f);
                d = detail();
                d.moveTo(22f, 24f);
                d.lineTo(25f, 27f);
                break;
            case TIRANTES:
                b.moveTo(13f, 5f);
                b.lineTo(18f, 5f);
                b.lineTo(23f, 42f);
                b.lineTo(18f, 42f);
                b.close();
                b.moveTo(30f, 5f);
                b.lineTo(35f, 5f);
                b.lineTo(30f, 42f);
                b.lineTo(25f, 42f);
                b.close();
                d = detail();
                d.moveTo(15f, 13f);
                d.lineTo(19f, 13f);
                d = detail();
                d.moveTo(29f, 13f);
                d.lineTo(33f, 13f);
                break;
            case CINTURON:
                b.moveTo(4f, 20f);
                b.lineTo(44f, 20f);
                b.lineTo(44f, 28f);
                b.lineTo(4f, 28f);
                b.close();
                d = detail();
                d.moveTo(15f, 16f);
                d.lineTo(24f, 16f);
                d.lineTo(24f, 32f);
                d.lineTo(15f, 32f);
                d.close();
                d = detail();
                d.moveTo(18f, 24f);
                d.lineTo(30f, 24f);
                break;
            case ABRIGO:
                b.moveTo(16f, 4f);
                b.lineTo(21f, 3f);
                b.lineTo(24f, 7f);
                b.lineTo(27f, 3f);
                b.lineTo(32f, 4f);
                b.lineTo(39f, 9f);
                b.lineTo(42f, 32f);
                b.lineTo(37f, 33f);
                b.lineTo(35f, 18f);
                b.lineTo(36f, 45f);
                b.lineTo(12f, 45f);
                b.lineTo(13f, 18f);
                b.lineTo(11f, 33f);
                b.lineTo(6f, 32f);
                b.lineTo(9f, 9f);
                b.close();
                d = detail();
                d.moveTo(20f, 4f);
                d.lineTo(22f, 12f);
                d.lineTo(20f, 14f);
                d.lineTo(25f, 24f);
                d.lineTo(28f, 14f);
                d.lineTo(26f, 12f);
                d.lineTo(28f, 4f);
                d = detail();
                d.moveTo(25f, 24f);
                d.lineTo(25f, 45f);
                d = detail();
                d.moveTo(21f, 28f);
                d.lineTo(21f, 28.5f);
                d = detail();
                d.moveTo(21f, 34f);
                d.lineTo(21f, 34.5f);
                break;
            case IMPERMEABLE:
                b.moveTo(17f, 10f);
                b.quadTo(17f, 3f, 24f, 3f);
                b.quadTo(31f, 3f, 31f, 10f);
                b.lineTo(38f, 13f);
                b.lineTo(42f, 35f);
                b.lineTo(37f, 36f);
                b.lineTo(35f, 21f);
                b.lineTo(35f, 43f);
                b.lineTo(13f, 43f);
                b.lineTo(13f, 21f);
                b.lineTo(11f, 36f);
                b.lineTo(6f, 35f);
                b.lineTo(10f, 13f);
                b.close();
                d = detail();
                d.moveTo(19f, 11f);
                d.quadTo(24f, 6f, 29f, 11f);
                d = detail();
                d.moveTo(24f, 12f);
                d.lineTo(24f, 43f);
                d = detail();
                d.moveTo(15f, 31f);
                d.lineTo(21f, 31f);
                d = detail();
                d.moveTo(27f, 31f);
                d.lineTo(33f, 31f);
                break;
            case SOMBRERO:
                b.moveTo(6f, 27f);
                b.quadTo(6f, 16f, 24f, 15f);
                b.quadTo(42f, 16f, 42f, 27f);
                b.quadTo(42f, 32f, 24f, 32f);
                b.quadTo(6f, 32f, 6f, 27f);
                b.close();
                d = detail();
                d.moveTo(24f, 15f);
                d.lineTo(24f, 11f);
                d = detail();
                d.moveTo(9f, 28f);
                d.quadTo(24f, 31f, 39f, 28f);
                break;
            case CASA:
                b.moveTo(18f, 6f);
                b.lineTo(30f, 6f);
                b.lineTo(37f, 11f);
                b.lineTo(42f, 33f);
                b.lineTo(37f, 35f);
                b.lineTo(34f, 21f);
                b.lineTo(34f, 41f);
                b.lineTo(14f, 41f);
                b.lineTo(14f, 21f);
                b.lineTo(11f, 35f);
                b.lineTo(6f, 33f);
                b.lineTo(11f, 11f);
                b.close();
                d = detail();
                d.moveTo(24f, 6f);
                d.lineTo(24f, 41f);
                d = detail();
                d.moveTo(18f, 6f);
                d.lineTo(18f, 10f);
                d.lineTo(30f, 10f);
                d.lineTo(30f, 6f);
                break;
            default:
                throw new IllegalArgumentException("Tipo de prenda sin silueta: " + cat);
        }
    }
}
