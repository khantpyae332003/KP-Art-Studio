package com.kp.artstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

/**
 * The editing canvas: shows the photo with its layers, pinch-zoom/pan, layer gestures (drag, pinch,
 * rotate/scale handle, delete handle), drawing strokes and the crop box with handles.
 */
final class EditorView extends View {
    static final int MODE_LAYERS = 0, MODE_CROP = 1, MODE_DRAW = 2, MODE_VIEW = 3;

    interface Listener {
        void onLayerSelected(Layer layer);
        /** Called once before a gesture first changes something, so the activity can record undo. */
        void onBeforeEdit();
        void onLayerEdited(Layer layer);
        void onLayerDoubleTap(Layer layer);
        void onDeleteLayer(Layer layer);
    }

    private Listener listener;
    private Bitmap base, original, preview;
    private int previewW, previewH;
    private boolean previewHidesLayers;
    private boolean comparing;
    private List<Layer> layers;
    private Layer selected;
    private int mode = MODE_LAYERS;

    private final Matrix fit = new Matrix(), user = new Matrix(), view = new Matrix(), inverse = new Matrix();
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint();
    private final Paint checker = new Paint();
    private final float density;

    // crop
    final RectF crop = new RectF();
    private float cropRatio = 0f; // 0 = free
    private int cropHandle = -1;
    private final RectF cropStart = new RectF();

    // draw
    DrawLayer drawTarget;
    int drawTool = DrawLayer.BRUSH;
    int drawColor = Color.WHITE;
    int drawAlpha = 255;
    float drawSize = 12f;

    // touch state
    private static final int T_NONE = 0, T_DRAG = 1, T_HANDLE = 2, T_LAYER_PINCH = 3, T_VIEW_PINCH = 4, T_PAN = 5, T_CROP = 6, T_DRAW = 7;
    private int touch = T_NONE;
    private boolean moved, editNotified;
    private float lastX, lastY, downX, downY;
    private float startDist, startAngle, startScale, startRotation;
    private final Matrix startUser = new Matrix();
    private float startMidX, startMidY;
    private final GestureDetector gestures;

