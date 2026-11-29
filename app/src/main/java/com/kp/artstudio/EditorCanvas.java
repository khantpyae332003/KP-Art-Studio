package com.kp.artstudio;

import android.content.Context;
import android.graphics.*;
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
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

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

    void setMasking(boolean restore) {
        drawing = masking = true;
        restoringMask = restore;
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
        Scene preview = (moving || points != null || compare) ? scene.copy() : scene;
        if (compare) {
            Scene original = Scene.create("", scene.width(), scene.height());
            for (int i = 0; i < preview.layers().length(); i++) {
                JSONObject layer = preview.layer(i);
                if ("image".equals(layer.optString("type"))) {
                    layer.remove("filter");
                    layer.remove("brightness");
                    layer.remove("contrast");
                    layer.remove("saturation");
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
            if (points != null) {
                if (masking) PhotoMask.add(preview, selected, points, restoringMask);
                else preview.layers().put(strokeLayer("", preview, points));
            }
        }
        SceneRenderer.draw(canvas, preview, images);
        canvas.restore();
        JSONObject active = preview.layer(selected);
        if (!compare && !drawing && active != null && !active.optBoolean("hidden")) {
            RectF rect = SceneRenderer.bounds(active);
            canvas.rotate(Scene.value(active, "angle", 0), rect.centerX(), rect.centerY());
            paint.setColor(0xff64e6ca);
            paint.setStrokeWidth(2 / scale);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawRect(rect, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        canvas.restore();
    }

    static JSONObject strokeLayer(String title, Scene scene, JSONArray points) {
        JSONObject layer = Scene.layer("stroke", title, 0, 0, scene.width(), scene.height());
        Scene.put(layer, "points", points);
        Scene.put(layer, "strokeWidth", Math.max(3, scene.width() / 150f));
        return layer;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (scene == null || compare) return super.onTouchEvent(event);
        pinch.onTouchEvent(event);
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = lastX = x;
                startY = lastY = y;
                moving = multi = false;
                if (drawing) {
                    points = new JSONArray();
                    addPoint(x, y);
                } else {
                    listener.select(hit(x, y));
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                multi = true;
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
                } else if (!multi && points != null) {
                    addPoint(x, y);
                } else if (!multi) {
                    JSONObject layer = scene.layer(selected);
                    if (layer != null && !layer.optBoolean("locked")
                            && (moving || Math.hypot(x - startX, y - startY) > 8)) {
                        moving = true;
                        deltaX = (x - startX) / scale();
                        deltaY = (y - startY) / scale();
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
                if (applyMove) listener.move(deltaX, deltaY);
                else if (stroke != null) listener.stroke(stroke);
                else if (!multi) performClick();
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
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
