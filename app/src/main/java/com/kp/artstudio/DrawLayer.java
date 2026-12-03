package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import java.util.ArrayList;

/** A separate drawing layer kept as vector strokes, so the eraser only affects this layer and undo is cheap. */
final class DrawLayer extends Layer {
    static final int BRUSH = 0, ERASER = 1, LINE = 2, RECT = 3, CIRCLE = 4, ARROW = 5;

    static final class Stroke {
        final int tool;
        final int color;
        final int alpha;
        float width;
        final Path path;
        float x0, y0, x1, y1;

        Stroke(int tool, int color, int alpha, float width) {
            this.tool = tool; this.color = color; this.alpha = alpha; this.width = width;
            this.path = new Path();
        }

        Stroke(Stroke o) {
            tool = o.tool; color = o.color; alpha = o.alpha; width = o.width;
            path = new Path(o.path);
            x0 = o.x0; y0 = o.y0; x1 = o.x1; y1 = o.y1;
        }

        /** Rebuilds the path for shape tools from the drag start/end points. */
        void buildShape() {
            path.reset();
            switch (tool) {
                case LINE:
                    path.moveTo(x0, y0); path.lineTo(x1, y1);
                    break;
                case RECT:
                    path.addRect(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), Path.Direction.CW);
                    break;
                case CIRCLE:
                    path.addOval(new RectF(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1)), Path.Direction.CW);
                    break;
                case ARROW: {
                    path.moveTo(x0, y0); path.lineTo(x1, y1);
                    double ang = Math.atan2(y1 - y0, x1 - x0);
                    float head = Math.max(width * 3f, (float) Math.hypot(x1 - x0, y1 - y0) * 0.18f);
                    for (int s = -1; s <= 1; s += 2) {
                        double a = ang + Math.PI + s * Math.PI / 7;
                        path.moveTo(x1, y1);
                        path.lineTo(x1 + (float) Math.cos(a) * head, y1 + (float) Math.sin(a) * head);
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }

    final ArrayList<Stroke> strokes = new ArrayList<>();
    transient Stroke pending;
    float width, height;
    private final transient Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    DrawLayer(String name, float width, float height) {
        super(name);
        this.width = width;
        this.height = height;
    }

    private DrawLayer(DrawLayer o) {
        super(o);
        width = o.width;
        height = o.height;
        for (Stroke s : o.strokes) strokes.add(new Stroke(s));
    }

    @Override Layer copy() { return new DrawLayer(this); }
    @Override boolean transformable() { return false; }
    @Override float contentWidth() { return width; }
    @Override float contentHeight() { return height; }
    @Override boolean hit(float x, float y, float slop) { return false; }

    @Override
    void draw(Canvas c) {
        if (!visible || opacity <= 0f) return;
        c.saveLayerAlpha(0, 0, width, height, Math.round(opacity * 255));
        for (Stroke s : strokes) drawStroke(c, s);
        if (pending != null) drawStroke(c, pending);
        c.restore();
    }

    @Override void drawContent(Canvas c) { /* drawn directly in image space by draw() */ }

    private void drawStroke(Canvas c, Stroke s) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(s.width);
        if (s.tool == ERASER) {
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            paint.setColor(0xff000000);
        } else {
            paint.setXfermode(null);
            paint.setColor(s.color);
            paint.setAlpha(s.alpha);
        }
        c.drawPath(s.path, paint);
        paint.setXfermode(null);
    }

    @Override
    void applyMatrix(Matrix m) {
        float[] v = new float[9];
        m.getValues(v);
        float k = (float) Math.sqrt(Math.abs(v[Matrix.MSCALE_X] * v[Matrix.MSCALE_Y] - v[Matrix.MSKEW_X] * v[Matrix.MSKEW_Y]));
        for (Stroke s : strokes) {
            s.path.transform(m);
            s.width *= k;
        }
    }

    void setSize(float w, float h) {
        width = w;
        height = h;
    }
}
