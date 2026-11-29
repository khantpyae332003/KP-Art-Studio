package com.kp.artstudio;

import android.graphics.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.Map;

final class SceneRenderer {
    static void draw(Canvas canvas, Scene scene, Map<String, Bitmap> images) {
        canvas.save();
        canvas.clipRect(0, 0, scene.width(), scene.height());
        if ("ellipse".equals(scene.data.optString("canvasShape"))) {
            Path oval = new Path();
            oval.addOval(0, 0, scene.width(), scene.height(), Path.Direction.CW);
            canvas.clipPath(oval);
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < scene.layers().length(); i++) {
            JSONObject layer = scene.layer(i);
            if (layer == null || layer.optBoolean("hidden")) continue;
            RectF bounds = bounds(layer);
            canvas.save();
            canvas.rotate(Scene.value(layer, "angle", 0), bounds.centerX(), bounds.centerY());
            canvas.scale(layer.optBoolean("flip") ? -1 : 1, layer.optBoolean("flipY") ? -1 : 1,
                    bounds.centerX(), bounds.centerY());
            paint.setAlpha(Math.round(255 * Scene.value(layer, "opacity", 1)));
            String type = layer.optString("type");
            if ("image".equals(type)) {
                Bitmap bitmap = images.get(layer.optString("asset"));
                if (bitmap != null) drawImage(canvas, bitmap, bounds, layer, paint, images.get(layer.optString("personMask")));
            } else if ("text".equals(type)) {
                drawText(canvas, bounds, layer, paint.getAlpha());
            } else if ("stroke".equals(type)) {
                drawStroke(canvas, bounds, layer, paint.getAlpha());
            } else if ("shape".equals(type)) {
                Shapes.draw(canvas, bounds, layer, paint.getAlpha());
            }
            canvas.restore();
        }
        canvas.restore();
    }

    static RectF bounds(JSONObject layer) {
        float x = Scene.value(layer, "x", 0);
        float y = Scene.value(layer, "y", 0);
        return new RectF(x, y, x + Scene.value(layer, "w", 1), y + Scene.value(layer, "h", 1));
    }

    private static void drawImage(Canvas canvas, Bitmap bitmap, RectF bounds,
                                  JSONObject layer, Paint paint, Bitmap personMask) {
        LayerBlend.apply(paint, layer.optString("blend", "normal"));
        float rounding = Scene.value(layer, "frameRound", 0) * Math.min(bounds.width(), bounds.height());
        if (rounding > 0) {
            Path clip = new Path();
            clip.addRoundRect(bounds, rounding, rounding, Path.Direction.CW);
            canvas.clipPath(clip);
        }
        org.json.JSONArray mask = layer.optJSONArray("mask");
        Paint imagePaint = paint;
        boolean manualMask = mask != null && mask.length() > 0;
        if (manualMask || personMask != null) {
            canvas.saveLayer(bounds, paint);
            canvas.clipRect(bounds);
            imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        }
        Bitmap renderedBitmap = com.kp.artstudio.creative.color.AndroidColorPipeline.processExtended(bitmap, layer, false);
        try {
            if (renderedBitmap == bitmap) {
                imagePaint.setColorFilter(new ColorMatrixColorFilter(
                        com.kp.artstudio.creative.color.AndroidColorPipeline.buildColorMatrix(layer)));
            } else {
                imagePaint.setColorFilter(null);
            }
            Rect source = layer.optBoolean("cover") ? coverSource(renderedBitmap, bounds, layer) : null;
            canvas.drawBitmap(renderedBitmap, source, bounds, imagePaint);
            if (personMask != null) {
                Paint alphaMask = new Paint(Paint.FILTER_BITMAP_FLAG);
                alphaMask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
                canvas.drawBitmap(personMask, null, bounds, alphaMask);
            }
            if (manualMask) PhotoMask.apply(canvas, bounds, mask);
        } finally {
            if (renderedBitmap != bitmap && renderedBitmap != null) {
                renderedBitmap.recycle();
            }
        }
        if (manualMask || personMask != null) canvas.restore();
        paint.setColorFilter(null);
        paint.setXfermode(null);
    }

    static Rect coverSource(Bitmap bitmap, RectF bounds, JSONObject layer) {
        float ratio = bounds.width() / bounds.height();
        float zoom = Scene.value(layer, "frameZoom", 1);
        int w = Math.max(1, Math.round(Math.min(bitmap.getWidth(), bitmap.getHeight() * ratio) / zoom));
        int h = Math.max(1, Math.round(Math.min(bitmap.getHeight(), bitmap.getWidth() / ratio) / zoom));
        int x = Math.round((bitmap.getWidth() - w) * (1 + Scene.value(layer, "frameX", 0)) / 2);
        int y = Math.round((bitmap.getHeight() - h) * (1 + Scene.value(layer, "frameY", 0)) / 2);
        return new Rect(x, y, x + w, y + h);
    }

