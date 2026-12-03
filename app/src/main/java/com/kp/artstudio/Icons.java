package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Original line icons drawn in code on a 24x24 grid (no image assets needed). */
final class Icons extends Drawable {
    static final int CROP = 0, TOOLS = 1, ADJUST = 2, EFFECTS = 3, TEXT = 4, STICKER = 5, DRAW = 6, FRAME = 7,
            LAYERS = 8, UNDO = 9, REDO = 10, COMPARE = 11, EXPORT = 12, BACK = 13, OPEN = 14, NEW = 15,
            COLLAGE = 16, FIT = 17, CHECK = 18, CLOSE = 19, ROTATE = 20, EYE = 21, UP = 22, DOWN = 23,
            TRASH = 24, SHARE = 25, FLIP = 26;

    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Icons(int kind, int color) {
        this.kind = kind;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    void setColor(int color) {
        p.setColor(color);
        invalidateSelf();
    }

    @Override public int getIntrinsicWidth() { return 72; }
    @Override public int getIntrinsicHeight() { return 72; }

    @Override
    public void draw(Canvas c) {
        int w = getBounds().width(), h = getBounds().height();
        float s = Math.min(w, h) / 24f;
        c.save();
        c.translate(getBounds().left + (w - 24 * s) / 2f, getBounds().top + (h - 24 * s) / 2f);
        c.scale(s, s);
        path.reset();
        switch (kind) {
            case CROP:
                line(c, 6, 2, 6, 18); line(c, 6, 18, 22, 18); line(c, 2, 6, 18, 6); line(c, 18, 6, 18, 22);
                break;
            case TOOLS:
            case ROTATE:
                r.set(4, 4, 20, 20);
                c.drawArc(r, -60, 290, false, p);
                line(c, 17, 2, 18.5f, 6.2f); line(c, 18.5f, 6.2f, 14, 7);
                break;
            case ADJUST:
                line(c, 3, 7, 21, 7); line(c, 3, 17, 21, 17);
                fillCircle(c, 9, 7, 2.6f); fillCircle(c, 15, 17, 2.6f);
                break;
            case EFFECTS:
                star(c, 12, 12, 9, 3.6f);
                fillCircle(c, 19.5f, 4.5f, 1.2f);
                break;
            case TEXT:
                line(c, 5, 5, 19, 5); line(c, 12, 5, 12, 20); line(c, 9, 20, 15, 20);
                break;
            case STICKER:
                circle(c, 12, 12, 9);
                r.set(7.5f, 9, 16.5f, 17);
                c.drawArc(r, 20, 140, false, p);
                fillCircle(c, 9, 10, 1.1f); fillCircle(c, 15, 10, 1.1f);
                break;
            case DRAW:
                path.moveTo(4, 20); path.lineTo(5, 15.5f); path.lineTo(16, 4.5f); path.lineTo(19.5f, 8); path.lineTo(8.5f, 19); path.close();
                c.drawPath(path, p);
                line(c, 13.5f, 7, 17, 10.5f);
                break;
            case FRAME:
                rect(c, 3, 3, 21, 21, 2); rect(c, 7, 7, 17, 17, 1);
                break;
            case LAYERS:
                path.moveTo(12, 3); path.lineTo(21, 8); path.lineTo(12, 13); path.lineTo(3, 8); path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo(3, 12.5f); path.lineTo(12, 17.5f); path.lineTo(21, 12.5f);
                path.moveTo(3, 16.5f); path.lineTo(12, 21.5f); path.lineTo(21, 16.5f);
                c.drawPath(path, p);
                break;
            case UNDO:
                path.moveTo(9, 5); path.lineTo(4, 10); path.lineTo(9, 15);
                path.moveTo(4, 10); path.lineTo(14, 10); path.cubicTo(22, 10, 22, 20, 14, 20); path.lineTo(10, 20);
                c.drawPath(path, p);
                break;
            case REDO:
                path.moveTo(15, 5); path.lineTo(20, 10); path.lineTo(15, 15);
                path.moveTo(20, 10); path.lineTo(10, 10); path.cubicTo(2, 10, 2, 20, 10, 20); path.lineTo(14, 20);
                c.drawPath(path, p);
                break;
            case COMPARE:
                rect(c, 3, 5, 21, 19, 2); line(c, 12, 2, 12, 22);
                p.setStyle(Paint.Style.FILL);
                c.drawRect(3.9f, 5.9f, 12, 18.1f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case EXPORT:
                line(c, 12, 3, 12, 15); line(c, 7, 8, 12, 3); line(c, 17, 8, 12, 3);
                path.moveTo(4, 13); path.lineTo(4, 20); path.lineTo(20, 20); path.lineTo(20, 13);
                c.drawPath(path, p);
                break;
            case SHARE:
                fillCircle(c, 18, 5, 2.6f); fillCircle(c, 6, 12, 2.6f); fillCircle(c, 18, 19, 2.6f);
                line(c, 6, 12, 18, 5); line(c, 6, 12, 18, 19);
                break;
            case BACK:
                line(c, 15, 4, 7, 12); line(c, 7, 12, 15, 20);
                break;
            case OPEN:
                rect(c, 3, 4, 21, 20, 2);
                path.moveTo(3, 17); path.lineTo(9, 11); path.lineTo(13, 15); path.lineTo(16, 12); path.lineTo(21, 17);
                c.drawPath(path, p);
                fillCircle(c, 16, 8, 1.6f);
                break;
            case NEW:
                rect(c, 4, 3, 20, 21, 2); line(c, 12, 8, 12, 16); line(c, 8, 12, 16, 12);
                break;
            case COLLAGE:
                rect(c, 3, 3, 21, 21, 2); line(c, 12, 3, 12, 21); line(c, 12, 12, 21, 12);
                break;
            case FIT:
                rect(c, 3, 3, 21, 21, 2); rect(c, 7, 8, 17, 16, 1);
                break;
            case CHECK:
                line(c, 4, 12.5f, 9.5f, 18); line(c, 9.5f, 18, 20, 6);
                break;
            case CLOSE:
                line(c, 6, 6, 18, 18); line(c, 18, 6, 6, 18);
                break;
            case EYE:
                path.moveTo(2, 12); path.quadTo(12, 2, 22, 12); path.quadTo(12, 22, 2, 12); path.close();
                c.drawPath(path, p);
                fillCircle(c, 12, 12, 2.8f);
                break;
            case UP:
                line(c, 12, 20, 12, 4); line(c, 6, 10, 12, 4); line(c, 18, 10, 12, 4);
                break;
            case DOWN:
                line(c, 12, 4, 12, 20); line(c, 6, 14, 12, 20); line(c, 18, 14, 12, 20);
                break;
            case TRASH:
                line(c, 4, 6, 20, 6); line(c, 9, 6, 10, 3); line(c, 10, 3, 14, 3); line(c, 14, 3, 15, 6);
                path.moveTo(6, 6); path.lineTo(7, 21); path.lineTo(17, 21); path.lineTo(18, 6);
                c.drawPath(path, p);
                break;
            case FLIP:
                line(c, 12, 2, 12, 22);
                path.moveTo(9, 6); path.lineTo(3, 18); path.lineTo(9, 18); path.close();
                path.moveTo(15, 6); path.lineTo(21, 18); path.lineTo(15, 18); path.close();
                c.drawPath(path, p);
                break;
            default:
                circle(c, 12, 12, 8);
        }
        c.restore();
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) { c.drawLine(x1, y1, x2, y2, p); }
    private void circle(Canvas c, float x, float y, float rad) { c.drawCircle(x, y, rad, p); }

    private void fillCircle(Canvas c, float x, float y, float rad) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, rad, p);
        p.setStyle(Paint.Style.STROKE);
    }

    private void rect(Canvas c, float l, float t, float rr, float b, float rad) {
        r.set(l, t, rr, b);
        c.drawRoundRect(r, rad, rad, p);
    }

    private void star(Canvas c, float cx, float cy, float outer, float inner) {
        Path s = new Path();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i - Math.PI / 2;
            float rad = i % 2 == 0 ? outer : inner;
            float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
            if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
        }
        s.close();
        c.drawPath(s, p);
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
