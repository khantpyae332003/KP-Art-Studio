package com.kp.artstudio;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONObject;

final class Shapes {
    static final String[] TYPES = {"rectangle", "rounded", "ellipse", "triangle", "star", "arrow", "heart", "line"};

    static boolean supports(String type) {
        for (String candidate : TYPES) if (candidate.equals(type)) return true;
        return false;
    }

    static void draw(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", 0xff64e6ca));
        paint.setAlpha(alpha);
        Path path = new Path();
        switch (layer.optString("shape")) {
            case "line":
                paint.setStrokeWidth(Scene.value(layer, "shapeStroke", 4));
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(bounds.left, bounds.bottom, bounds.right, bounds.top, paint);
                return;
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
                path.moveTo(.5f, .95f);
                path.cubicTo(.32f, .8f, 0, .54f, 0, .27f);
                path.cubicTo(0, .02f, .31f, -.04f, .5f, .2f);
                path.cubicTo(.69f, -.04f, 1, .02f, 1, .27f);
                path.cubicTo(1, .54f, .68f, .8f, .5f, .95f);
                path.close();
                android.graphics.Matrix transform = new android.graphics.Matrix();
                transform.setScale(bounds.width(), bounds.height());
                transform.postTranslate(bounds.left, bounds.top);
                path.transform(transform);
                break;
            default:
                return;
        }
        canvas.drawPath(path, paint);
        float stroke = Scene.value(layer, "shapeStroke", 0);
        if (stroke > 0) {
            paint.setColor(layer.optInt("shapeStrokeColor", Color.BLACK));
            paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(path, paint);
        }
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
