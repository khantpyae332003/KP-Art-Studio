package com.kp.artstudio.creative.color;

import org.json.JSONArray;
import org.json.JSONObject;

/** Optional schema-1 layer fields. Invalid imported values are ignored without mutating the scene. */
final class ToneLayer {
    private ToneLayer() {}

    static boolean active(JSONObject layer) {
        return layer != null && (layer.has("rgbCurves") || layer.has("levels"));
    }

    static void apply(int[] pixels, int count, JSONObject layer) {
        if (!active(layer)) return;
        int[] identity = ToneMapping.identity();
        int[] master = identity;
        JSONArray levels = layer.optJSONArray("levels");
        if (levels != null && levels.length() == 5) {
            try {
                master = ToneMapping.levels(integer(levels, 0), integer(levels, 1),
                        number(levels, 2), integer(levels, 3), integer(levels, 4));
            } catch (IllegalArgumentException ignored) { /* keep identity */ }
        }
        JSONObject curves = layer.optJSONObject("rgbCurves");
        int[] composite = curve(curves, "master", identity);
        for (int i = 0; i < 256; i++) {
            // Do not mutate the shared identity table.
            if (master == identity) { master = identity.clone(); }
            master[i] = composite[master[i]];
        }
        ToneMapping.apply(pixels, count, master, curve(curves, "red", identity),
                curve(curves, "green", identity), curve(curves, "blue", identity));
    }

    private static int[] curve(JSONObject curves, String key, int[] fallback) {
        JSONArray points = curves == null ? null : curves.optJSONArray(key);
        if (points == null || points.length() < 4 || points.length() > 64
                || points.length() % 2 != 0) return fallback;
        try {
            int[] values = new int[points.length()];
            for (int i = 0; i < values.length; i++) values[i] = integer(points, i);
            return ToneMapping.curve(values);
        } catch (IllegalArgumentException ignored) { return fallback; }
    }

    private static double number(JSONArray array, int index) {
        Object value = array.opt(index);
        if (!(value instanceof Number)) throw new IllegalArgumentException("Expected number");
        double n = ((Number) value).doubleValue();
        if (!Double.isFinite(n)) throw new IllegalArgumentException("Non-finite number");
        return n;
    }

    private static int integer(JSONArray array, int index) {
        double n = number(array, index);
        if (n < 0 || n > 255 || n != Math.rint(n)) throw new IllegalArgumentException("Expected byte");
        return (int) n;
    }
}
