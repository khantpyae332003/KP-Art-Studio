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

    static ColorMatrix preset(String name) {
        ColorMatrix filter = new ColorMatrix();
        switch (name) {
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
            case "natural":
                filter.setSaturation(.92f);
                filter.postConcat(channelCurve(1.04f, 1.02f, 1.01f, 2, 2, 1));
                break;
            case "cinematic":
                filter.setSaturation(.74f);
                filter.postConcat(channelCurve(1.16f, 1.08f, .94f, -15, -3, 11));
                break;
            case "retro":
                filter.setSaturation(.82f);
                filter.postConcat(channelCurve(1.05f, .90f, .72f, 14, 11, 18));
                break;
            case "pastel":
                filter.setSaturation(.65f);
                filter.postConcat(channelCurve(.85f, .87f, .88f, 30, 27, 29));
                break;
            case "noir":
                filter.setSaturation(0);
                filter.postConcat(channelCurve(1.32f, 1.32f, 1.32f, -34, -34, -34));
                break;
            default:
                break;
        }
        return filter;
    }

    private static ColorMatrix channelCurve(float red, float green, float blue, float dr, float dg, float db) {
        return new ColorMatrix(new float[]{red, 0, 0, 0, dr, 0, green, 0, 0, dg,
                0, 0, blue, 0, db, 0, 0, 0, 1, 0});
    }

    private static void drawImage(Canvas canvas, Bitmap bitmap, RectF bounds,
                                  JSONObject layer, Paint paint, Bitmap personMask) {
        ColorMatrix filter = preset(layer.optString("filter"));
        org.json.JSONArray stack = layer.optJSONArray("filterStack");
        if (stack != null) {
            for (int i = 0; i < stack.length(); i++) filter.postConcat(preset(stack.optString(i)));
        }
        float intensity = Scene.value(layer, "filterIntensity", 1);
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
        float hue = Scene.value(layer, "hue", 0);
        if (hue != 0) filter.postConcat(hueRotation(hue));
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
        float black = Scene.value(layer, "blackPoint", 0);
        float white = Scene.value(layer, "whitePoint", 255);
        if (black != 0 || white != 255) {
            float levelGain = 255 / (white - black);
            float levelOffset = -black * levelGain;
            filter.postConcat(channelCurve(levelGain, levelGain, levelGain, levelOffset, levelOffset, levelOffset));
        }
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
        float vignette = Scene.value(layer, "vignette", 0);
        boolean isolated = manualMask || personMask != null || vignette > 0;
        if (isolated) {
            canvas.saveLayer(bounds, paint);
            canvas.clipRect(bounds);
            imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        }
        imagePaint.setColorFilter(new ColorMatrixColorFilter(filter));
        Rect source = layer.optBoolean("cover") ? coverSource(bitmap, bounds, layer) : null;
        Matrix warp = PhotoWarp.matrix(bounds, layer);
        if (warp != null) {
            canvas.save();
            canvas.concat(warp);
        }
        canvas.drawBitmap(bitmap, source, bounds, imagePaint);
        if (vignette > 0) drawVignette(canvas, bounds, vignette);
        if (personMask != null) {
            Paint alphaMask = new Paint(Paint.FILTER_BITMAP_FLAG);
            alphaMask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            canvas.drawBitmap(personMask, null, bounds, alphaMask);
        }
        if (warp != null) canvas.restore();
        if (manualMask) PhotoMask.apply(canvas, bounds, mask);
        if (isolated) canvas.restore();
        paint.setColorFilter(null);
        paint.setXfermode(null);
    }

    private static ColorMatrix hueRotation(float degrees) {
        float cosine = (float) Math.cos(Math.toRadians(degrees));
        float sine = (float) Math.sin(Math.toRadians(degrees));
        float r = .213f, g = .715f, b = .072f;
        return new ColorMatrix(new float[]{
                r + cosine * (1 - r) - sine * r, g - cosine * g - sine * g,
                b - cosine * b + sine * (1 - b), 0, 0,
                r - cosine * r + sine * .143f, g + cosine * (1 - g) + sine * .140f,
                b - cosine * b - sine * .283f, 0, 0,
                r - cosine * r - sine * (1 - r), g - cosine * g + sine * g,
                b + cosine * (1 - b) + sine * b, 0, 0,
                0, 0, 0, 1, 0});
    }

    private static void drawVignette(Canvas canvas, RectF bounds, float strength) {
        Paint darken = new Paint(Paint.ANTI_ALIAS_FLAG);
        darken.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        darken.setShader(new RadialGradient(.5f, .5f, .72f,
                new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(Math.round(210 * strength), 0, 0, 0)},
                new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width(), bounds.height());
        canvas.drawRect(0, 0, 1, 1, darken);
        canvas.restore();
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
        float shadow = Scene.value(layer, "textShadow", 3);
        float outline = Scene.value(layer, "textOutline", 0);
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
        if (layer.has("textBackground")) {
            Paint background = new Paint();
            background.setColor(layer.optInt("textBackground"));
            background.setAlpha(alpha);
            canvas.drawRect(0, 0, bounds.width(), layout.getHeight(), background);
        }
        if (outline > 0) {
            int fill = paint.getColor();
            paint.setColor(Color.BLACK);
            paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(outline);
            layout.draw(canvas);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
        }
        if (shadow > 0) paint.setShadowLayer(shadow, shadow / 3, shadow * 2 / 3, Color.BLACK);
        if (layer.has("textGradient")) {
            int start = layer.optInt("color", Color.WHITE) | 0xff000000;
            int end = layer.optInt("textGradient") | 0xff000000;
            paint.setShader(new LinearGradient(0, 0, 0, Math.max(1, layout.getHeight()),
                    start, end, Shader.TileMode.CLAMP));
            paint.setAlpha(alpha);
        }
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
        boolean smooth = layer.optBoolean("smooth");
        float previousX = firstX, previousY = firstY;
        for (int i = 2; i + 1 < points.length(); i += 2) {
            float x = bounds.left + (float) points.optDouble(i) * bounds.width();
            float y = bounds.top + (float) points.optDouble(i + 1) * bounds.height();
            if (smooth) path.quadTo(previousX, previousY, (previousX + x) / 2, (previousY + y) / 2);
            else path.lineTo(x, y);
            previousX = x;
            previousY = y;
        }
        if (smooth) path.lineTo(previousX, previousY);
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
