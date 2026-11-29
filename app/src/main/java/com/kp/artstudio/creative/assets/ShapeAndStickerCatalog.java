package com.kp.artstudio.creative.assets;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Original, license-tracked procedural vector shapes, stickers, badges, frames, and speech bubbles.
 * Zero external scraping; all geometry is generated deterministically in-app under GPL-3.0.
 */
public final class ShapeAndStickerCatalog {
    public static final String CAT_BASIC = "basic";
    public static final String CAT_BADGES = "badges";
    public static final String CAT_SPEECH = "speech";
    public static final String CAT_ARROWS = "arrows";
    public static final String CAT_DECOR = "decor";

    public static final class AssetSpec {
        public final String id;
        public final String category;
        public final String label;
        public final String license = "GPL-3.0 (KP Art Studio Original)";

        AssetSpec(String id, String category, String label) {
            this.id = id;
            this.category = category;
            this.label = label;
        }
    }

    private static final Map<String, AssetSpec> REGISTRY = new LinkedHashMap<>();
    private static final List<AssetSpec> ORDERED = new ArrayList<>();

    static {
        reg("rectangle", CAT_BASIC, "Rectangle");
        reg("rounded", CAT_BASIC, "Rounded Rectangle");
        reg("ellipse", CAT_BASIC, "Ellipse");
        reg("triangle", CAT_BASIC, "Triangle");
        reg("diamond", CAT_BASIC, "Diamond");
        reg("hexagon", CAT_BASIC, "Hexagon");
        reg("pentagon", CAT_BASIC, "Pentagon");
        reg("octagon", CAT_BASIC, "Octagon");

        reg("star", CAT_BADGES, "5-Point Star");
        reg("burst_8", CAT_BADGES, "8-Point Burst");
        reg("burst_12", CAT_BADGES, "12-Point Seal");
        reg("shield", CAT_BADGES, "Shield Badge");
        reg("ribbon_tag", CAT_BADGES, "Ribbon Tag");
        reg("pill_badge", CAT_BADGES, "Pill Label");

        reg("speech_round", CAT_SPEECH, "Speech Bubble");
        reg("speech_rect", CAT_SPEECH, "Comic Bubble");
        reg("thought_cloud", CAT_SPEECH, "Thought Cloud");

        reg("arrow", CAT_ARROWS, "Arrow Right");
        reg("arrow_left", CAT_ARROWS, "Arrow Left");
        reg("arrow_up", CAT_ARROWS, "Arrow Up");
        reg("arrow_double", CAT_ARROWS, "Double Arrow");

        reg("heart", CAT_DECOR, "Heart");
        reg("crescent", CAT_DECOR, "Crescent Moon");
        reg("sparkle_4", CAT_DECOR, "4-Point Sparkle");
        reg("frame_corner", CAT_DECOR, "Corner Frame");
        reg("check_mark", CAT_DECOR, "Check Badge");
    }

    private ShapeAndStickerCatalog() {}

    private static void reg(String id, String category, String label) {
        AssetSpec spec = new AssetSpec(id, category, label);
        REGISTRY.put(id, spec);
        ORDERED.add(spec);
    }

    public static List<AssetSpec> all() {
        return Collections.unmodifiableList(ORDERED);
    }

    public static List<AssetSpec> search(String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<AssetSpec> out = new ArrayList<>();
        for (AssetSpec spec : ORDERED) {
            if (category != null && !category.equals(spec.category)) continue;
            if (q.isEmpty() || spec.label.toLowerCase(Locale.ROOT).contains(q)
                    || spec.id.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(spec);
            }
        }
        return out;
    }

    public static boolean supports(String shapeId) {
        return shapeId != null && REGISTRY.containsKey(shapeId);
    }