    private static void drawText(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        String text = layer.optString("text");
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", Color.WHITE));
        paint.setAlpha(alpha);
        paint.setTextSize(Math.max(1, Scene.value(layer, "fontSize", 32)));
        int style = layer.optInt("fontStyle", Typeface.NORMAL);
        paint.setTypeface(Typeface.create(layer.optString("fontFamily", "sans-serif"), style));
        paint.setUnderlineText(layer.optBoolean("underline"));
        paint.setStrikeThruText(layer.optBoolean("strike"));
        paint.setShadowLayer(3, 1, 2, Color.BLACK);
        Layout.Alignment alignment;
        switch (layer.optString("alignment", "center")) {
            case "start": alignment = Layout.Alignment.ALIGN_NORMAL; break;
            case "end": alignment = Layout.Alignment.ALIGN_OPPOSITE; break;
            default: alignment = Layout.Alignment.ALIGN_CENTER; break;
        }
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint,
                        Math.max(1, Math.round(bounds.width())))
                .setAlignment(alignment)
                .setLineSpacing(0, Scene.value(layer, "lineSpacing", 1))
                .setMaxLines(5)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
        canvas.translate(bounds.left, bounds.top);
        canvas.clipRect(0, 0, bounds.width(), bounds.height());
        layout.draw(canvas);
    }

    private static void drawStroke(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        org.json.JSONArray points = layer.optJSONArray("points");
        if (points == null || points.length() < 2) return;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", Color.WHITE));
        paint.setAlpha(alpha);
        paint.setStrokeWidth(Scene.value(layer, "strokeWidth", 8));
        if ("marker".equals(layer.optString("brush"))) {
            paint.setAlpha(Math.round(alpha * .45f));
            paint.setStrokeCap(Paint.Cap.SQUARE);
        } else {
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        Path path = new Path();
        float firstX = bounds.left + (float) points.optDouble(0) * bounds.width();
        float firstY = bounds.top + (float) points.optDouble(1) * bounds.height();
        path.moveTo(firstX, firstY);
        if (points.length() == 2) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(firstX, firstY, paint.getStrokeWidth() / 2, paint);
            return;
        }
        for (int i = 2; i + 1 < points.length(); i += 2) {
            path.lineTo(bounds.left + (float) points.optDouble(i) * bounds.width(),
                    bounds.top + (float) points.optDouble(i + 1) * bounds.height());
        }
        canvas.drawPath(path, paint);
    }

    static Bitmap render(File project, Scene scene, boolean opaque) throws IOException {
        return render(project, scene, opaque, scene.width(), scene.height());
    }

    static Bitmap render(File project, Scene scene, boolean opaque, int width, int height) throws IOException {
        if (width < 1 || height < 1 || width > ProjectStore.MAX_EDGE || height > ProjectStore.MAX_EDGE) {
            throw new IOException("Invalid output dimensions");
        }
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(output);
            float scaleX = width / (float) scene.width(), scaleY = height / (float) scene.height();
            canvas.scale(scaleX, scaleY);
            for (int i = 0; i < scene.layers().length(); i++) {
                JSONObject layer = scene.layer(i);
                if (layer.optBoolean("hidden")) continue;
                Scene single = Scene.create("", scene.width(), scene.height());
                if (scene.data.has("canvasShape")) {
                    Scene.put(single.data, "canvasShape", scene.data.optString("canvasShape"));
                }
                single.layers().put(layer);
                if ("image".equals(layer.optString("type"))) {
                    String id = layer.optString("asset");
                    int edge = Math.max(1, Math.min(ProjectStore.MAX_EDGE,
                            Math.round(Math.max(Scene.value(layer, "w", 1) * scaleX, Scene.value(layer, "h", 1) * scaleY))));
                    Bitmap image = ProjectStore.decode(ProjectStore.asset(project, id), edge);
                    Bitmap mask = null;
                    try {
                        Map<String, Bitmap> assets = new java.util.HashMap<>();
                        assets.put(id, image);
                        if (layer.has("personMask")) {
                            String maskId = layer.optString("personMask");
                            mask = ProjectStore.decode(ProjectStore.asset(project, maskId), 768);
                            assets.put(maskId, mask);
                        }
                        draw(canvas, single, assets);
                    } finally {
                        if (mask != null) mask.recycle();
                        image.recycle();
                    }
                } else {
                    draw(canvas, single, java.util.Collections.emptyMap());
                }
            }
            if (opaque) canvas.drawColor(Color.WHITE, PorterDuff.Mode.DST_OVER);
            return output;
        } catch (IOException | RuntimeException | OutOfMemoryError error) {
            output.recycle();
            throw error;
        }
    }
}
