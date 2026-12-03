package com.kp.artstudio;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.Map;

final class EditorCanvas extends View {
    interface Listener {
        void select(int index);
        void move(float x, float y);
        void stroke(JSONArray points);
        void resize(RectF bounds);
    }

    private final Listener listener;
    private final ScaleGestureDetector pinch;
    private Scene scene;
    private Map<String, Bitmap> images = Collections.emptyMap();
    private int selected = -1;
    private float zoom = 1;
    private float panX, panY, startX, startY, lastX, lastY, deltaX, deltaY;
    private boolean multi, moving, drawing, compare, masking, restoringMask;
    private JSONArray points;
    private boolean maskLasso, maskOutside;
    private float maskWidth;
    private RectF crop, cropStart, resizeStart, resized;
    private int handle = -1;
    private int brushColor = Color.WHITE;
    private float brushSize = 8;
    private String brush = "pen";

    private int brushOpacity = 100;
    private int brushHardness = 100;
    private String brushSymmetry = "none";

    void setBrushOptions(int opacity, int hardness, String symmetry) {
        brushOpacity = Math.max(0, Math.min(100, opacity));
        brushHardness = Math.max(5, Math.min(100, hardness));
        brushSymmetry = "horizontal".equals(symmetry) || "vertical".equals(symmetry)
                || "quad".equals(symmetry) ? symmetry : "none";
        invalidate();
    }

    void setBrush(String style, int color, float size) {
        brush = style;
        brushColor = color;
        brushSize = size;
    }
    private float dragAngle;
    private boolean grid;

    void setGrid(boolean enabled) {
        grid = enabled;
        invalidate();
    }

    void setCrop(RectF bounds) {
        crop = bounds == null ? null : new RectF(bounds);
        cropStart = null;
        invalidate();
    }

    RectF cropBounds() { return new RectF(crop); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    EditorCanvas(Context context) {
        this(context, (Listener) null);
    }

    EditorCanvas(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, (Listener) null);
    }

