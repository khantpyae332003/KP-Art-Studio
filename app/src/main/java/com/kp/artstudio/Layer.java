package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Matrix;

/**
 * An editable overlay that stays separate from the photo until it is merged or exported.
 * Content is drawn centred on the origin, then translated/rotated/scaled into image space.
 */
abstract class Layer {
    private static long nextId = 1;

    final long id;
    String name;
    float cx, cy;
    float scale = 1f;
    float rotation = 0f;
    float opacity = 1f;
    boolean flip;
    boolean visible = true;

    Layer(String name) {
        this.id = nextId++;
        this.name = name;
    }

    /** Copy constructor keeps the same id so selection survives undo snapshots. */
    Layer(Layer o) {
        this.id = o.id;
        this.name = o.name;
        this.cx = o.cx;
        this.cy = o.cy;
        this.scale = o.scale;
        this.rotation = o.rotation;
        this.opacity = o.opacity;
        this.flip = o.flip;
        this.visible = o.visible;
    }

    abstract float contentWidth();
    abstract float contentHeight();
    abstract void drawContent(Canvas c);
    abstract Layer copy();

    boolean transformable() { return true; }

    void draw(Canvas c) {
        if (!visible || opacity <= 0f) return;
        float w = contentWidth(), h = contentHeight();
        c.save();
        c.translate(cx, cy);
        c.rotate(rotation);
        c.scale(flip ? -scale : scale, scale);
        if (opacity < 1f) {
            float pad = Math.max(w, h) * 0.25f + 4;
            c.saveLayerAlpha(-w / 2f - pad, -h / 2f - pad, w / 2f + pad, h / 2f + pad, Math.round(opacity * 255));
        }
        drawContent(c);
        if (opacity < 1f) c.restore();
        c.restore();
    }

    /** Matrix from content space (centred at 0,0) to image space. */
    Matrix matrix() {
        Matrix m = new Matrix();
        m.setScale(flip ? -scale : scale, scale);
        m.postRotate(rotation);
        m.postTranslate(cx, cy);
        return m;
    }

    /** Four corners in image space: TL, TR, BR, BL. */
    float[] corners() {
        float w = contentWidth() / 2f, h = contentHeight() / 2f;
        float[] pts = {-w, -h, w, -h, w, h, -w, h};
        if (flip) { pts[0] = w; pts[2] = -w; pts[4] = -w; pts[6] = w; }
        matrix().mapPoints(pts);
        return pts;
    }

    boolean hit(float x, float y, float slop) {
        if (!visible) return false;
        Matrix inv = new Matrix();
        if (!matrix().invert(inv)) return false;
        float[] pt = {x, y};
        inv.mapPoints(pt);
        float s = slop / Math.max(0.01f, scale);
        return Math.abs(pt[0]) <= contentWidth() / 2f + s && Math.abs(pt[1]) <= contentHeight() / 2f + s;
    }

    /** Re-express this layer after the photo underneath was transformed by m (crop, rotate, flip, resize...). */
    void applyMatrix(Matrix m) {
        float[] v = new float[9];
        m.getValues(v);
        float a = v[Matrix.MSCALE_X], b = v[Matrix.MSKEW_X], c = v[Matrix.MSKEW_Y], d = v[Matrix.MSCALE_Y];
        float det = a * d - b * c;
        float k = (float) Math.sqrt(Math.abs(det));
        float[] pt = {cx, cy};
        m.mapPoints(pt);
        cx = pt[0];
        cy = pt[1];
        scale *= k;
        if (det >= 0) {
            float phi = (float) Math.toDegrees(Math.atan2(c, a));
            rotation = normalize(rotation + phi);
        } else {
            float phi = (float) Math.toDegrees(Math.atan2(-c, -a));
            rotation = normalize(phi - rotation);
            flip = !flip;
        }
    }

    static float normalize(float deg) {
        while (deg > 180) deg -= 360;
        while (deg < -180) deg += 360;
        return deg;
    }
}