    public static void draw(Canvas canvas, RectF bounds, JSONObject layer, int alpha) {
        String shape = layer.optString("shape", "rectangle");
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(layer.optInt("color", 0xff64e6ca));
        paint.setAlpha(alpha);

        float strokeW = (float) layer.optDouble("shapeStrokeWidth", 0.0);
        if (strokeW > 0f && layer.optBoolean("outlineOnly", false)) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.min(48f, strokeW));
            paint.setStrokeJoin(Paint.Join.ROUND);
        } else {
            paint.setStyle(Paint.Style.FILL);
        }

        Path path = buildPath(shape, bounds);
        if (path != null) {
            canvas.drawPath(path, paint);
            if (strokeW > 0f && !layer.optBoolean("outlineOnly", false)) {
                Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(Math.min(48f, strokeW));
                stroke.setStrokeJoin(Paint.Join.ROUND);
                stroke.setColor(layer.optInt("shapeStrokeColor", Color.WHITE));
                stroke.setAlpha(alpha);
                canvas.drawPath(path, stroke);
            }
        }
    }

    private static Path buildPath(String shape, RectF b) {
        Path p = new Path();
        float w = b.width();
        float h = b.height();
        float cx = b.centerX();
        float cy = b.centerY();
        switch (shape) {
            case "rectangle":
                p.addRect(b, Path.Direction.CW);
                return p;
            case "rounded":
                p.addRoundRect(b, Math.min(w, h) * 0.18f, Math.min(w, h) * 0.18f, Path.Direction.CW);
                return p;
            case "ellipse":
                p.addOval(b, Path.Direction.CW);
                return p;
            case "triangle":
                p.moveTo(cx, b.top);
                p.lineTo(b.right, b.bottom);
                p.lineTo(b.left, b.bottom);
                p.close();
                return p;
            case "diamond":
                p.moveTo(cx, b.top);
                p.lineTo(b.right, cy);
                p.lineTo(cx, b.bottom);
                p.lineTo(b.left, cy);
                p.close();
                return p;
            case "pentagon":
                return regularPolygon(cx, cy, Math.min(w, h) * 0.48f, 5, -90);
            case "hexagon":
                return regularPolygon(cx, cy, Math.min(w, h) * 0.48f, 6, -90);
            case "octagon":
                return regularPolygon(cx, cy, Math.min(w, h) * 0.48f, 8, -67.5f);
            case "star":
                return starPath(cx, cy, Math.min(w, h) * 0.48f, Math.min(w, h) * 0.21f, 5);
            case "burst_8":
                return starPath(cx, cy, Math.min(w, h) * 0.48f, Math.min(w, h) * 0.30f, 8);
            case "burst_12":
                return starPath(cx, cy, Math.min(w, h) * 0.48f, Math.min(w, h) * 0.36f, 12);
            case "sparkle_4":
                return starPath(cx, cy, Math.min(w, h) * 0.48f, Math.min(w, h) * 0.14f, 4);
            case "shield":
                p.moveTo(cx, b.top);
                p.lineTo(b.right - w * 0.08f, b.top + h * 0.16f);
                p.lineTo(b.right - w * 0.10f, b.top + h * 0.56f);
                p.quadTo(b.right - w * 0.16f, b.bottom - h * 0.12f, cx, b.bottom);
                p.quadTo(b.left + w * 0.16f, b.bottom - h * 0.12f, b.left + w * 0.10f, b.top + h * 0.56f);
                p.lineTo(b.left + w * 0.08f, b.top + h * 0.16f);
                p.close();
                return p;
            case "ribbon_tag":
                p.moveTo(b.left, b.top + h * 0.2f);
                p.lineTo(b.right - w * 0.15f, b.top + h * 0.2f);
                p.lineTo(b.right, cy);
                p.lineTo(b.right - w * 0.15f, b.bottom - h * 0.2f);
                p.lineTo(b.left, b.bottom - h * 0.2f);
                p.lineTo(b.left + w * 0.1f, cy);
                p.close();
                return p;
            case "pill_badge":
                p.addRoundRect(b.left, b.top + h * 0.22f, b.right, b.bottom - h * 0.22f, h * 0.28f, h * 0.28f, Path.Direction.CW);
                return p;
            case "speech_round":
                p.addOval(b.left, b.top, b.right, b.bottom - h * 0.18f, Path.Direction.CW);
                p.moveTo(b.left + w * 0.28f, b.bottom - h * 0.24f);
                p.lineTo(b.left + w * 0.18f, b.bottom);
                p.lineTo(b.left + w * 0.45f, b.bottom - h * 0.20f);
                p.close();
                return p;
            case "speech_rect":
                p.addRoundRect(b.left, b.top, b.right, b.bottom - h * 0.18f, w * 0.12f, h * 0.12f, Path.Direction.CW);
                p.moveTo(b.left + w * 0.24f, b.bottom - h * 0.18f);
                p.lineTo(b.left + w * 0.15f, b.bottom);
                p.lineTo(b.left + w * 0.42f, b.bottom - h * 0.18f);
                p.close();
                return p;
            case "thought_cloud":
                p.addCircle(b.left + w * 0.30f, b.top + h * 0.42f, Math.min(w, h) * 0.22f, Path.Direction.CW);
                p.addCircle(b.left + w * 0.52f, b.top + h * 0.30f, Math.min(w, h) * 0.26f, Path.Direction.CW);
                p.addCircle(b.left + w * 0.72f, b.top + h * 0.44f, Math.min(w, h) * 0.20f, Path.Direction.CW);
                p.addRoundRect(b.left + w * 0.16f, b.top + h * 0.38f, b.right - w * 0.14f, b.bottom - h * 0.26f,
                        h * 0.18f, h * 0.18f, Path.Direction.CW);
                p.addCircle(b.left + w * 0.24f, b.bottom - h * 0.16f, Math.min(w, h) * 0.07f, Path.Direction.CW);
                p.addCircle(b.left + w * 0.14f, b.bottom - h * 0.05f, Math.min(w, h) * 0.045f, Path.Direction.CW);
                return p;
            case "arrow":
                p.moveTo(b.left, b.top + h * 0.32f);
                p.lineTo(b.left + w * 0.62f, b.top + h * 0.32f);
                p.lineTo(b.left + w * 0.62f, b.top + h * 0.12f);
                p.lineTo(b.right, cy);
                p.lineTo(b.left + w * 0.62f, b.bottom - h * 0.12f);
                p.lineTo(b.left + w * 0.62f, b.bottom - h * 0.32f);
                p.lineTo(b.left, b.bottom - h * 0.32f);
                p.close();
                return p;
            case "arrow_left":
                p.moveTo(b.right, b.top + h * 0.32f);
                p.lineTo(b.left + w * 0.38f, b.top + h * 0.32f);
                p.lineTo(b.left + w * 0.38f, b.top + h * 0.12f);
                p.lineTo(b.left, cy);
                p.lineTo(b.left + w * 0.38f, b.bottom - h * 0.12f);
                p.lineTo(b.left + w * 0.38f, b.bottom - h * 0.32f);
                p.lineTo(b.right, b.bottom - h * 0.32f);
                p.close();
                return p;
            case "arrow_up":
                p.moveTo(cx, b.top);
                p.lineTo(b.right - w * 0.12f, b.top + h * 0.38f);
                p.lineTo(b.right - w * 0.32f, b.top + h * 0.38f);
                p.lineTo(b.right - w * 0.32f, b.bottom);
                p.lineTo(b.left + w * 0.32f, b.bottom);
                p.lineTo(b.left + w * 0.32f, b.top + h * 0.38f);
                p.lineTo(b.left + w * 0.12f, b.top + h * 0.38f);
                p.close();
                return p;
            case "arrow_double":
                p.moveTo(b.left, cy);
                p.lineTo(b.left + w * 0.25f, b.top + h * 0.18f);
                p.lineTo(b.left + w * 0.25f, b.top + h * 0.36f);
                p.lineTo(b.right - w * 0.25f, b.top + h * 0.36f);
                p.lineTo(b.right - w * 0.25f, b.top + h * 0.18f);
                p.lineTo(b.right, cy);
                p.lineTo(b.right - w * 0.25f, b.bottom - h * 0.18f);
                p.lineTo(b.right - w * 0.25f, b.bottom - h * 0.36f);
                p.lineTo(b.left + w * 0.25f, b.bottom - h * 0.36f);
                p.lineTo(b.left + w * 0.25f, b.bottom - h * 0.18f);
                p.close();
                return p;
            case "heart":
                p.moveTo(cx, b.bottom - h * 0.08f);
                p.cubicTo(b.left - w * 0.10f, b.top + h * 0.56f, b.left + w * 0.08f, b.top + h * 0.06f, cx, b.top + h * 0.32f);
                p.cubicTo(b.right - w * 0.08f, b.top + h * 0.06f, b.right + w * 0.10f, b.top + h * 0.56f, cx, b.bottom - h * 0.08f);
                p.close();
                return p;
            case "crescent": {
                Path outer = new Path();
                outer.addCircle(cx, cy, Math.min(w, h) * 0.45f, Path.Direction.CW);
                Path inner = new Path();
                inner.addCircle(cx + w * 0.18f, cy - h * 0.08f, Math.min(w, h) * 0.38f, Path.Direction.CW);
                outer.op(inner, Path.Op.DIFFERENCE);
                return outer;
            }
            case "frame_corner":
                p.addRect(b.left, b.top, b.right, b.top + h * 0.14f, Path.Direction.CW);
                p.addRect(b.left, b.top, b.left + w * 0.14f, b.bottom, Path.Direction.CW);
                return p;
            case "check_mark":
                p.moveTo(b.left + w * 0.15f, cy + h * 0.02f);
                p.lineTo(b.left + w * 0.38f, b.bottom - h * 0.22f);
                p.lineTo(b.right - w * 0.14f, b.top + h * 0.22f);
                p.lineTo(b.right - w * 0.24f, b.top + h * 0.14f);
                p.lineTo(b.left + w * 0.38f, b.bottom - h * 0.36f);
                p.lineTo(b.left + w * 0.24f, cy - h * 0.06f);
                p.close();
                return p;
            default:
                p.addRect(b, Path.Direction.CW);
                return p;
        }
    }

    private static Path regularPolygon(float cx, float cy, float radius, int sides, float startDeg) {
        Path p = new Path();
        for (int i = 0; i < sides; i++) {
            double angle = Math.toRadians(startDeg + (360.0 / sides) * i);
            float x = cx + (float) (Math.cos(angle) * radius);
            float y = cy + (float) (Math.sin(angle) * radius);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private static Path starPath(float cx, float cy, float outerR, float innerR, int points) {
        Path p = new Path();
        int total = points * 2;
        for (int i = 0; i < total; i++) {
            double angle = Math.toRadians(-90 + (180.0 / points) * i);
            float r = (i % 2 == 0) ? outerR : innerR;
            float x = cx + (float) (Math.cos(angle) * r);
            float y = cy + (float) (Math.sin(angle) * r);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }
}
