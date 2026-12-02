package com.kp.artstudio.creative.color;

import org.json.JSONObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Data-driven specification for non-destructive color and tone adjustments.
 * All slider ranges map linearly via value = rawInt / (double) divisor.
 */
public final class ColorAdjustmentSpec {
    public final String key;
    public final int min;
    public final int max;
    public final int neutral;
    public final int divisor;
    public final String unit;
    public final boolean legacy;

    private ColorAdjustmentSpec(String key, int min, int max, int neutral, int divisor, String unit, boolean legacy) {
        this.key = key;
        this.min = min;
        this.max = max;
        this.neutral = neutral;
        this.divisor = divisor;
        this.unit = unit;
        this.legacy = legacy;
    }

    public double neutralValue() {
        return neutral / (double) divisor;
    }

    public double clampValue(double value) {
        if (!Double.isFinite(value)) return neutralValue();
        double minVal = min / (double) divisor;
        double maxVal = max / (double) divisor;
        return Math.max(minVal, Math.min(maxVal, value));
    }

    public boolean isNeutral(JSONObject layer) {
        if (layer == null || !layer.has(key)) return true;
        double v = layer.optDouble(key, neutralValue());
        if (!Double.isFinite(v)) return true;
        return Math.abs(v - neutralValue()) < 1e-4;
    }

    public static final ColorAdjustmentSpec BRIGHTNESS =
            new ColorAdjustmentSpec("brightness", -100, 100, 0, 1, "", true);
    public static final ColorAdjustmentSpec CONTRAST =
            new ColorAdjustmentSpec("contrast", 0, 200, 100, 100, "x", true);
    public static final ColorAdjustmentSpec SATURATION =
            new ColorAdjustmentSpec("saturation", 0, 200, 100, 100, "x", true);
    public static final ColorAdjustmentSpec EXPOSURE =
            new ColorAdjustmentSpec("exposure", -200, 200, 0, 100, "EV", true);
    public static final ColorAdjustmentSpec TEMPERATURE =
            new ColorAdjustmentSpec("temperature", -60, 60, 0, 1, "", true);
    public static final ColorAdjustmentSpec TINT =
            new ColorAdjustmentSpec("tint", -60, 60, 0, 1, "", true);
    public static final ColorAdjustmentSpec FADE =
            new ColorAdjustmentSpec("fade", 0, 75, 0, 100, "", true);

    public static final ColorAdjustmentSpec VIBRANCE =
            new ColorAdjustmentSpec("vibrance", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec HIGHLIGHTS =
            new ColorAdjustmentSpec("highlights", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec SHADOWS =
            new ColorAdjustmentSpec("shadows", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec WHITES =
            new ColorAdjustmentSpec("whites", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec BLACKS =
            new ColorAdjustmentSpec("blacks", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec GAMMA =
            new ColorAdjustmentSpec("gamma", 25, 250, 100, 100, "", false);
    public static final ColorAdjustmentSpec HUE =
            new ColorAdjustmentSpec("hue", -180, 180, 0, 1, "deg", false);
    public static final ColorAdjustmentSpec CLARITY =
            new ColorAdjustmentSpec("clarity", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec SHARPNESS =
            new ColorAdjustmentSpec("sharpness", 0, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec TEXTURE =
            new ColorAdjustmentSpec("texture", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec DENOISE =
            new ColorAdjustmentSpec("denoise", 0, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec DEHAZE =
            new ColorAdjustmentSpec("dehaze", -100, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec VIGNETTE =
            new ColorAdjustmentSpec("vignette", 0, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec GRAIN =
            new ColorAdjustmentSpec("grain", 0, 100, 0, 100, "", false);
    public static final ColorAdjustmentSpec SPLIT_TONE_HUE =
            new ColorAdjustmentSpec("splitToneHue", 0, 360, 35, 1, "deg", false);
    public static final ColorAdjustmentSpec SPLIT_TONE_AMOUNT =
            new ColorAdjustmentSpec("splitToneAmount", 0, 100, 0, 100, "", false);

    private static final Map<String, ColorAdjustmentSpec> ALL;
    static {
        Map<String, ColorAdjustmentSpec> map = new LinkedHashMap<>();
        ColorAdjustmentSpec[] specs = {
                BRIGHTNESS, CONTRAST, SATURATION, EXPOSURE, TEMPERATURE, TINT, FADE,
                VIBRANCE, HIGHLIGHTS, SHADOWS, WHITES, BLACKS, GAMMA, HUE,
                CLARITY, SHARPNESS, TEXTURE, DENOISE, DEHAZE, VIGNETTE, GRAIN, SPLIT_TONE_HUE, SPLIT_TONE_AMOUNT
        };
        for (ColorAdjustmentSpec spec : specs) {
            map.put(spec.key, spec);
        }
        ALL = Collections.unmodifiableMap(map);
    }

    public static Map<String, ColorAdjustmentSpec> all() {
        return ALL;
    }

    public static ColorAdjustmentSpec find(String key) {
        return key == null ? null : ALL.get(key);
    }

    public static boolean hasExtendedAdjustments(JSONObject layer) {
        if (layer == null) return false;
        for (ColorAdjustmentSpec spec : ALL.values()) {
            if (!spec.legacy && !spec.isNeutral(layer)) {
                return true;
            }
        }
        return false;
    }

    public static void resetAll(JSONObject layer) {
        if (layer == null) return;
        for (String key : ALL.keySet()) {
            layer.remove(key);
        }
        layer.remove("grainSeed");
        layer.remove("levels");
        layer.remove("rgbCurves");
        layer.remove("hslBands");
    }
}
