package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

final class PhotoMask {
    static final int MAX_STROKES = 64;
    private static final float BRUSH_RATIO = .045f;

    static void add(Scene scene, int index, JSONArray points, boolean restore) {
        add(scene, index, points, restore, false, false, BRUSH_RATIO);
    }

    static void add(Scene scene, int index, JSONArray points, boolean restore, boolean lasso,
                    boolean outside, float width) {
        if (lasso && points.length() < 6) return;
        JSONObject layer = scene.layer(index);
        JSONArray strokes = layer.optJSONArray("mask");
        if (strokes == null) {
            strokes = new JSONArray();
            Scene.put(layer, "mask", strokes);
        }
        if (strokes.length() >= MAX_STROKES) return;
        RectF bounds = SceneRenderer.bounds(layer);
        Matrix inverse = new Matrix();
        inverse.setRotate(-Scene.value(layer, "angle", 0), bounds.centerX(), bounds.centerY());
        JSONArray local = new JSONArray();
        float[] point = new float[2];
        try {
            for (int i = 0; i < points.length(); i += 2) {
                point[0] = (float) points.optDouble(i) * scene.width();
                point[1] = (float) points.optDouble(i + 1) * scene.height();
                inverse.mapPoints(point);
                float x = (point[0] - bounds.left) / bounds.width();
                local.put((double) (layer.optBoolean("flip") ? 1 - x : x));
                float y = (point[1] - bounds.top) / bounds.height();
                local.put((double) (layer.optBoolean("flipY") ? 1 - y : y));
            }
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        JSONObject stroke = new JSONObject();
        Scene.put(stroke, "restore", restore);
        Scene.put(stroke, "points", local);
        if (lasso) {
            Scene.put(stroke, "lasso", true);
            Scene.put(stroke, "outside", outside);
        } else {
            Scene.put(stroke, "width", width);
        }
        strokes.put(stroke);
    }

    static void apply(Canvas canvas, RectF bounds, JSONArray strokes) {
        Paint maskComposite = new Paint();
        maskComposite.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        canvas.saveLayer(bounds, maskComposite);
        canvas.clipRect(bounds);
        canvas.drawColor(Color.WHITE);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        float shortEdge = Math.min(bounds.width(), bounds.height());
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
        brush.setColor(Color.WHITE);
        PorterDuffXfermode clear = new PorterDuffXfermode(PorterDuff.Mode.CLEAR);
        for (int i = 0; i < strokes.length(); i++) {
            JSONObject stroke = strokes.optJSONObject(i);
            JSONArray points = stroke.optJSONArray("points");
            brush.setXfermode(stroke.optBoolean("restore") ? null : clear);
            float diameter = Math.max(1, shortEdge * Scene.value(stroke, "width", BRUSH_RATIO));
            brush.setStrokeWidth(diameter);
            float x = map(points, 0, bounds.left, bounds.width());
            float y = map(points, 1, bounds.top, bounds.height());
            if (points.length() == 2) {
                brush.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, diameter / 2, brush);
            } else {
                brush.setStyle(Paint.Style.STROKE);
                Path path = new Path();
                path.moveTo(x, y);
                for (int j = 2; j < points.length(); j += 2) {
                    path.lineTo(map(points, j, bounds.left, bounds.width()),
                            map(points, j + 1, bounds.top, bounds.height()));
                }
                if (stroke.optBoolean("lasso")) {
                    path.close();
                    path.setFillType(stroke.optBoolean("outside")
                            ? Path.FillType.INVERSE_EVEN_ODD : Path.FillType.EVEN_ODD);
                    brush.setStyle(Paint.Style.FILL);
                }
                canvas.drawPath(path, brush);
            }
        }
        canvas.restore();
    }

    private static float map(JSONArray points, int index, float start, float size) {
        return start + (float) points.optDouble(index) * size;
    }

    static void validate(JSONArray strokes) throws IOException {
        if (strokes == null) return;
        if (strokes.length() > MAX_STROKES) throw new IOException("Too many mask strokes");
        for (int i = 0; i < strokes.length(); i++) {
            JSONObject stroke = strokes.optJSONObject(i);
            JSONArray points = stroke == null ? null : stroke.optJSONArray("points");
            if (points == null || points.length() < 2 || points.length() > 4096
                    || points.length() % 2 != 0) throw new IOException("Invalid mask stroke");
            double width = stroke.optDouble("width", BRUSH_RATIO);
            if (!Double.isFinite(width) || width < .0049 || width > .25
                    || (stroke.optBoolean("lasso") && points.length() < 6)) {
                throw new IOException("Invalid mask tool");
            }
            for (int j = 0; j < points.length(); j++) {
                double point = points.optDouble(j);
                if (!Double.isFinite(point) || Math.abs(point) > 100000) {
                    throw new IOException("Invalid mask point");
                }
            }
        }
    }
}
