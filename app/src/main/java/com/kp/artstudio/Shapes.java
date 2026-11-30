package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.kp.artstudio.creative.assets.ShapeAndStickerCatalog;

import org.json.JSONObject;

final class Shapes {
    static final String[] TYPES = {"rectangle", "rounded", "ellipse", "triangle", "star", "arrow", "heart"};

    static boolean supports(String type) {
        for (String candidate : TYPES) if (candidate.equals(type)) return true;
        return ShapeAndStickerCatalog.supports(type);
    }

    static void draw(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        String shape = layer.optString("shape");
        for (String legacy : TYPES) {
            if (legacy.equals(shape) && !layer.has("shapeStrokeWidth") && !layer.optBoolean("outlineOnly")) {
                drawLegacy(canvas, bounds, layer, alpha, shape);
                return;
            }
        }
        ShapeAndStickerCatalog.draw(canvas, bounds, layer, alpha);
    }

    private static void drawLegacy(Canvas canvas, RectF bounds, JSONObject layer, int alpha, String shape) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", 0xff64e6ca));
        paint.setAlpha(alpha);
        Path path = new Path();
        switch (shape) {
            case "rectangle":
                path.addRect(bounds, Path.Direction.CW);
                break;
            case "rounded":
                float radius = Math.min(bounds.width(), bounds.height()) * .16f;
                path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
                break;
            case "ellipse":
                path.addOval(bounds, Path.Direction.CW);
                break;
            case "triangle":
                polygon(path, bounds, new float[]{.5f, 0, 1, 1, 0, 1});
                break;
            case "star":
                star(path, bounds);
                break;
            case "arrow":
                polygon(path, bounds, new float[]{0,.33f,.56f,.33f,.56f,0,1,.5f,
                        .56f,1,.56f,.67f,0,.67f});
                break;
            case "heart":
                canvas.save();
                canvas.translate(bounds.left, bounds.top);
                canvas.scale(bounds.width(), bounds.height());
                path.moveTo(.5f, .95f);
                path.cubicTo(.32f, .8f, 0, .54f, 0, .27f);
                path.cubicTo(0, .02f, .31f, -.04f, .5f, .2f);
                path.cubicTo(.69f, -.04f, 1, .02f, 1, .27f);
                path.cubicTo(1, .54f, .68f, .8f, .5f, .95f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.restore();
                return;
            default:
                return;
        }
        canvas.drawPath(path, paint);
    }

    private static void polygon(Path path, RectF r, float[] points) {
        path.moveTo(r.left + points[0] * r.width(), r.top + points[1] * r.height());
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(r.left + points[i] * r.width(), r.top + points[i + 1] * r.height());
        }
        path.close();
    }

    private static void star(Path path, RectF bounds) {
        float[] points = new float[20];
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI / 5 - Math.PI / 2;
            float radius = i % 2 == 0 ? .5f : .22f;
            points[2 * i] = .5f + radius * (float) Math.cos(angle);
            points[2 * i + 1] = .5f + radius * (float) Math.sin(angle);
        }
        polygon(path, bounds, points);
    }

    private Shapes() {}
}
