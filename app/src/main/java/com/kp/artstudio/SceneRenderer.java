package com.kp.artstudio;

import android.graphics.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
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
        boolean hasEraser = false;
        for (int i = 0; i < scene.layers().length(); i++) {
            JSONObject layer = scene.layer(i);
            if (layer != null && !layer.optBoolean("hidden")
                    && "stroke".equals(layer.optString("type"))
                    && "eraser".equals(layer.optString("brush"))) {
                hasEraser = true;
                break;
            }
        }
        if (hasEraser) canvas.saveLayer(0, 0, scene.width(), scene.height(), null);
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
        if (hasEraser) canvas.restore();
        canvas.restore();
    }

    static RectF bounds(JSONObject layer) {
        float x = Scene.value(layer, "x", 0);
        float y = Scene.value(layer, "y", 0);
        return new RectF(x, y, x + Scene.value(layer, "w", 1), y + Scene.value(layer, "h", 1));
    }

    private static void drawImage(Canvas canvas, Bitmap bitmap, RectF bounds,
                                  JSONObject layer, Paint paint, Bitmap personMask) {
        ColorMatrix filter = new ColorMatrix();
        switch (layer.optString("filter")) {
            case "mono":
                filter.setSaturation(0);
                break;
            case "vivid":
                filter.setSaturation(1.6f);
                break;
            case "warm":
                filter.set(new float[]{1.1f,0,0,0,8, 0,1,0,0,0, 0,0,.88f,0,0, 0,0,0,1,0});
                break;
            case "invert":
                filter.set(new float[]{-1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0});
                break;
            case "cool":
                filter.set(new float[]{.9f,0,0,0,0, 0,1,0,0,1, 0,0,1.12f,0,8, 0,0,0,1,0});
                break;
            case "film":
                filter.setSaturation(.72f);
                filter.postConcat(new ColorMatrix(new float[]{.92f,0,0,0,20, 0,.9f,0,0,12,
                        0,0,.82f,0,20, 0,0,0,1,0}));
                break;
            case "sepia":
                filter.set(new float[]{.393f,.769f,.189f,0,0, .349f,.686f,.168f,0,0,
                        .272f,.534f,.131f,0,0, 0,0,0,1,0});
                break;
            default:
                break;
        }
        float intensity = normalizedIntensity(layer);
        if (intensity != 1) {
            float[] weights = filter.getArray();
            for (int i = 0; i < weights.length; i++) {
                float neutral = i % 6 == 0 ? 1 : 0;
                weights[i] = neutral + (weights[i] - neutral) * intensity;
            }
        }
        ColorMatrix saturation = new ColorMatrix();
        saturation.setSaturation(Scene.value(layer, "saturation", 1));
        filter.postConcat(saturation);
        float contrast = Scene.value(layer, "contrast", 1);
        float fade = Scene.value(layer, "fade", 0);
        float exposure = (float) Math.pow(2, Scene.value(layer, "exposure", 0));
        float temperature = Scene.value(layer, "temperature", 0);
        float tint = Scene.value(layer, "tint", 0);
        float gain = exposure * contrast * (1 - fade);
        float offset = (Scene.value(layer, "brightness", 0) + 127.5f * (1 - contrast))
                * (1 - fade) + fade * 127.5f;
        filter.postConcat(new ColorMatrix(new float[]{
                gain,0,0,0,offset + temperature + tint / 2,
                0,gain,0,0,offset - tint,
                0,0,gain,0,offset - temperature + tint / 2,
                0,0,0,1,0}));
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
        // Keep the established legacy path unchanged. Extended presets use the creative pipeline.
        Bitmap rendered = bitmap;
        boolean extended = com.kp.artstudio.creative.color.ColorMath.needsPixelPipeline(layer);
        if (extended) {
            rendered = com.kp.artstudio.creative.color.AndroidColorPipeline.processExtended(bitmap, layer, false);
        }
        String creativeEffect = layer.optString("creativeEffect", "");
        if (!creativeEffect.isEmpty()
                && com.kp.artstudio.creative.effects.EffectEngine.supports(creativeEffect)) {
            rendered = applyCreativeEffect(rendered, layer, creativeEffect);
        }
        imagePaint.setColorFilter(rendered == bitmap ? new ColorMatrixColorFilter(filter) : null);
        Rect source = layer.optBoolean("cover") ? coverSource(rendered, bounds, layer) : null;
        Matrix warp = PhotoWarp.matrix(bounds, layer);
        if (warp != null) {
            canvas.save();
            canvas.concat(warp);
        }
        try {
            canvas.drawBitmap(rendered, source, bounds, imagePaint);
        } finally {
            // Hardware Canvas may retain bitmap references for deferred drawing.
            if (rendered != bitmap && !canvas.isHardwareAccelerated()) rendered.recycle();
        }
        if (personMask != null) {
            Paint alphaMask = new Paint(Paint.FILTER_BITMAP_FLAG);
            alphaMask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            canvas.drawBitmap(personMask, null, bounds, alphaMask);
        }
        if (warp != null) canvas.restore();
        if (manualMask) PhotoMask.apply(canvas, bounds, mask);
        if (manualMask || personMask != null) canvas.restore();
        paint.setColorFilter(null);
        paint.setXfermode(null);
    }

    /** Applies the canonical pixel effect path without mutating a cached source bitmap. */
    private static Bitmap applyCreativeEffect(Bitmap source, JSONObject layer, String effectId) {
        if (source == null || source.isRecycled()) return source;
        int width = source.getWidth(), height = source.getHeight();
        long pixelCount = (long) width * height;
        if (width < 1 || height < 1 || pixelCount > 4_000_000L
                || pixelCount > Integer.MAX_VALUE / 4L) return source;
        Bitmap output = source.copy(Bitmap.Config.ARGB_8888, true);
        if (output == null) return source;
        int[] pixels = new int[width * height];
        output.getPixels(pixels, 0, width, 0, 0, width, height);
        java.util.Map<String, Double> params = new java.util.HashMap<>();
        if (layer.has("effectPrimary")) params.put("primary", (double) layer.optInt("effectPrimary"));
        if (layer.has("effectSecondary")) params.put("secondary", (double) layer.optInt("effectSecondary"));
        if (layer.has("effectSeed")) params.put("seed", layer.optDouble("effectSeed", 7));
        float intensity = normalizedIntensity(layer);
        com.kp.artstudio.creative.effects.EffectEngine.apply(
                pixels, width, height, effectId, intensity, params);
        output.setPixels(pixels, 0, width, 0, 0, width, height);
        return output;
    }

    /** Canonical strength is 0..1 in filterIntensity; effectIntensity is a legacy fallback. */
    static float normalizedIntensity(JSONObject layer) {
        if (layer == null) return 1f;
        double value = layer.has("filterIntensity")
                ? layer.optDouble("filterIntensity", 1.0)
                : layer.optDouble("effectIntensity", 1.0);
        if (!Double.isFinite(value)) return 1f;
        if (value > 1.0 && value <= 100.0) value /= 100.0;
        return (float) Math.max(0.0, Math.min(1.0, value));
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
        if (com.kp.artstudio.creative.text.TypographyEngine.hasExtendedStyle(layer)
                || layer.has("letterSpacing") || layer.has("textStrokeWidth") || layer.has("textBgColor")
                || layer.has("textGradientStart") || layer.has("textGradientEnd")
                || layer.has("shadowRadius") || layer.has("shadowDx") || layer.has("shadowDy")
                || layer.has("shadowColor")) {
            com.kp.artstudio.creative.text.TypographyEngine.draw(canvas, bounds, layer, alpha, null);
            return;
        }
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
        if (com.kp.artstudio.creative.brush.BrushEngine.hasExtendedStyle(layer)) {
            com.kp.artstudio.creative.brush.BrushEngine.draw(canvas, bounds, layer, alpha);
            return;
        }
        String brush = layer.optString("brush", "pen");
        if (!"pen".equals(brush) && !"marker".equals(brush)) {
            drawRasterBrush(canvas, bounds, layer, alpha);
            return;
        }
        // Preserve legacy pen/marker geometry and caps even when mirroring.
        drawLegacyStroke(canvas, bounds, layer, alpha);
        String symmetry = layer.optString("symmetry", "none");
        if ("horizontal".equals(symmetry) || "quad".equals(symmetry)) {
            canvas.save();
            canvas.scale(-1, 1, bounds.centerX(), bounds.centerY());
            drawLegacyStroke(canvas, bounds, layer, alpha);
            canvas.restore();
        }
        if ("vertical".equals(symmetry) || "quad".equals(symmetry)) {
            canvas.save();
            canvas.scale(1, -1, bounds.centerX(), bounds.centerY());
            drawLegacyStroke(canvas, bounds, layer, alpha);
            canvas.restore();
        }
        if ("quad".equals(symmetry)) {
            canvas.save();
            canvas.scale(-1, -1, bounds.centerX(), bounds.centerY());
            drawLegacyStroke(canvas, bounds, layer, alpha);
            canvas.restore();
        }
    }

    private static void drawLegacyStroke(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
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

    /** Uses DrawingEngine for persisted non-legacy brush strokes in preview and export. */
    private static void drawRasterBrush(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        String brush = layer.optString("brush", "round");
        org.json.JSONArray raw = layer.optJSONArray("points");
        if (raw == null || raw.length() < 2) return;
        int width = Math.max(1, Math.round(bounds.width()));
        int height = Math.max(1, Math.round(bounds.height()));
        long pixelCount = (long) width * height;
        if (pixelCount > 4_000_000L) {
            float scale = (float) Math.sqrt(4_000_000d / pixelCount);
            width = Math.max(1, Math.round(width * scale));
            height = Math.max(1, Math.round(height * scale));
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            List<com.kp.artstudio.creative.drawing.DrawingEngine.Point> points = new ArrayList<>();
            for (int i = 0; i + 1 < raw.length(); i += 2) {
                double x = raw.optDouble(i), y = raw.optDouble(i + 1);
                if (!Double.isFinite(x) || !Double.isFinite(y)) continue;
                points.add(new com.kp.artstudio.creative.drawing.DrawingEngine.Point(
                        (float) (x * width), (float) (y * height), 1f));
            }
            if (points.isEmpty()) return;
            com.kp.artstudio.creative.drawing.DrawingEngine.Brush config =
                    new com.kp.artstudio.creative.drawing.DrawingEngine.Brush();
            config.type = brushType(brush);
            config.size = Math.max(1f, Scene.value(layer, "strokeWidth", 8f)
                    * width / Math.max(1f, bounds.width()));
            config.opacity = Math.max(0f, Math.min(1f, alpha / 255f));
            config.color = layer.optInt("color", Color.WHITE);
            config.hardness = Math.max(0f, Math.min(1f,
                    Scene.value(layer, "brushHardness", Scene.value(layer, "hardness", .8f))));
            config.flow = Math.max(0f, Math.min(1f, Scene.value(layer, "flow", 1f)));
            int[] pixels = new int[width * height];
            if (config.type == com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.ERASER) {
                java.util.Arrays.fill(pixels, 0xffffffff);
            }
            com.kp.artstudio.creative.drawing.DrawingEngine.stroke(
                    pixels, width, height, points, config,
                    config.type == com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.ERASER);
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
            Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (config.type == com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.ERASER) {
                strokePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            }
            canvas.drawBitmap(bitmap, null, bounds, strokePaint);
        } finally {
            bitmap.recycle();
        }
    }

    private static com.kp.artstudio.creative.drawing.DrawingEngine.BrushType brushType(String id) {
        switch (id) {
            case "pencil": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.PENCIL;
            case "airbrush": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.AIRBRUSH;
            case "soft": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.SOFT;
            case "ink": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.CALLIGRAPHY;
            case "spray": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.SPRAY;
            case "eraser": return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.ERASER;
            default: return com.kp.artstudio.creative.drawing.DrawingEngine.BrushType.ROUND;
        }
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
