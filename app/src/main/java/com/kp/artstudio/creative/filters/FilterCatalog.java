package com.kp.artstudio.creative.filters;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Catalog of legacy and original non-destructive filter presets.
 * Preserves Alpha 01/02 legacy IDs and exact matrices while adding distinct categorized presets.
 */
public final class FilterCatalog {
    private static final Map<String, FilterPreset> BUILT_IN = new LinkedHashMap<>();
    private static final List<FilterPreset> ORDERED = new ArrayList<>();

    static {
        // Legacy Alpha 01 / 02 presets (exact IDs and matrices preserved)
        reg(new FilterPreset("", FilterPreset.CATEGORY_ESSENTIAL, "Normal", true, null, null,
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("mono", FilterPreset.CATEGORY_MONO, "Mono", true,
                satMatrix(0f), null, FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("vivid", FilterPreset.CATEGORY_ESSENTIAL, "Vivid", true,
                satMatrix(1.6f), null, FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("warm", FilterPreset.CATEGORY_WARM_COOL, "Warm", true,
                new float[]{1.1f,0,0,0,8, 0,1,0,0,0, 0,0,.88f,0,0, 0,0,0,1,0}, null,
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("invert", FilterPreset.CATEGORY_EFFECTS, "Invert", true,
                new float[]{-1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0}, null,
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("cool", FilterPreset.CATEGORY_WARM_COOL, "Cool", true,
                new float[]{.9f,0,0,0,0, 0,1,0,0,1, 0,0,1.12f,0,8, 0,0,0,1,0}, null,
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("film", FilterPreset.CATEGORY_VINTAGE, "Faded film", true,
                concat(satMatrix(0.72f), new float[]{.92f,0,0,0,20, 0,.9f,0,0,12, 0,0,.82f,0,20, 0,0,0,1,0}),
                null, FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("sepia", FilterPreset.CATEGORY_VINTAGE, "Sepia", true,
                new float[]{.393f,.769f,.189f,0,0, .349f,.686f,.168f,0,0, .272f,.534f,.131f,0,0, 0,0,0,1,0},
                null, FilterPreset.EFFECT_NONE, 0, 0));

        // Natural / Essential
        reg(new FilterPreset("natural_clean", FilterPreset.CATEGORY_ESSENTIAL, "Natural Clean", false,
                null, mapOf("vibrance", 0.22, "clarity", 0.15, "shadows", 0.12, "highlights", -0.10),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("crisp_daylight", FilterPreset.CATEGORY_ESSENTIAL, "Crisp Daylight", false,
                null, mapOf("exposure", 0.18, "contrast", 1.12, "vibrance", 0.28, "sharpness", 0.25, "dehaze", 0.18),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("soft_matte", FilterPreset.CATEGORY_ESSENTIAL, "Soft Matte", false,
                null, mapOf("fade", 0.28, "contrast", 0.92, "highlights", -0.25, "shadows", 0.22, "saturation", 0.90),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("studio_portrait", FilterPreset.CATEGORY_ESSENTIAL, "Studio Portrait", false,
                null, mapOf("temperature", 6.0, "vibrance", 0.16, "shadows", 0.25, "highlights", -0.18, "clarity", -0.12),
                FilterPreset.EFFECT_NONE, 0, 0));

        // Cinematic
        reg(new FilterPreset("cinematic_teal_orange", FilterPreset.CATEGORY_CINEMATIC, "Teal & Orange", false,
                new float[]{1.08f,0,0,0,4, 0,0.98f,0,0,2, 0,0,1.06f,0,6, 0,0,0,1,0},
                mapOf("contrast", 1.16, "shadows", -0.12, "splitToneHue", 195.0, "splitToneAmount", 0.35, "vignette", 0.25),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("noir_cinema", FilterPreset.CATEGORY_CINEMATIC, "Noir Cinema", false,
                satMatrix(0f),
                mapOf("contrast", 1.38, "blacks", -0.25, "whites", 0.20, "vignette", 0.42, "grain", 0.28),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("golden_hour", FilterPreset.CATEGORY_CINEMATIC, "Golden Hour", false,
                new float[]{1.12f,0.04f,0,0,10, 0,1.02f,0,0,4, 0,0,0.84f,0,-6, 0,0,0,1,0},
                mapOf("vibrance", 0.26, "fade", 0.10, "highlights", -0.15, "vignette", 0.20),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("moonlight_blue", FilterPreset.CATEGORY_CINEMATIC, "Moonlight Blue", false,
                new float[]{0.86f,0,0,0,-4, 0,0.95f,0,0,2, 0,0,1.18f,0,14, 0,0,0,1,0},
                mapOf("exposure", -0.22, "contrast", 1.15, "saturation", 0.82, "vignette", 0.32),
                FilterPreset.EFFECT_NONE, 0, 0));

        // Warm / Cool
        reg(new FilterPreset("amber_glow", FilterPreset.CATEGORY_WARM_COOL, "Amber Glow", false,
                null, mapOf("temperature", 26.0, "tint", 6.0, "vibrance", 0.20, "gamma", 1.08),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("arctic_frost", FilterPreset.CATEGORY_WARM_COOL, "Arctic Frost", false,
                null, mapOf("temperature", -28.0, "tint", -4.0, "whites", 0.22, "clarity", 0.20, "saturation", 0.88),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("sunset_coral", FilterPreset.CATEGORY_WARM_COOL, "Sunset Coral", false,
                null, mapOf("temperature", 18.0, "tint", 16.0, "vibrance", 0.32, "shadows", 0.18),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("nordic_slate", FilterPreset.CATEGORY_WARM_COOL, "Nordic Slate", false,
                null, mapOf("temperature", -18.0, "saturation", 0.68, "contrast", 1.14, "fade", 0.16, "blacks", -0.14),
                FilterPreset.EFFECT_NONE, 0, 0));

        // Vintage / Film / Retro
        reg(new FilterPreset("retro_gold", FilterPreset.CATEGORY_VINTAGE, "Retro Gold", false,
                new float[]{1.06f,0.03f,0,0,12, 0,1.01f,0,0,8, 0,0,0.82f,0,10, 0,0,0,1,0},
                mapOf("fade", 0.18, "grain", 0.22, "contrast", 1.08, "vibrance", 0.15),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("instant_fade", FilterPreset.CATEGORY_VINTAGE, "Instant Fade", false,
                new float[]{0.96f,0,0,0,14, 0,0.98f,0,0,12, 0,0,0.92f,0,18, 0,0,0,1,0},
                mapOf("fade", 0.32, "tint", -8.0, "grain", 0.16, "vignette", 0.26),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("emerald_film", FilterPreset.CATEGORY_VINTAGE, "Emerald Film", false,
                new float[]{0.90f,0,0,0,4, 0,1.05f,0,0,10, 0,0,0.96f,0,12, 0,0,0,1,0},
                mapOf("contrast", 1.12, "fade", 0.14, "grain", 0.20, "shadows", 0.15),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("chrome_70s", FilterPreset.CATEGORY_VINTAGE, "70s Chrome", false,
                null, mapOf("temperature", 14.0, "contrast", 1.24, "saturation", 1.18, "fade", 0.12, "grain", 0.24),
                FilterPreset.EFFECT_NONE, 0, 0));

        // Mono
        reg(new FilterPreset("silver_gelatin", FilterPreset.CATEGORY_MONO, "Silver Gelatin", false,
                satMatrix(0f), mapOf("contrast", 1.22, "highlights", -0.12, "shadows", 0.14, "grain", 0.18),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("high_contrast_bw", FilterPreset.CATEGORY_MONO, "High Contrast B&W", false,
                satMatrix(0f), mapOf("contrast", 1.55, "whites", 0.25, "blacks", -0.30, "clarity", 0.35),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("warm_charcoal", FilterPreset.CATEGORY_MONO, "Warm Charcoal", false,
                concat(satMatrix(0f), new float[]{1.04f,0,0,0,10, 0,1.0f,0,0,6, 0,0,0.92f,0,0, 0,0,0,1,0}),
                mapOf("fade", 0.16, "vignette", 0.28),
                FilterPreset.EFFECT_NONE, 0, 0));

        // Pastel & Duotone
        reg(new FilterPreset("pastel_blush", FilterPreset.CATEGORY_PASTEL_DUOTONE, "Pastel Blush", false,
                null, mapOf("exposure", 0.22, "contrast", 0.84, "saturation", 0.78, "fade", 0.24, "tint", 14.0),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("pastel_mint", FilterPreset.CATEGORY_PASTEL_DUOTONE, "Pastel Mint", false,
                null, mapOf("exposure", 0.18, "contrast", 0.86, "saturation", 0.76, "fade", 0.22, "temperature", -10.0, "tint", -14.0),
                FilterPreset.EFFECT_NONE, 0, 0));
        reg(new FilterPreset("duotone_cobalt_peach", FilterPreset.CATEGORY_PASTEL_DUOTONE, "Cobalt & Peach", false,
                null, null, FilterPreset.EFFECT_DUOTONE, 0xff162c6b, 0xffffb88c));
        reg(new FilterPreset("duotone_plum_gold", FilterPreset.CATEGORY_PASTEL_DUOTONE, "Plum & Gold", false,
                null, null, FilterPreset.EFFECT_DUOTONE, 0xff3b114d, 0xffffd86b));

        // Creative / Spatial Effects
        reg(new FilterPreset("neon_edge", FilterPreset.CATEGORY_EFFECTS, "Neon Edge", false,
                null, null, FilterPreset.EFFECT_NEON, 0xff00f5d4, 0xffff2a85));
        reg(new FilterPreset("chromatic_shift", FilterPreset.CATEGORY_EFFECTS, "Chromatic Shift", false,
                null, null, FilterPreset.EFFECT_CHROMATIC, 0, 0));
        reg(new FilterPreset("pixel_mosaic", FilterPreset.CATEGORY_EFFECTS, "Pixel Mosaic", false,
                null, null, FilterPreset.EFFECT_PIXELATE, 0, 0));
        reg(new FilterPreset("halftone_dots", FilterPreset.CATEGORY_EFFECTS, "Halftone Print", false,
                null, null, FilterPreset.EFFECT_HALFTONE, 0xff111827, 0xfffef9ef));
        reg(new FilterPreset("soft_blur", FilterPreset.CATEGORY_EFFECTS, "Dream Blur", false,
                null, mapOf("fade", 0.10), FilterPreset.EFFECT_BLUR, 0, 0));
        reg(new FilterPreset("warm_light_leak", FilterPreset.CATEGORY_EFFECTS, "Light Leak", false,
                null, mapOf("fade", 0.12), FilterPreset.EFFECT_LIGHT_LEAK, 0xffff7b3d, 0xffffd166));
        reg(new FilterPreset("scanline_glitch", FilterPreset.CATEGORY_EFFECTS, "Scanline Glitch", false,
                null, null, FilterPreset.EFFECT_GLITCH, 0, 0));
        reg(new FilterPreset("ink_sketch", FilterPreset.CATEGORY_EFFECTS, "Ink Sketch", false,
                null, null, FilterPreset.EFFECT_SKETCH, 0xff141923, 0xfff8f7f2));
    }

    private FilterCatalog() {}

    private static void reg(FilterPreset preset) {
        BUILT_IN.put(preset.id, preset);
        ORDERED.add(preset);
    }

    public static FilterPreset find(String id) {
        if (id == null) return BUILT_IN.get("");
        FilterPreset found = BUILT_IN.get(id);
        return found != null ? found : BUILT_IN.get("");
    }

    public static List<FilterPreset> all() {
        return Collections.unmodifiableList(ORDERED);
    }

    public static List<FilterPreset> byCategory(String category) {
        List<FilterPreset> list = new ArrayList<>();
        for (FilterPreset preset : ORDERED) {
            if (category == null || category.equals(preset.category)) {
                list.add(preset);
            }
        }
        return list;
    }

    public static int nonLegacyCount() {
        int count = 0;
        for (FilterPreset preset : ORDERED) {
            if (!preset.legacy) count++;
        }
        return count;
    }

    private static float[] satMatrix(float sat) {
        float invSat = 1f - sat;
        float R = 0.213f * invSat;
        float G = 0.715f * invSat;
        float B = 0.072f * invSat;
        return new float[]{
                R + sat, G, B, 0, 0,
                R, G + sat, B, 0, 0,
                R, G, B + sat, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] concat(float[] first, float[] second) {
        float[] out = new float[20];
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 5; col++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += second[row * 5 + k] * first[k * 5 + col];
                }
                if (col == 4) sum += second[row * 5 + 4];
                out[row * 5 + col] = sum;
            }
        }
        return out;
    }

    private static Map<String, Double> mapOf(Object... kv) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        }
        return map;
    }
}
