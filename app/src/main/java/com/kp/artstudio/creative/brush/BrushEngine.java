package com.kp.artstudio.creative.brush;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Extended non-destructive stroke renderer supporting pen, marker, pencil, ink, airbrush,
 * neon glow, and symmetry modes while preserving legacy stroke JSON compatibility.
 */
public final class BrushEngine {
    public static final String BRUSH_PEN = "pen";
    public static final String BRUSH_MARKER = "marker";
    public static final String BRUSH_PENCIL = "pencil";
    public static final String BRUSH_INK = "ink";
    public static final String BRUSH_AIRBRUSH = "airbrush";
    public static final String BRUSH_NEON = "neon";

    public static final String SYMMETRY_NONE = "none";
    public static final String SYMMETRY_HORIZONTAL = "horizontal";
    public static final String SYMMETRY_VERTICAL = "vertical";
    public static final String SYMMETRY_QUAD = "quad";

    private BrushEngine() {}

    public static boolean hasExtendedStyle(JSONObject layer) {
        String brush = layer.optString("brush", BRUSH_PEN);
        return (!BRUSH_PEN.equals(brush) && !BRUSH_MARKER.equals(brush))
                || layer.has("brushOpacity") || layer.has("brushHardness")
                || !SYMMETRY_NONE.equals(layer.optString("symmetry", SYMMETRY_NONE));
    }

    private static float finiteUnit(double value, float fallback) {
        return Double.isFinite(value) ? (float) Math.max(0, Math.min(1, value)) : fallback;
    }

    public static void draw(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        JSONArray points = layer.optJSONArray("points");
        if (points == null || points.length() < 2 || points.length() % 2 != 0) return;

        String brush = layer.optString("brush", BRUSH_PEN);
        int color = layer.optInt("color", Color.WHITE);
        float strokeWidth = Math.max(1f, (float) layer.optDouble("strokeWidth", 8.0));
        float hardness = Math.max(0.05f, finiteUnit(layer.optDouble("brushHardness", 1.0), 1f));
        alpha = Math.round(Math.max(0, Math.min(255, alpha)) * finiteUnit(layer.optDouble("brushOpacity", 1), 1f)
                * (Color.alpha(color) / 255f));
        if (alpha == 0) return;
        String symmetry = layer.optString("symmetry", SYMMETRY_NONE);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setAlpha(alpha);
        paint.setStrokeWidth(strokeWidth);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);

        switch (brush) {
            case BRUSH_MARKER:
                paint.setAlpha(Math.round(alpha * 0.45f));
                paint.setStrokeCap(Paint.Cap.SQUARE);
                break;
            case BRUSH_PENCIL:
                paint.setAlpha(Math.round(alpha * 0.72f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(1f, strokeWidth * 0.75f));
                break;
            case BRUSH_INK:
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(strokeWidth * 1.15f);
                break;
            case BRUSH_AIRBRUSH:
                paint.setAlpha(Math.round(alpha * 0.65f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setMaskFilter(new BlurMaskFilter(Math.max(1f, strokeWidth * (1.1f - hardness * 0.7f)),
                        BlurMaskFilter.Blur.NORMAL));
                break;
            case BRUSH_NEON:
                paint.setStrokeCap(Paint.Cap.ROUND);
                break;
            default:
                paint.setStrokeCap(Paint.Cap.ROUND);
                break;
        }

        if (hardness < .999f && !BRUSH_AIRBRUSH.equals(brush) && !BRUSH_NEON.equals(brush)) {
            paint.setMaskFilter(new BlurMaskFilter(Math.max(.1f, strokeWidth * (1f - hardness) * .5f), BlurMaskFilter.Blur.NORMAL));
        }
        drawSingle(canvas, bounds, points, paint, brush, color, alpha, false, false);
        if (SYMMETRY_HORIZONTAL.equals(symmetry) || SYMMETRY_QUAD.equals(symmetry)) {
            drawSingle(canvas, bounds, points, paint, brush, color, alpha, true, false);
        }
        if (SYMMETRY_VERTICAL.equals(symmetry) || SYMMETRY_QUAD.equals(symmetry)) {
            drawSingle(canvas, bounds, points, paint, brush, color, alpha, false, true);
        }
        if (SYMMETRY_QUAD.equals(symmetry)) {
            drawSingle(canvas, bounds, points, paint, brush, color, alpha, true, true);
        }
    }

    private static void drawSingle(Canvas canvas, RectF bounds, JSONArray points, Paint paint,
                                   String brush, int color, int alpha, boolean flipX, boolean flipY) {
        float firstX = mapX(bounds, (float) points.optDouble(0), flipX);
        float firstY = mapY(bounds, (float) points.optDouble(1), flipY);
        if (points.length() == 2) {
            Paint dot = new Paint(paint);
            dot.setStyle(Paint.Style.FILL);
            canvas.drawCircle(firstX, firstY, paint.getStrokeWidth() / 2f, dot);
            return;
        }

        Path path = buildSmoothPath(bounds, points, flipX, flipY);
        if (BRUSH_NEON.equals(brush)) {
            Paint glow = new Paint(paint);
            glow.setColor(color);
            glow.setAlpha(Math.round(alpha * 0.55f));
            glow.setStrokeWidth(paint.getStrokeWidth() * 2.1f);
            glow.setMaskFilter(new BlurMaskFilter(Math.max(2f, paint.getStrokeWidth() * 0.8f), BlurMaskFilter.Blur.NORMAL));
            canvas.drawPath(path, glow);

            Paint core = new Paint(paint);
            core.setColor(Color.WHITE);
            core.setAlpha(alpha);
            core.setStrokeWidth(Math.max(1f, paint.getStrokeWidth() * 0.55f));
            canvas.drawPath(path, core);
        } else {
            canvas.drawPath(path, paint);
        }
    }

    private static Path buildSmoothPath(RectF bounds, JSONArray points, boolean flipX, boolean flipY) {
        Path path = new Path();
        float prevX = mapX(bounds, (float) points.optDouble(0), flipX);
        float prevY = mapY(bounds, (float) points.optDouble(1), flipY);
        path.moveTo(prevX, prevY);
        if (points.length() == 4) {
            path.lineTo(mapX(bounds, (float) points.optDouble(2), flipX),
                    mapY(bounds, (float) points.optDouble(3), flipY));
            return path;
        }
        for (int i = 2; i + 1 < points.length(); i += 2) {
            float currX = mapX(bounds, (float) points.optDouble(i), flipX);
            float currY = mapY(bounds, (float) points.optDouble(i + 1), flipY);
            float midX = (prevX + currX) * 0.5f;
            float midY = (prevY + currY) * 0.5f;
            path.quadTo(prevX, prevY, midX, midY);
            prevX = currX;
            prevY = currY;
        }
        path.lineTo(prevX, prevY);
        return path;
    }

    private static float mapX(RectF bounds, float nx, boolean flipX) {
        float x = flipX ? (1f - nx) : nx;
        return bounds.left + x * bounds.width();
    }

    private static float mapY(RectF bounds, float ny, boolean flipY) {
        float y = flipY ? (1f - ny) : ny;
        return bounds.top + y * bounds.height();
    }
}