    EditorCanvas(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setClickable(true);
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                float focusX = detector.getFocusX() - getWidth() / 2f;
                float focusY = detector.getFocusY() - getHeight() / 2f;
                float next = Math.max(1, Math.min(8, zoom * detector.getScaleFactor()));
                float ratio = next / zoom;
                panX = focusX - (focusX - panX) * ratio;
                panY = focusY - (focusY - panY) * ratio;
                zoom = next;
                constrainPan();
                invalidate();
                return true;
            }
        });
    }

    void show(Scene scene, Map<String, Bitmap> images, int selected) {
        this.scene = scene;
        this.images = images;
        this.selected = selected;
        invalidate();
    }

    void reset() {
        zoom = 1;
        panX = panY = 0;
        invalidate();
    }

    void setDrawing(boolean value) {
        drawing = value;
        masking = false;
    }

    void setMasking(boolean restore, boolean lasso, boolean outside, float width) {
        drawing = masking = true;
        restoringMask = restore;
        maskLasso = lasso;
        maskOutside = outside;
        maskWidth = width;
        invalidate();
    }
    void setCompare(boolean value) { compare = value; invalidate(); }

    private float scale() {
        return scene == null ? 1 : Math.max(.001f, Math.min(getWidth() / (float) scene.width(),
                getHeight() / (float) scene.height()) * .95f * zoom);
    }

    private float left() { return (getWidth() - scene.width() * scale()) / 2 + panX; }
    private float top() { return (getHeight() - scene.height() * scale()) / 2 + panY; }

    private void constrainPan() {
        float maxX = Math.max(0, scene.width() * scale() / 2 - getWidth() / 4f);
        float maxY = Math.max(0, scene.height() * scale() / 2 - getHeight() / 4f);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xff0b1018);
        if (scene == null) return;
        float scale = scale();
        canvas.save();
        canvas.translate(left(), top());
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, scene.width(), scene.height());
        float cell = 16 * getResources().getDisplayMetrics().density / scale;
        int startCol = Math.max(0, (int) (-left() / scale / cell));
        int startRow = Math.max(0, (int) (-top() / scale / cell));
        float endX = Math.min(scene.width(), (getWidth() - left()) / scale);
        float endY = Math.min(scene.height(), (getHeight() - top()) / scale);
        for (int row = startRow; row * cell < endY; row++) {
            for (int col = startCol; col * cell < endX; col++) {
                paint.setColor((row + col) % 2 == 0 ? 0xff253143 : 0xff354256);
                canvas.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, paint);
            }
        }
        canvas.saveLayer(0, 0, scene.width(), scene.height(), null);
        Scene preview = (moving || resized != null || points != null || compare) ? scene.copy() : scene;
        if (compare) {
            Scene original = Scene.create("", scene.width(), scene.height());
            for (int i = 0; i < preview.layers().length(); i++) {
                JSONObject layer = preview.layer(i);
                if ("image".equals(layer.optString("type"))) {
                    layer.remove("filter");
                    com.kp.artstudio.creative.color.ColorAdjustmentSpec.resetAll(layer);
                    layer.remove("filterIntensity");
                    layer.remove("customFilterJson");
                    layer.remove("personMask");
                    original.layers().put(layer);
                }
            }
            preview = original;
        } else {
            if (moving && preview.layer(selected) != null) {
                JSONObject layer = preview.layer(selected);
                Scene.put(layer, "x", Scene.value(layer, "x", 0) + deltaX);
                Scene.put(layer, "y", Scene.value(layer, "y", 0) + deltaY);
            }
            if (resized != null) resizeLayer(preview.layer(selected), resized);
            if (points != null) {
                if (masking) PhotoMask.add(preview, selected, points, restoringMask, maskLasso, maskOutside, maskWidth);
                else preview.layers().put(strokeLayer("", preview, points));
            }
        }
        SceneRenderer.draw(canvas, preview, images);
        canvas.restore();
        JSONObject active = preview.layer(selected);
        if (grid && crop == null && !compare) drawGrid(canvas, scene, scale);
        if (crop != null) drawCrop(canvas, scale);
        if (crop == null && !compare && !drawing && active != null && !active.optBoolean("hidden")) {
            RectF rect = SceneRenderer.bounds(active);
            canvas.rotate(Scene.value(active, "angle", 0), rect.centerX(), rect.centerY());
            paint.setColor(0xff64e6ca);
            paint.setStrokeWidth(2 / scale);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawRect(rect, paint);
            paint.setStyle(Paint.Style.FILL);
            if (!active.optBoolean("locked")) drawHandles(canvas, rect, scale);
        }
        canvas.restore();
    }

    JSONObject strokeLayer(String title, Scene scene, JSONArray points) {
        JSONObject layer = Scene.layer("stroke", title, 0, 0, scene.width(), scene.height());
        Scene.put(layer, "points", points);
        Scene.put(layer, "strokeWidth", brushSize);
        Scene.put(layer, "color", brushColor);
        Scene.put(layer, "brush", brush);
        if (brushOpacity != 100) Scene.put(layer, "opacity", brushOpacity / 100.0);
        if ("airbrush".equals(brush) && brushHardness != 100) {
            Scene.put(layer, "brushHardness", brushHardness / 100.0);
        }
        if (!"none".equals(brushSymmetry)) Scene.put(layer, "symmetry", brushSymmetry);
        return layer;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (scene == null || compare) return super.onTouchEvent(event);
        if (crop != null) return touchCrop(event);
        pinch.onTouchEvent(event);
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = lastX = x;
                startY = lastY = y;
                moving = multi = false;
                resizeStart = resized = null;
                JSONObject selectedLayer = scene.layer(selected);
                if (!drawing && selectedLayer != null && !selectedLayer.optBoolean("locked")
                        && !selectedLayer.optBoolean("hidden")) {
                    RectF bounds = SceneRenderer.bounds(selectedLayer);
                    dragAngle = Scene.value(selectedLayer, "angle", 0);
                    handle = findHandle(bounds, dragAngle, worldX(x), worldY(y));
                    if (handle >= 0) {
                        resizeStart = bounds;
                        return true;
                    }
                }
                if (drawing) {
                    points = new JSONArray();
                    addPoint(x, y);
                } else {
                    listener.select(hit(x, y));
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                multi = true;
                resizeStart = resized = null;
                moving = false;
                points = null;
                invalidate();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                int remaining = event.getActionIndex() == 0 ? 1 : 0;
                lastX = event.getX(remaining);
                lastY = event.getY(remaining);
                break;
            case MotionEvent.ACTION_MOVE:
                if (multi && event.getPointerCount() == 1) {
                    panX += x - lastX;
                    panY += y - lastY;
                    constrainPan();
                } else if (resizeStart != null) {
                    resized = scaleFromCorner(resizeStart, handle, dragAngle,
                            (x - startX) / scale(), (y - startY) / scale());
                } else if (!multi && points != null) {
                    addPoint(x, y);
                } else if (!multi) {
                    JSONObject layer = scene.layer(selected);
                    if (layer != null && !layer.optBoolean("locked")
                            && (moving || Math.hypot(x - startX, y - startY) > 8)) {
                        moving = true;
                        deltaX = (x - startX) / scale();
                        deltaY = (y - startY) / scale();
                        if (grid) {
                            RectF bounds = visualBounds(layer);
                            bounds.offset(deltaX, deltaY);
                            float threshold = dp(10) / scale();
                            deltaX += snap(bounds.left, bounds.right, scene.width(), threshold);
                            deltaY += snap(bounds.top, bounds.bottom, scene.height(), threshold);
                        }
                    } else if (layer == null) {
                        panX += x - lastX;
                        panY += y - lastY;
                        constrainPan();
                    }
                }
                lastX = x;
                lastY = y;
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
                boolean applyMove = moving;
                moving = false;
                JSONArray stroke = points;
                points = null;
                RectF finished = resized;
                resizeStart = resized = null;
                if (finished != null) listener.resize(finished);
                else if (applyMove) listener.move(deltaX, deltaY);
                else if (stroke != null) listener.stroke(stroke);
                else if (!multi) performClick();
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
                resizeStart = resized = null;
                moving = false;
                points = null;
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    private int hit(float screenX, float screenY) {
        float[] coordinates = {(screenX - left()) / scale(), (screenY - top()) / scale()};
        for (int i = scene.layers().length() - 1; i >= 0; i--) {
            JSONObject layer = scene.layer(i);
            if (layer.optBoolean("hidden") || "stroke".equals(layer.optString("type"))) continue;
            RectF rect = SceneRenderer.bounds(layer);
            Matrix inverse = new Matrix();
            inverse.setRotate(-Scene.value(layer, "angle", 0), rect.centerX(), rect.centerY());
            float[] local = coordinates.clone();
            inverse.mapPoints(local);
            if (rect.contains(local[0], local[1])) return i;
        }
        return -1;
    }

    private float worldX(float x) { return (x - left()) / scale(); }
    private float worldY(float y) { return (y - top()) / scale(); }

    private float dp(float value) { return value * getResources().getDisplayMetrics().density; }
    private static float cornerX(RectF r, int i) { return i % 2 == 0 ? r.left : r.right; }
    private static float cornerY(RectF r, int i) { return i < 2 ? r.top : r.bottom; }

    private int findHandle(RectF r, float angle, float x, float y) {
        float[] point = {x, y};
        Matrix rotation = new Matrix();
        rotation.setRotate(-angle, r.centerX(), r.centerY());
        rotation.mapPoints(point);
        int chosen = -1;
        double best = dp(22) / scale();
        for (int i = 0; i < 4; i++) {
            double distance = Math.hypot(point[0] - cornerX(r, i), point[1] - cornerY(r, i));
            if (distance < best) {
                best = distance;
                chosen = i;
            }
        }
        return chosen;
    }

    static RectF scaleFromCorner(RectF r, int corner, float angle, float dx, float dy) {
        float[] delta = {dx, dy};
        Matrix rotation = new Matrix();
        rotation.setRotate(-angle);
        rotation.mapVectors(delta);
        float vx = cornerX(r, corner) - cornerX(r, corner ^ 3);
        float vy = cornerY(r, corner) - cornerY(r, corner ^ 3);
        float factor = 1 + (delta[0] * vx + delta[1] * vy) / (vx * vx + vy * vy);
        factor = Math.max(Math.min(1, 1 / Math.min(r.width(), r.height())),
                Math.min(8192 / Math.max(r.width(), r.height()), factor));
        float[] shift = {vx * (factor - 1) / 2, vy * (factor - 1) / 2};
        rotation.setRotate(angle);
        rotation.mapVectors(shift);
        float x = r.centerX() + shift[0], y = r.centerY() + shift[1];
        float w = r.width() * factor / 2, h = r.height() * factor / 2;
        return new RectF(x - w, y - h, x + w, y + h);
    }

    static void resizeLayer(JSONObject layer, RectF bounds) {
        float factor = bounds.width() / SceneRenderer.bounds(layer).width();
        Scene.put(layer, "x", bounds.left);
        Scene.put(layer, "y", bounds.top);
        Scene.put(layer, "w", bounds.width());
        Scene.put(layer, "h", bounds.height());
        if ("text".equals(layer.optString("type"))) scaleProperty(layer, "fontSize", 32, factor);
        if ("stroke".equals(layer.optString("type"))) scaleProperty(layer, "strokeWidth", 8, factor);
    }

    private static void scaleProperty(JSONObject layer, String key, int fallback, float factor) {
        Scene.put(layer, key, Math.max(1, Math.min(8192, Scene.value(layer, key, fallback) * factor)));
    }

    private void drawHandles(Canvas canvas, RectF r, float scale) {
        paint.setColor(0xff64e6ca);
        for (int i = 0; i < 4; i++) {
            canvas.drawCircle(cornerX(r, i), cornerY(r, i), dp(5) / scale, paint);
        }
    }

    static RectF visualBounds(JSONObject layer) {
        RectF bounds = SceneRenderer.bounds(layer);
        Matrix rotation = new Matrix();
        rotation.setRotate(Scene.value(layer, "angle", 0), bounds.centerX(), bounds.centerY());
        rotation.mapRect(bounds);
        return bounds;
    }

    static float snap(float first, float last, float edge, float threshold) {
        float center = edge / 2 - (first + last) / 2;
        float end = edge - last;
        float delta = Math.abs(first) < Math.abs(center) ? -first : center;
        if (Math.abs(end) < Math.abs(delta)) delta = end;
        return Math.abs(delta) <= threshold ? delta : 0;
    }

    private void drawGrid(Canvas canvas, Scene scene, float scale) {
        paint.setColor(0x995be6cd);
        paint.setStrokeWidth(dp(1) / scale);
        for (int index = 1; index <= 2; index++) {
            float x = scene.width() * index / 3f, y = scene.height() * index / 3f;
            canvas.drawLine(x, 0, x, scene.height(), paint);
            canvas.drawLine(0, y, scene.width(), y, paint);
        }
    }

    private void drawCrop(Canvas canvas, float scale) {
        canvas.save();
        canvas.clipOutRect(crop);
        canvas.drawColor(0xaa060a10);
        canvas.restore();
        paint.setColor(0xff64e6ca);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2) / scale);
        canvas.drawRect(crop, paint);
        paint.setStyle(Paint.Style.FILL);
        drawHandles(canvas, crop, scale);
    }

    private boolean touchCrop(MotionEvent event) {
        float x = worldX(event.getX()), y = worldY(event.getY());
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cropStart = new RectF(crop);
                startX = x;
                startY = y;
                handle = findHandle(crop, 0, x, y);
                break;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                if (cropStart == null) break;
                float dx = x - startX, dy = y - startY;
                crop.set(cropStart);
                if (handle < 0) {
                    crop.offset(clamp(dx, -crop.left, scene.width() - crop.right),
                            clamp(dy, -crop.top, scene.height() - crop.bottom));
                } else {
                    if (handle % 2 == 0) crop.left = clamp(crop.left + dx, 0, crop.right - 1);
                    else crop.right = clamp(crop.right + dx, crop.left + 1, scene.width());
                    if (handle < 2) crop.top = clamp(crop.top + dy, 0, crop.bottom - 1);
                    else crop.bottom = clamp(crop.bottom + dy, crop.top + 1, scene.height());
                }
                if (event.getActionMasked() == MotionEvent.ACTION_UP) cropStart = null;
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (cropStart != null) crop.set(cropStart);
                cropStart = null;
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }

    private void addPoint(float x, float y) {
        if (points.length() >= 1024) return;
        double localX = (x - left()) / scale() / scene.width();
        double localY = (y - top()) / scale() / scene.height();
        int count = points.length();
        if (count >= 2 && Math.hypot((localX - points.optDouble(count - 2)) * scene.width() * scale(),
                (localY - points.optDouble(count - 1)) * scene.height() * scale()) < 2) return;
        try {
            points.put(localX);
            points.put(localY);
        } catch (org.json.JSONException error) {
            throw new IllegalArgumentException(error);
        }
        invalidate();
    }
}