    EditorView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(1.5f * density);
        boxPaint.setColor(Ui.ACCENT);
        boxPaint.setPathEffect(new DashPathEffect(new float[]{6 * density, 4 * density}, 0));
        handlePaint.setColor(Color.WHITE);
        shade.setColor(0x99000000);
        Bitmap ch = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        ch.setPixel(0, 0, 0xff2a2c38); ch.setPixel(1, 1, 0xff2a2c38);
        ch.setPixel(1, 0, 0xff1f2029); ch.setPixel(0, 1, 0xff1f2029);
        BitmapShader bs = new BitmapShader(ch, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix sm = new Matrix();
        sm.setScale(8 * density, 8 * density);
        bs.setLocalMatrix(sm);
        checker.setShader(bs);
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (mode == MODE_VIEW) { user.reset(); updateMatrix(); invalidate(); return true; }
                if (mode != MODE_LAYERS) return false;
                Layer hit = hitTest(e.getX(), e.getY());
                if (hit != null) { if (listener != null) listener.onLayerDoubleTap(hit); }
                else { user.reset(); updateMatrix(); invalidate(); }
                return true;
            }
        });
        setContentDescription(c.getString(R.string.canvas_description));
    }

    void setListener(Listener l) { listener = l; }

    void setImage(Bitmap base, List<Layer> layers) {
        boolean sizeChanged = this.base == null || base == null || this.base.getWidth() != base.getWidth() || this.base.getHeight() != base.getHeight();
        this.base = base;
        this.layers = layers;
        if (selected != null && !layers.contains(selected)) selected = null;
        if (sizeChanged) user.reset();
        updateMatrix();
        invalidate();
    }

    void setOriginal(Bitmap b) { original = b; }
    Bitmap getBase() { return base; }

    void setPreview(Bitmap p, int logicalW, int logicalH, boolean hideLayers) {
        preview = p;
        previewW = logicalW;
        previewH = logicalH;
        previewHidesLayers = hideLayers;
        updateMatrix();
        invalidate();
    }

    void clearPreview() {
        if (preview == null) return;
        preview = null;
        updateMatrix();
        invalidate();
    }

    void setComparing(boolean on) {
        comparing = on;
        invalidate();
    }

    void setMode(int m) {
        mode = m;
        touch = T_NONE;
        if (m == MODE_CROP) setCropRatio(cropRatio);
        invalidate();
    }

    int getMode() { return mode; }

    Layer getSelected() { return selected; }

    void select(Layer l) {
        if (selected == l) return;
        selected = l;
        invalidate();
        if (listener != null) listener.onLayerSelected(l);
    }

    // ------------------------------------------------------------------ geometry
    private float contentW() { return preview != null ? previewW : base == null ? 1 : base.getWidth(); }
    private float contentH() { return preview != null ? previewH : base == null ? 1 : base.getHeight(); }

    private void updateMatrix() {
        if (getWidth() == 0 || base == null) return;
        float pad = 12 * density;
        float cw = contentW(), ch = contentH();
        float s = Math.min((getWidth() - 2 * pad) / cw, (getHeight() - 2 * pad) / ch);
        fit.setScale(s, s);
        fit.postTranslate((getWidth() - cw * s) / 2f, (getHeight() - ch * s) / 2f);
        view.set(fit);
        view.postConcat(user);
        view.invert(inverse);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        updateMatrix();
    }

    private float viewScale() {
        float[] v = new float[9];
        view.getValues(v);
        return (float) Math.hypot(v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y]);
    }

    private float[] toImage(float x, float y) {
        float[] p = {x, y};
        inverse.mapPoints(p);
        return p;
    }

    private float[] toScreen(float[] pts) {
        float[] out = pts.clone();
        view.mapPoints(out);
        return out;
    }

    // ------------------------------------------------------------------ drawing
    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Ui.BG);
        if (base == null) return;
        float cw = contentW(), ch = contentH();
        RectF content = new RectF(0, 0, cw, ch);
        c.save();
        c.concat(view);
        c.drawRect(content, checker);
        c.clipRect(content);
        if (comparing && original != null) {
            float s = Math.min(cw / original.getWidth(), ch / original.getHeight());
            float ow = original.getWidth() * s, oh = original.getHeight() * s;
            c.drawBitmap(original, null, new RectF((cw - ow) / 2f, (ch - oh) / 2f, (cw + ow) / 2f, (ch + oh) / 2f), bmpPaint);
        } else {
            if (preview != null) c.drawBitmap(preview, null, content, bmpPaint);
            else c.drawBitmap(base, 0, 0, bmpPaint);
            if (layers != null && !(preview != null && previewHidesLayers)) {
                for (Layer l : layers) l.draw(c);
            }
        }
        c.restore();
        if (comparing) return;
        if (mode == MODE_CROP) drawCrop(c);
        else if (mode == MODE_LAYERS && selected != null && selected.transformable() && selected.visible && preview == null) drawSelection(c);
    }

    private void drawSelection(Canvas c) {
        float[] p = toScreen(selected.corners());
        Path path = new Path();
        path.moveTo(p[0], p[1]);
        path.lineTo(p[2], p[3]);
        path.lineTo(p[4], p[5]);
        path.lineTo(p[6], p[7]);
        path.close();
        c.drawPath(path, boxPaint);
        float r = 11 * density;
        // delete handle (top-left)
        handlePaint.setColor(Ui.DANGER);
        c.drawCircle(p[0], p[1], r, handlePaint);
        handlePaint.setColor(Color.WHITE);
        handlePaint.setStrokeWidth(2 * density);
        float k = r * 0.42f;
        c.drawLine(p[0] - k, p[1] - k, p[0] + k, p[1] + k, handlePaint);
        c.drawLine(p[0] + k, p[1] - k, p[0] - k, p[1] + k, handlePaint);
        // rotate + scale handle (bottom-right)
        handlePaint.setColor(Ui.ACCENT);
        c.drawCircle(p[4], p[5], r, handlePaint);
        handlePaint.setColor(Color.WHITE);
        handlePaint.setStyle(Paint.Style.STROKE);
        c.drawArc(new RectF(p[4] - r * 0.5f, p[5] - r * 0.5f, p[4] + r * 0.5f, p[5] + r * 0.5f), 0, 270, false, handlePaint);
        handlePaint.setStyle(Paint.Style.FILL);
    }

    private void drawCrop(Canvas c) {
        float[] p = toScreen(new float[]{crop.left, crop.top, crop.right, crop.bottom});
        RectF r = new RectF(p[0], p[1], p[2], p[3]);
        c.save();
        c.clipOutRect(r);
        c.drawRect(0, 0, getWidth(), getHeight(), shade);
        c.restore();
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(0x88ffffff);
        line.setStrokeWidth(density);
        for (int i = 1; i < 3; i++) {
            float x = r.left + r.width() * i / 3f, y = r.top + r.height() * i / 3f;
            c.drawLine(x, r.top, x, r.bottom, line);
            c.drawLine(r.left, y, r.right, y, line);
        }
        line.setColor(Color.WHITE);
        line.setStrokeWidth(2 * density);
        c.drawRect(r, line);
        float len = 18 * density;
        line.setStrokeWidth(4 * density);
        float[][] cs = {{r.left, r.top, 1, 1}, {r.right, r.top, -1, 1}, {r.right, r.bottom, -1, -1}, {r.left, r.bottom, 1, -1}};
        for (float[] q : cs) {
            c.drawLine(q[0], q[1], q[0] + len * q[2], q[1], line);
            c.drawLine(q[0], q[1], q[0], q[1] + len * q[3], line);
        }
        float hl = 10 * density;
        c.drawLine(r.centerX() - hl, r.top, r.centerX() + hl, r.top, line);
        c.drawLine(r.centerX() - hl, r.bottom, r.centerX() + hl, r.bottom, line);
        c.drawLine(r.left, r.centerY() - hl, r.left, r.centerY() + hl, line);
        c.drawLine(r.right, r.centerY() - hl, r.right, r.centerY() + hl, line);
    }

    // ------------------------------------------------------------------ crop
    /** ratio: 0 free, otherwise width/height. Resets the box to the largest centred box of that ratio. */
    void setCropRatio(float ratio) {
        cropRatio = ratio;
        if (base == null) return;
        float w = base.getWidth(), h = base.getHeight();
        if (ratio <= 0) {
            crop.set(0, 0, w, h);
        } else {
            float cw = w, ch = w / ratio;
            if (ch > h) { ch = h; cw = h * ratio; }
            crop.set((w - cw) / 2f, (h - ch) / 2f, (w + cw) / 2f, (h + ch) / 2f);
        }
        invalidate();
    }

    private int cropHandleAt(float x, float y) {
        float[] p = toScreen(new float[]{crop.left, crop.top, crop.right, crop.bottom});
        float t = 28 * density;
        boolean nl = Math.abs(x - p[0]) < t, nr = Math.abs(x - p[2]) < t, nt = Math.abs(y - p[1]) < t, nb = Math.abs(y - p[3]) < t;
        boolean inX = x > p[0] - t && x < p[2] + t, inY = y > p[1] - t && y < p[3] + t;
        if (nl && nt) return 0;
        if (nr && nt) return 1;
        if (nr && nb) return 2;
        if (nl && nb) return 3;
        if (nt && inX && Math.abs(x - (p[0] + p[2]) / 2) < (p[2] - p[0]) / 2) return 4;
        if (nr && inY) return 5;
        if (nb && inX) return 6;
        if (nl && inY) return 7;
        if (x > p[0] && x < p[2] && y > p[1] && y < p[3]) return 8;
        return -1;
    }

    private void dragCrop(float ix, float iy) {
        float W = base.getWidth(), H = base.getHeight();
        float min = Math.max(16f, Math.min(W, H) * 0.05f);
        RectF s = cropStart;
        if (cropHandle == 8) {
            float dx = ix - downImg[0], dy = iy - downImg[1];
            dx = Math.max(-s.left, Math.min(W - s.right, dx));
            dy = Math.max(-s.top, Math.min(H - s.bottom, dy));
            crop.set(s.left + dx, s.top + dy, s.right + dx, s.bottom + dy);
            return;
        }
        int[] sx = {-1, 1, 1, -1, 0, 1, 0, -1};
        int[] sy = {-1, -1, 1, 1, -1, 0, 1, 0};
        int hx = sx[cropHandle], hy = sy[cropHandle];
        float left = s.left, right = s.right, top = s.top, bottom = s.bottom;
        if (hx < 0) left = Math.max(0, Math.min(ix, right - min));
        if (hx > 0) right = Math.min(W, Math.max(ix, left + min));
        if (hy < 0) top = Math.max(0, Math.min(iy, bottom - min));
        if (hy > 0) bottom = Math.min(H, Math.max(iy, top + min));
        if (cropRatio > 0) {
            float w = right - left, h = bottom - top;
            if (hx != 0 && hy != 0) { if (w / h > cropRatio) w = h * cropRatio; else h = w / cropRatio; }
            else if (hx != 0) h = w / cropRatio;
            else w = h * cropRatio;
            float cx = s.centerX(), cy = s.centerY();
            float maxW = hx > 0 ? W - s.left : hx < 0 ? s.right : 2 * Math.min(cx, W - cx);
            float maxH = hy > 0 ? H - s.top : hy < 0 ? s.bottom : 2 * Math.min(cy, H - cy);
            if (w > maxW) { w = maxW; h = w / cropRatio; }
            if (h > maxH) { h = maxH; w = h * cropRatio; }
            if (hx > 0) { left = s.left; right = left + w; } else if (hx < 0) { right = s.right; left = right - w; } else { left = cx - w / 2; right = cx + w / 2; }
            if (hy > 0) { top = s.top; bottom = top + h; } else if (hy < 0) { bottom = s.bottom; top = bottom - h; } else { top = cy - h / 2; bottom = cy + h / 2; }
        }
        crop.set(left, top, right, bottom);
    }

    // ------------------------------------------------------------------ touch
    private float[] downImg = {0, 0};

    private Layer hitTest(float x, float y) {
        if (layers == null) return null;
        float[] p = toImage(x, y);
        float slop = 6 * density / Math.max(0.001f, viewScale());
        for (int i = layers.size() - 1; i >= 0; i--) {
            Layer l = layers.get(i);
            if (l.transformable() && l.hit(p[0], p[1], slop)) return l;
        }
        return null;
    }

    private void notifyEdit() {
        if (!editNotified) {
            editNotified = true;
            if (listener != null) listener.onBeforeEdit();
        }
    }

    private void startViewPinch(MotionEvent e) {
        touch = T_VIEW_PINCH;
        startDist = Math.max(1f, spacing(e));
        startMidX = (e.getX(0) + e.getX(1)) / 2f;
        startMidY = (e.getY(0) + e.getY(1)) / 2f;
        startUser.set(user);
    }

    private void moveViewPinch(MotionEvent e) {
        float f = spacing(e) / startDist;
        float[] v = new float[9];
        startUser.getValues(v);
        float cur = v[Matrix.MSCALE_X];
        float target = Math.max(0.5f, Math.min(10f, cur * f));
        f = target / cur;
        float mx = (e.getX(0) + e.getX(1)) / 2f, my = (e.getY(0) + e.getY(1)) / 2f;
        user.set(startUser);
        user.postScale(f, f, startMidX, startMidY);
        user.postTranslate(mx - startMidX, my - startMidY);
        updateMatrix();
        invalidate();
    }

    private static float spacing(MotionEvent e) {
        return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
    }

    private static float angle(MotionEvent e) {
        return (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (base == null || comparing) return true;
        if (mode == MODE_LAYERS || mode == MODE_VIEW) gestures.onTouchEvent(e);
        int action = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                moved = false;
                editNotified = false;
                downX = lastX = x;
                downY = lastY = y;
                downImg = toImage(x, y);
                onDown(x, y);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2) onSecondPointer(e);
                break;
            case MotionEvent.ACTION_MOVE:
                onMove(e, x, y);
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (touch == T_VIEW_PINCH || touch == T_LAYER_PINCH) {
                    if (touch == T_LAYER_PINCH && moved && listener != null) listener.onLayerEdited(selected);
                    touch = T_NONE;
                }
                break;
            case MotionEvent.ACTION_UP:
                onUp(x, y);
                if (!moved) performClick();
                touch = T_NONE;
                break;
            case MotionEvent.ACTION_CANCEL:
                if (drawTarget != null) drawTarget.pending = null;
                touch = T_NONE;
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    private void onDown(float x, float y) {
        if (mode == MODE_VIEW) { touch = T_PAN; return; }
        if (mode == MODE_CROP) {
            cropHandle = cropHandleAt(x, y);
            if (cropHandle >= 0) { touch = T_CROP; cropStart.set(crop); } else touch = T_PAN;
            return;
        }
        if (mode == MODE_DRAW) {
            if (drawTarget == null) { touch = T_PAN; return; }
            touch = T_DRAW;
            float[] p = toImage(x, y);
            DrawLayer.Stroke s = new DrawLayer.Stroke(drawTool, drawColor, drawAlpha, drawSize);
            s.x0 = s.x1 = p[0];
            s.y0 = s.y1 = p[1];
            if (drawTool == DrawLayer.BRUSH || drawTool == DrawLayer.ERASER) { s.path.moveTo(p[0], p[1]); s.path.lineTo(p[0] + 0.01f, p[1]); }
            else s.buildShape();
            drawTarget.pending = s;
            invalidate();
            return;
        }
        if (selected != null && selected.transformable() && selected.visible) {
            float[] p = toScreen(selected.corners());
            float r = 22 * density;
            if (Math.hypot(x - p[4], y - p[5]) < r) {
                touch = T_HANDLE;
                float[] c = toScreen(new float[]{selected.cx, selected.cy});
                startAngle = (float) Math.toDegrees(Math.atan2(y - c[1], x - c[0]));
                startDist = Math.max(1f, (float) Math.hypot(x - c[0], y - c[1]));
                startScale = selected.scale;
                startRotation = selected.rotation;
                return;
            }
            if (Math.hypot(x - p[0], y - p[1]) < r) {
                touch = T_NONE;
                if (listener != null) listener.onDeleteLayer(selected);
                return;
            }
        }
        Layer hit = hitTest(x, y);
        if (hit != null) {
            select(hit);
            touch = T_DRAG;
        } else {
            touch = T_PAN;
        }
    }

    private void onSecondPointer(MotionEvent e) {
        if (mode == MODE_DRAW && drawTarget != null && drawTarget.pending != null) {
            drawTarget.pending = null;
            invalidate();
        }
        if (mode == MODE_LAYERS && selected != null && (touch == T_DRAG || touch == T_HANDLE)) {
            touch = T_LAYER_PINCH;
            startDist = Math.max(1f, spacing(e));
            startAngle = angle(e);
            startScale = selected.scale;
            startRotation = selected.rotation;
            return;
        }
        startViewPinch(e);
    }

    private void onMove(MotionEvent e, float x, float y) {
        float slop = 4 * density;
        if (!moved && Math.hypot(x - downX, y - downY) > slop) moved = true;
        switch (touch) {
            case T_DRAG: {
                if (!moved) return;
                notifyEdit();
                float[] a = toImage(lastX, lastY), b = toImage(x, y);
                selected.cx += b[0] - a[0];
                selected.cy += b[1] - a[1];
                invalidate();
                break;
            }
            case T_HANDLE: {
                if (!moved) return;
                notifyEdit();
                float[] c = toScreen(new float[]{selected.cx, selected.cy});
                float ang = (float) Math.toDegrees(Math.atan2(y - c[1], x - c[0]));
                float dist = (float) Math.hypot(x - c[0], y - c[1]);
                selected.rotation = Layer.normalize(snap(startRotation + ang - startAngle));
                selected.scale = Math.max(0.02f, Math.min(50f, startScale * dist / startDist));
                invalidate();
                break;
            }
            case T_LAYER_PINCH: {
                if (e.getPointerCount() < 2) return;
                moved = true;
                notifyEdit();
                selected.scale = Math.max(0.02f, Math.min(50f, startScale * spacing(e) / startDist));
                selected.rotation = Layer.normalize(snap(startRotation + angle(e) - startAngle));
                invalidate();
                break;
            }
            case T_VIEW_PINCH:
                if (e.getPointerCount() >= 2) moveViewPinch(e);
                break;
            case T_PAN:
                if (!moved) return;
                user.postTranslate(x - lastX, y - lastY);
                updateMatrix();
                invalidate();
                break;
            case T_CROP: {
                float[] p = toImage(x, y);
                dragCrop(p[0], p[1]);
                invalidate();
                break;
            }
            case T_DRAW: {
                DrawLayer.Stroke s = drawTarget.pending;
                if (s == null) return;
                float[] p = toImage(x, y);
                if (s.tool == DrawLayer.BRUSH || s.tool == DrawLayer.ERASER) {
                    s.path.quadTo(s.x1, s.y1, (s.x1 + p[0]) / 2f, (s.y1 + p[1]) / 2f);
                    s.x1 = p[0];
                    s.y1 = p[1];
                } else {
                    s.x1 = p[0];
                    s.y1 = p[1];
                    s.buildShape();
                }
                invalidate();
                break;
            }
            default:
                break;
        }
    }

    private static float snap(float deg) {
        float r = Math.round(deg / 45f) * 45f;
        return Math.abs(deg - r) < 3f ? r : deg;
    }

    private void onUp(float x, float y) {
        if (touch == T_DRAW && drawTarget != null && drawTarget.pending != null) {
            DrawLayer.Stroke s = drawTarget.pending;
            if (s.tool == DrawLayer.BRUSH || s.tool == DrawLayer.ERASER) {
                float[] p = toImage(x, y);
                s.path.lineTo(p[0], p[1]);
            }
            drawTarget.pending = null;
            if (listener != null) listener.onBeforeEdit();
            drawTarget.strokes.add(s);
            if (listener != null) listener.onLayerEdited(drawTarget);
            invalidate();
            return;
        }
        if ((touch == T_DRAG || touch == T_HANDLE) && moved && listener != null) listener.onLayerEdited(selected);
        if (touch == T_PAN && !moved && mode == MODE_LAYERS) select(null);
    }
}
