package com.kp.artstudio.creative.filters;

import com.kp.artstudio.creative.color.ColorAdjustmentSpec;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable definition of a non-destructive color/effect preset.
 */
public final class FilterPreset {
    public static final String CATEGORY_ESSENTIAL = "essential";
    public static final String CATEGORY_CINEMATIC = "cinematic";
    public static final String CATEGORY_WARM_COOL = "warm_cool";
    public static final String CATEGORY_VINTAGE = "vintage";
    public static final String CATEGORY_MONO = "mono";
    public static final String CATEGORY_PASTEL_DUOTONE = "pastel_duotone";
    public static final String CATEGORY_EFFECTS = "effects";

    public static final String EFFECT_NONE = "none";
    public static final String EFFECT_DUOTONE = "duotone";
    public static final String EFFECT_NEON = "neon";
    public static final String EFFECT_CHROMATIC = "chromatic";
    public static final String EFFECT_PIXELATE = "pixelate";
    public static final String EFFECT_HALFTONE = "halftone";
    public static final String EFFECT_BLUR = "blur";
    public static final String EFFECT_LIGHT_LEAK = "light_leak";
    public static final String EFFECT_GLITCH = "glitch";
    public static final String EFFECT_SKETCH = "sketch";

    public final String id;
    public final String category;
    public final String label;
    public final boolean legacy;
    public final float[] matrix20;
    public final Map<String, Double> adjustments;
    public final String effectType;
    public final int primaryColor;
    public final int secondaryColor;

    public FilterPreset(String id, String category, String label, boolean legacy,
                        float[] matrix20, Map<String, Double> adjustments,
                        String effectType, int primaryColor, int secondaryColor) {
        this.id = id == null ? "" : id;
        this.category = category == null ? CATEGORY_ESSENTIAL : category;
        this.label = label == null ? this.id : label;
        this.legacy = legacy;
        this.matrix20 = matrix20 == null ? null : matrix20.clone();
        this.adjustments = adjustments == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(adjustments));
        this.effectType = effectType == null ? EFFECT_NONE : effectType;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
    }

    public boolean hasSpatialOrStylisticEffect() {
        return !EFFECT_NONE.equals(effectType);
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("schema", 1);
            obj.put("id", id);
            obj.put("category", category);
            obj.put("label", label);
            obj.put("effectType", effectType);
            obj.put("primaryColor", primaryColor);
            obj.put("secondaryColor", secondaryColor);
            if (matrix20 != null) {
                JSONArray arr = new JSONArray();
                for (float v : matrix20) arr.put((double) v);
                obj.put("matrix20", arr);
            }
            if (!adjustments.isEmpty()) {
                JSONObject adj = new JSONObject();
                for (Map.Entry<String, Double> entry : adjustments.entrySet()) {
                    adj.put(entry.getKey(), entry.getValue());
                }
                obj.put("adjustments", adj);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return obj;
    }

    public static FilterPreset fromJson(String jsonText) {
        if (jsonText == null || jsonText.length() > 16384) {
            throw new IllegalArgumentException("Preset JSON is missing or exceeds 16 KiB");
        }
        try {
            JSONObject obj = new JSONObject(jsonText);
            String id = sanitizeId(obj.optString("id", ""));
            if (id.isEmpty()) {
                throw new IllegalArgumentException("Preset id is required");
            }
            String category = obj.optString("category", CATEGORY_ESSENTIAL);
            String label = obj.optString("label", id).trim();
            if (label.isEmpty() || label.length() > 64) {
                throw new IllegalArgumentException("Preset label must be 1-64 chars");
            }
            String effectType = obj.optString("effectType", EFFECT_NONE);
            if (!isSupportedEffect(effectType)) {
                throw new IllegalArgumentException("Unsupported effectType: " + effectType);
            }
            float[] matrix = null;
            if (obj.has("matrix20")) {
                JSONArray arr = obj.getJSONArray("matrix20");
                if (arr.length() != 20) {
                    throw new IllegalArgumentException("matrix20 must have 20 elements");
                }
                matrix = new float[20];
                for (int i = 0; i < 20; i++) {
                    double v = arr.getDouble(i);
                    if (!Double.isFinite(v) || Math.abs(v) > 512.0) {
                        throw new IllegalArgumentException("Invalid matrix element at " + i);
                    }
                    matrix[i] = (float) v;
                }
            }
            Map<String, Double> adj = new LinkedHashMap<>();
            if (obj.has("adjustments")) {
                JSONObject adjObj = obj.getJSONObject("adjustments");
                Iterator<String> keys = adjObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    ColorAdjustmentSpec spec = ColorAdjustmentSpec.find(k);
                    if (spec == null) {
                        throw new IllegalArgumentException("Unknown adjustment key: " + k);
                    }
                    double val = adjObj.getDouble(k);
                    if (!Double.isFinite(val)) {
                        throw new IllegalArgumentException("Non-finite value for " + k);
                    }
                    adj.put(k, spec.clampValue(val));
                }
            }
            int primary = obj.optInt("primaryColor", 0xff1e3a8a);
            int secondary = obj.optInt("secondaryColor", 0xfffdba74);
            return new FilterPreset(id, category, label, false, matrix, adj, effectType, primary, secondary);
        } catch (JSONException e) {
            throw new IllegalArgumentException("Malformed preset JSON", e);
        }
    }

    private static String sanitizeId(String raw) {
        String trimmed = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (!trimmed.matches("[a-z0-9_\\-]{1,48}")) {
            return "";
        }
        return trimmed;
    }

    private static boolean isSupportedEffect(String effectType) {
        return EFFECT_NONE.equals(effectType)
                || EFFECT_DUOTONE.equals(effectType)
                || EFFECT_NEON.equals(effectType)
                || EFFECT_CHROMATIC.equals(effectType)
                || EFFECT_PIXELATE.equals(effectType)
                || EFFECT_HALFTONE.equals(effectType)
                || EFFECT_BLUR.equals(effectType)
                || EFFECT_LIGHT_LEAK.equals(effectType)
                || EFFECT_GLITCH.equals(effectType)
                || EFFECT_SKETCH.equals(effectType);
    }
}
