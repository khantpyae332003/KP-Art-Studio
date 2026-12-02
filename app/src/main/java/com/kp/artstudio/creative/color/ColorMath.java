package com.kp.artstudio.creative.color;

import com.kp.artstudio.creative.filters.FilterCatalog;
import com.kp.artstudio.creative.filters.FilterPreset;

import org.json.JSONObject;

import java.util.Map;

/**
 * Pure-Java deterministic color, tone-curve, spatial effect and histogram engine.
 * Designed for identical behavior on JVM unit tests and Android Bitmap pipelines.
 */
public final class ColorMath {
    private ColorMath() {}

    public static boolean needsPixelPipeline(JSONObject layer) {
        if (layer == null) return false;
        if (ColorAdjustmentSpec.hasExtendedAdjustments(layer) || ToneLayer.active(layer) || SelectiveHsl.active(layer)) return true;
        String filterId = layer.optString("filter", "");
        FilterPreset preset = resolvePreset(layer, filterId);
        return preset != null && (!preset.adjustments.isEmpty() || preset.hasSpatialOrStylisticEffect());
    }

    public static FilterPreset resolvePreset(JSONObject layer, String filterId) {
        if (layer != null && layer.has("customFilterJson")) {
            try {
                return FilterPreset.fromJson(layer.optString("customFilterJson"));
            } catch (IllegalArgumentException ignored) {
                // Fall back to built-in catalog if custom JSON is malformed.
            }
        }
        return FilterCatalog.find(filterId);
    }

    /**
     * Builds the 4x5 color matrix for legacy filters + hue + saturation + exposure/contrast/brightness/temp/tint/fade.
     * Matches SceneRenderer's legacy math identically when hue and preset adjustments are neutral.
     */
    public static float[] buildColorMatrix20(JSONObject layer) {
        float[] matrix = identity20();
        String filterId = layer == null ? "" : layer.optString("filter", "");
        FilterPreset preset = resolvePreset(layer, filterId);
        float intensity = layer == null ? 1f : (float) clampFinite(layer.optDouble("filterIntensity", 1.0), 0.0, 1.0, 1.0);

        if (preset != null && preset.matrix20 != null) {
            System.arraycopy(preset.matrix20, 0, matrix, 0, 20);
            if (intensity != 1f) {
                for (int i = 0; i < 20; i++) {
                    float neutral = (i % 6 == 0) ? 1f : 0f;
                    matrix[i] = neutral + (matrix[i] - neutral) * intensity;
                }
            }
        }

        double satVal = param(layer, preset, intensity, ColorAdjustmentSpec.SATURATION);
        if (Math.abs(satVal - 1.0) > 1e-4) {
            matrix = concat20(matrix, saturation20((float) satVal));
        }

        double hueDeg = param(layer, preset, intensity, ColorAdjustmentSpec.HUE);
        if (Math.abs(hueDeg) > 1e-3) {
            matrix = concat20(matrix, hueRotation20((float) hueDeg));
        }

        float contrast = (float) param(layer, preset, intensity, ColorAdjustmentSpec.CONTRAST);
        float fade = (float) param(layer, preset, intensity, ColorAdjustmentSpec.FADE);
        float exposure = (float) Math.pow(2.0, param(layer, preset, intensity, ColorAdjustmentSpec.EXPOSURE));
        float temperature = (float) param(layer, preset, intensity, ColorAdjustmentSpec.TEMPERATURE);
        float tint = (float) param(layer, preset, intensity, ColorAdjustmentSpec.TINT);
        float brightness = (float) param(layer, preset, intensity, ColorAdjustmentSpec.BRIGHTNESS);

        float gain = exposure * contrast * (1f - fade);
        float offset = (brightness + 127.5f * (1f - contrast)) * (1f - fade) + fade * 127.5f;
        float[] tone = new float[]{
                gain, 0, 0, 0, offset + temperature + tint / 2f,
                0, gain, 0, 0, offset - tint,
                0, 0, gain, 0, offset - temperature + tint / 2f,
                0, 0, 0, 1, 0
        };
        return concat20(matrix, tone);
    }

    public static void applyColorMatrixOnly(int[] pixels, float[] m) {
        if (pixels == null || m == null || m.length != 20) return;
        for (int i = 0; i < pixels.length; i++) {
            int argb = pixels[i];
            int a = (argb >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (argb >>> 16) & 0xff;
            int g = (argb >>> 8) & 0xff;
            int b = argb & 0xff;
            int nr = clampByte(Math.round(m[0] * r + m[1] * g + m[2] * b + m[4]));
            int ng = clampByte(Math.round(m[5] * r + m[6] * g + m[7] * b + m[9]));
            int nb = clampByte(Math.round(m[10] * r + m[11] * g + m[12] * b + m[14]));
            pixels[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
    }

    /**
     * Applies extended non-destructive adjustments and spatial/stylistic preset effects
     * to an unpremultiplied ARGB pixel buffer. Preserves alpha and transparent pixels.
     */
    public static void applyExtendedPipeline(int[] pixels, int width, int height,
                                             JSONObject layer, boolean matrixAlreadyApplied) {
        if (pixels == null || width <= 0 || height <= 0 || pixels.length < width * height) return;
        String filterId = layer == null ? "" : layer.optString("filter", "");
        FilterPreset preset = resolvePreset(layer, filterId);
        float intensity = layer == null ? 1f : (float) clampFinite(layer.optDouble("filterIntensity", 1.0), 0.0, 1.0, 1.0);

        if (!matrixAlreadyApplied) {
            applyColorMatrixOnly(pixels, buildColorMatrix20(layer));
        }

        double highlights = param(layer, preset, intensity, ColorAdjustmentSpec.HIGHLIGHTS);
        double shadows = param(layer, preset, intensity, ColorAdjustmentSpec.SHADOWS);
        double whites = param(layer, preset, intensity, ColorAdjustmentSpec.WHITES);
        double blacks = param(layer, preset, intensity, ColorAdjustmentSpec.BLACKS);
        double gamma = param(layer, preset, intensity, ColorAdjustmentSpec.GAMMA);
        double dehaze = param(layer, preset, intensity, ColorAdjustmentSpec.DEHAZE);
        double vibrance = param(layer, preset, intensity, ColorAdjustmentSpec.VIBRANCE);
        double splitToneHue = param(layer, preset, intensity, ColorAdjustmentSpec.SPLIT_TONE_HUE);
        double splitToneAmount = param(layer, preset, intensity, ColorAdjustmentSpec.SPLIT_TONE_AMOUNT);
        double clarity = param(layer, preset, intensity, ColorAdjustmentSpec.CLARITY);
        double sharpness = param(layer, preset, intensity, ColorAdjustmentSpec.SHARPNESS);
        double vignette = param(layer, preset, intensity, ColorAdjustmentSpec.VIGNETTE);
        double grain = param(layer, preset, intensity, ColorAdjustmentSpec.GRAIN);

        boolean hasLut = Math.abs(highlights) > 1e-4 || Math.abs(shadows) > 1e-4
                || Math.abs(whites) > 1e-4 || Math.abs(blacks) > 1e-4
                || Math.abs(gamma - 1.0) > 1e-4 || Math.abs(dehaze) > 1e-4;
        if (hasLut) {
            int[] lut = buildToneLut(highlights, shadows, whites, blacks, gamma, dehaze);
            for (int i = 0; i < pixels.length; i++) {
                int argb = pixels[i];
                int a = (argb >>> 24) & 0xff;
                if (a == 0) continue;
                int r = lut[(argb >>> 16) & 0xff];
                int g = lut[(argb >>> 8) & 0xff];
                int b = lut[argb & 0xff];
                pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }

        ToneLayer.apply(pixels, width * height, layer);
        SelectiveHsl.apply(pixels, width * height, layer);

        if (Math.abs(vibrance) > 1e-4) {
            applyVibrance(pixels, (float) vibrance);
        }

        if (splitToneAmount > 1e-4) {
            applySplitTone(pixels, (float) splitToneHue, (float) splitToneAmount);
        }

        if (preset != null && preset.hasSpatialOrStylisticEffect() && intensity > 1e-4f) {
            applyPresetEffect(pixels, width, height, preset, intensity);
        }

        if (Math.abs(clarity) > 1e-4 || sharpness > 1e-4) {
            applySharpenAndClarity(pixels, width, height, (float) sharpness, (float) clarity);
        }

        if (vignette > 1e-4 || grain > 1e-4) {
            long seed = layer == null ? 1337L : layer.optLong("grainSeed",
                    layer.optString("id", "kp").hashCode() * 31L + 1337L);
            applyVignetteAndGrain(pixels, width, height, (float) vignette, (float) grain, seed);
        }
    }

    public static int[] buildToneLut(double highlights, double shadows, double whites,
                                     double blacks, double gamma, double dehaze) {
        int[] lut = new int[256];
        double invGamma = 1.0 / Math.max(0.25, Math.min(2.5, gamma));
        double dehazeContrast = 1.0 + dehaze * 0.25;
        double dehazeBlack = -dehaze * 0.08;
        for (int i = 0; i < 256; i++) {
            double x = i / 255.0;
            if (Math.abs(invGamma - 1.0) > 1e-4) {
                x = Math.pow(x, invGamma);
            }
            double blackShift = blacks * 0.14 + dehazeBlack;
            double whiteShift = whites * 0.14;
            x = x + blackShift * (1.0 - x) * (1.0 - x) + whiteShift * x * x;
            double shadowWeight = Math.pow(1.0 - x, 2.0) * x * 4.0;
            double highlightWeight = Math.pow(x, 2.0) * (1.0 - x) * 4.0;
            x = x + shadows * 0.28 * shadowWeight + highlights * 0.28 * highlightWeight;
            if (Math.abs(dehaze) > 1e-4) {
                x = (x - 0.5) * dehazeContrast + 0.5;
            }
            lut[i] = clampByte((int) Math.round(x * 255.0));
        }
        return lut;
    }

    private static void applyVibrance(int[] pixels, float vibrance) {
        for (int i = 0; i < pixels.length; i++) {
            int argb = pixels[i];
            int a = (argb >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (argb >>> 16) & 0xff;
            int g = (argb >>> 8) & 0xff;
            int b = argb & 0xff;
            int max = Math.max(r, Math.max(g, b));
            int min = Math.min(r, Math.min(g, b));
            float sat = max == 0 ? 0f : (max - min) / 255f;
            float avg = (r + g + b) / 3f;
            float boost = vibrance * (1f - sat);
            int nr = clampByte(Math.round(r + (r - avg) * boost));
            int ng = clampByte(Math.round(g + (g - avg) * boost));
            int nb = clampByte(Math.round(b + (b - avg) * boost));
            pixels[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
    }

    private static void applySplitTone(int[] pixels, float hueDeg, float amount) {
        int highlightRgb = hslToRgb(hueDeg, 0.75f, 0.55f);
        float tr = ((highlightRgb >>> 16) & 0xff);
        float tg = ((highlightRgb >>> 8) & 0xff);
        float tb = (highlightRgb & 0xff);
        float shadowHue = (hueDeg + 180f) % 360f;
        int shadowRgb = hslToRgb(shadowHue, 0.65f, 0.45f);
        float sr = ((shadowRgb >>> 16) & 0xff);
        float sg = ((shadowRgb >>> 8) & 0xff);
        float sb = (shadowRgb & 0xff);

        for (int i = 0; i < pixels.length; i++) {
            int argb = pixels[i];
            int a = (argb >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (argb >>> 16) & 0xff;
            int g = (argb >>> 8) & 0xff;
            int b = argb & 0xff;
            float lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
            float hw = Math.max(0f, (lum - 0.5f) * 2f) * amount * 0.45f;
            float sw = Math.max(0f, (0.5f - lum) * 2f) * amount * 0.45f;
            int nr = clampByte(Math.round(r * (1f - hw - sw) + tr * hw + sr * sw));
            int ng = clampByte(Math.round(g * (1f - hw - sw) + tg * hw + sg * sw));
            int nb = clampByte(Math.round(b * (1f - hw - sw) + tb * hw + sb * sw));
            pixels[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
    }

    private static void applySharpenAndClarity(int[] pixels, int w, int h, float sharpness, float clarity) {
        if (w < 3 || h < 3) return;
        int[] src = pixels.clone();
        float sharpGain = sharpness * 0.9f;
        float clarityGain = clarity * 0.65f;
        for (int y = 1; y < h - 1; y++) {
            int row = y * w;
            for (int x = 1; x < w - 1; x++) {
                int idx = row + x;
                int argb = src[idx];
                int a = (argb >>> 24) & 0xff;
                if (a == 0) continue;
                int r = (argb >>> 16) & 0xff;
                int g = (argb >>> 8) & 0xff;
                int b = argb & 0xff;

                int up = src[idx - w];
                int dn = src[idx + w];
                int lf = src[idx - 1];
                int rt = src[idx + 1];

                float avgR = (((up >>> 16) & 0xff) + ((dn >>> 16) & 0xff) + ((lf >>> 16) & 0xff) + ((rt >>> 16) & 0xff)) * 0.25f;
                float avgG = (((up >>> 8) & 0xff) + ((dn >>> 8) & 0xff) + ((lf >>> 8) & 0xff) + ((rt >>> 8) & 0xff)) * 0.25f;
                float avgB = ((up & 0xff) + (dn & 0xff) + (lf & 0xff) + (rt & 0xff)) * 0.25f;

                float lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
                float midtoneWeight = 1f - Math.abs(lum - 0.5f) * 2f;
                float gain = sharpGain + clarityGain * Math.max(0f, midtoneWeight);

                int nr = clampByte(Math.round(r + (r - avgR) * gain));
                int ng = clampByte(Math.round(g + (g - avgG) * gain));
                int nb = clampByte(Math.round(b + (b - avgB) * gain));
                pixels[idx] = (a << 24) | (nr << 16) | (ng << 8) | nb;
            }
        }
    }

    private static void applyVignetteAndGrain(int[] pixels, int w, int h, float vignette, float grain, long seed) {
        float invW = 1f / Math.max(1, w - 1);
        float invH = 1f / Math.max(1, h - 1);
        for (int y = 0; y < h; y++) {
            float ny = (y * invH - 0.5f) * 2f;
            int gy = Math.round(y * 512f * invH);
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int idx = row + x;
                int argb = pixels[idx];
                int a = (argb >>> 24) & 0xff;
                if (a == 0) continue;
                int r = (argb >>> 16) & 0xff;
                int g = (argb >>> 8) & 0xff;
                int b = argb & 0xff;

                if (vignette > 1e-4f) {
                    float nx = (x * invW - 0.5f) * 2f;
                    float distSq = Math.min(2f, nx * nx + ny * ny);
                    float falloff = Math.max(0f, distSq - 0.35f) / 1.65f;
                    float factor = Math.max(0.15f, 1f - vignette * 0.85f * falloff);
                    r = Math.round(r * factor);
                    g = Math.round(g * factor);
                    b = Math.round(b * factor);
                }

                if (grain > 1e-4f) {
                    int gx = Math.round(x * 512f * invW);
                    long hash = (gx * 73856093L) ^ (gy * 19349663L) ^ seed;
                    hash = (hash ^ (hash >>> 13)) * 1274126177L;
                    float noise = (((hash ^ (hash >>> 16)) & 0xff) / 255f - 0.5f) * 2f;
                    int delta = Math.round(noise * grain * 42f);
                    r = clampByte(r + delta);
                    g = clampByte(g + delta);
                    b = clampByte(b + delta);
                }

                pixels[idx] = (a << 24) | (clampByte(r) << 16) | (clampByte(g) << 8) | clampByte(b);
            }
        }
    }

    private static void applyPresetEffect(int[] pixels, int w, int h, FilterPreset preset, float intensity) {
        int[] src = pixels.clone();
        switch (preset.effectType) {
            case FilterPreset.EFFECT_DUOTONE: {
                int r1 = (preset.primaryColor >>> 16) & 0xff;
                int g1 = (preset.primaryColor >>> 8) & 0xff;
                int b1 = preset.primaryColor & 0xff;
                int r2 = (preset.secondaryColor >>> 16) & 0xff;
                int g2 = (preset.secondaryColor >>> 8) & 0xff;
                int b2 = preset.secondaryColor & 0xff;
                for (int i = 0; i < pixels.length; i++) {
                    int argb = src[i];
                    int a = (argb >>> 24) & 0xff;
                    if (a == 0) continue;
                    int r = (argb >>> 16) & 0xff;
                    int g = (argb >>> 8) & 0xff;
                    int b = argb & 0xff;
                    float lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
                    int dr = Math.round(r1 + (r2 - r1) * lum);
                    int dg = Math.round(g1 + (g2 - g1) * lum);
                    int db = Math.round(b1 + (b2 - b1) * lum);
                    pixels[i] = lerpColor(a, r, g, b, dr, dg, db, intensity);
                }
                break;
            }
            case FilterPreset.EFFECT_PIXELATE: {
                int block = Math.max(2, Math.round(Math.min(w, h) * 0.035f * intensity));
                for (int by = 0; by < h; by += block) {
                    for (int bx = 0; bx < w; bx += block) {
                        int sx = Math.min(w - 1, bx + block / 2);
                        int sy = Math.min(h - 1, by + block / 2);
                        int sample = src[sy * w + sx];
                        for (int y = by; y < Math.min(h, by + block); y++) {
                            for (int x = bx; x < Math.min(w, bx + block); x++) {
                                int orig = src[y * w + x];
                                int a = (orig >>> 24) & 0xff;
                                if (a == 0) continue;
                                pixels[y * w + x] = (a << 24) | (sample & 0x00ffffff);
                            }
                        }
                    }
                }
                break;
            }
            case FilterPreset.EFFECT_CHROMATIC: {
                int shift = Math.max(1, Math.round(w * 0.015f * intensity));
                for (int y = 0; y < h; y++) {
                    int row = y * w;
                    for (int x = 0; x < w; x++) {
                        int orig = src[row + x];
                        int a = (orig >>> 24) & 0xff;
                        if (a == 0) continue;
                        int rx = Math.max(0, x - shift);
                        int bx = Math.min(w - 1, x + shift);
                        int r = (src[row + rx] >>> 16) & 0xff;
                        int g = (orig >>> 8) & 0xff;
                        int b = src[row + bx] & 0xff;
                        pixels[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                }
                break;
            }
            case FilterPreset.EFFECT_GLITCH: {
                int bandH = Math.max(2, h / 16);
                int maxShift = Math.max(2, Math.round(w * 0.04f * intensity));
                for (int y = 0; y < h; y++) {
                    int band = y / bandH;
                    int shift = ((band * 37) % 5 == 0) ? maxShift : (((band * 17) % 7 == 0) ? -maxShift : 0);
                    int row = y * w;
                    for (int x = 0; x < w; x++) {
                        int orig = src[row + x];
                        int a = (orig >>> 24) & 0xff;
                        if (a == 0) continue;
                        int sx = Math.max(0, Math.min(w - 1, x + shift));
                        int shifted = src[row + sx];
                        int r = (shifted >>> 16) & 0xff;
                        int g = (orig >>> 8) & 0xff;
                        int b = shifted & 0xff;
                        pixels[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                }
                break;
            }
            case FilterPreset.EFFECT_BLUR: {
                int radius = Math.max(1, Math.round(Math.min(w, h) * 0.012f * intensity));
                boxBlurHorizontal(src, pixels, w, h, radius);
                int[] temp = pixels.clone();
                boxBlurVertical(temp, pixels, w, h, radius);
                break;
            }
            case FilterPreset.EFFECT_NEON:
            case FilterPreset.EFFECT_SKETCH: {
                boolean neon = FilterPreset.EFFECT_NEON.equals(preset.effectType);
                int fg = preset.primaryColor;
                int bg = neon ? 0xff0b0f1a : preset.secondaryColor;
                int fgR = (fg >>> 16) & 0xff, fgG = (fg >>> 8) & 0xff, fgB = fg & 0xff;
                int bgR = (bg >>> 16) & 0xff, bgG = (bg >>> 8) & 0xff, bgB = bg & 0xff;
                for (int y = 1; y < h - 1; y++) {
                    int row = y * w;
                    for (int x = 1; x < w - 1; x++) {
                        int idx = row + x;
                        int orig = src[idx];
                        int a = (orig >>> 24) & 0xff;
                        if (a == 0) continue;
                        float gx = Math.abs(luma(src[idx + 1]) - luma(src[idx - 1]));
                        float gy = Math.abs(luma(src[idx + w]) - luma(src[idx - w]));
                        float edge = Math.min(1f, (gx + gy) / 140f);
                        int tr = Math.round(bgR + (fgR - bgR) * edge);
                        int tg = Math.round(bgG + (fgG - bgG) * edge);
                        int tb = Math.round(bgB + (fgB - bgB) * edge);
                        pixels[idx] = lerpColor(a, (orig >>> 16) & 0xff, (orig >>> 8) & 0xff, orig & 0xff,
                                tr, tg, tb, intensity);
                    }
                }
                break;
            }
            case FilterPreset.EFFECT_HALFTONE: {
                int cell = Math.max(3, Math.round(Math.min(w, h) * 0.025f));
                int fg = preset.primaryColor;
                int bg = preset.secondaryColor;
                for (int y = 0; y < h; y++) {
                    float cy = (y % cell) - cell * 0.5f;
                    int row = y * w;
                    for (int x = 0; x < w; x++) {
                        int orig = src[row + x];
                        int a = (orig >>> 24) & 0xff;
                        if (a == 0) continue;
                        float cx = (x % cell) - cell * 0.5f;
                        float dist = (float) Math.sqrt(cx * cx + cy * cy) / (cell * 0.7f);
                        float darkness = 1f - luma(orig) / 255f;
                        int target = dist <= darkness ? fg : bg;
                        pixels[row + x] = lerpColor(a, (orig >>> 16) & 0xff, (orig >>> 8) & 0xff, orig & 0xff,
                                (target >>> 16) & 0xff, (target >>> 8) & 0xff, target & 0xff, intensity);
                    }
                }
                break;
            }
            case FilterPreset.EFFECT_LIGHT_LEAK: {
                int c1 = preset.primaryColor;
                int c2 = preset.secondaryColor;
                float r1 = (c1 >>> 16) & 0xff, g1 = (c1 >>> 8) & 0xff, b1 = c1 & 0xff;
                float r2 = (c2 >>> 16) & 0xff, g2 = (c2 >>> 8) & 0xff, b2 = c2 & 0xff;
                float invW = 1f / Math.max(1, w - 1);
                float invH = 1f / Math.max(1, h - 1);
                for (int y = 0; y < h; y++) {
                    float ny = y * invH;
                    int row = y * w;
                    for (int x = 0; x < w; x++) {
                        int orig = src[row + x];
                        int a = (orig >>> 24) & 0xff;
                        if (a == 0) continue;
                        float nx = x * invW;
                        float w1 = Math.max(0f, 1f - (float) Math.hypot(nx, ny) * 1.15f);
                        float w2 = Math.max(0f, 1f - (float) Math.hypot(1f - nx, 1f - ny) * 1.4f) * 0.65f;
                        float blend1 = w1 * intensity * 0.65f;
                        float blend2 = w2 * intensity * 0.55f;
                        int r = clampByte(Math.round(((orig >>> 16) & 0xff) + r1 * blend1 + r2 * blend2));
                        int g = clampByte(Math.round(((orig >>> 8) & 0xff) + g1 * blend1 + g2 * blend2));
                        int b = clampByte(Math.round((orig & 0xff) + b1 * blend1 + b2 * blend2));
                        pixels[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                }
                break;
            }
            default:
                break;
        }
    }

    private static void boxBlurHorizontal(int[] src, int[] dst, int w, int h, int radius) {
        int span = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int orig = src[row + x];
                int a = (orig >>> 24) & 0xff;
                if (a == 0) {
                    dst[row + x] = 0;
                    continue;
                }
                int sr = 0, sg = 0, sb = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sx = Math.max(0, Math.min(w - 1, x + k));
                    int p = src[row + sx];
                    sr += (p >>> 16) & 0xff;
                    sg += (p >>> 8) & 0xff;
                    sb += p & 0xff;
                }
                dst[row + x] = (a << 24) | ((sr / span) << 16) | ((sg / span) << 8) | (sb / span);
            }
        }
    }

    private static void boxBlurVertical(int[] src, int[] dst, int w, int h, int radius) {
        int span = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int orig = src[y * w + x];
                int a = (orig >>> 24) & 0xff;
                if (a == 0) {
                    dst[y * w + x] = 0;
                    continue;
                }
                int sr = 0, sg = 0, sb = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sy = Math.max(0, Math.min(h - 1, y + k));
                    int p = src[sy * w + x];
                    sr += (p >>> 16) & 0xff;
                    sg += (p >>> 8) & 0xff;
                    sb += p & 0xff;
                }
                dst[y * w + x] = (a << 24) | ((sr / span) << 16) | ((sg / span) << 8) | (sb / span);
            }
        }
    }

    /**
     * Returns [4][256] histogram: [0]=Red, [1]=Green, [2]=Blue, [3]=Luminance.
     */
    public static int[][] computeHistogram(int[] pixels) {
        int[][] hist = new int[4][256];
        if (pixels == null) return hist;
        for (int argb : pixels) {
            int a = (argb >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (argb >>> 16) & 0xff;
            int g = (argb >>> 8) & 0xff;
            int b = argb & 0xff;
            int luma = clampByte(Math.round(0.2126f * r + 0.7152f * g + 0.0722f * b));
            hist[0][r]++;
            hist[1][g]++;
            hist[2][b]++;
            hist[3][luma]++;
        }
        return hist;
    }

    private static double param(JSONObject layer, FilterPreset preset, float intensity, ColorAdjustmentSpec spec) {
        double value = spec.neutralValue();
        if (preset != null) {
            Double presetVal = preset.adjustments.get(spec.key);
            if (presetVal != null) {
                value = value + (presetVal - value) * intensity;
            }
        }
        if (layer != null && layer.has(spec.key)) {
            double layerVal = layer.optDouble(spec.key, spec.neutralValue());
            if (Double.isFinite(layerVal)) {
                if (spec == ColorAdjustmentSpec.CONTRAST || spec == ColorAdjustmentSpec.SATURATION || spec == ColorAdjustmentSpec.GAMMA) {
                    value = value * (layerVal / spec.neutralValue());
                } else {
                    value = value + (layerVal - spec.neutralValue());
                }
            }
        }
        return spec.clampValue(value);
    }

    private static float[] identity20() {
        return new float[]{
                1, 0, 0, 0, 0,
                0, 1, 0, 0, 0,
                0, 0, 1, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] saturation20(float sat) {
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

    private static float[] hueRotation20(float degrees) {
        double rad = Math.toRadians(degrees);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float lumR = 0.213f, lumG = 0.715f, lumB = 0.072f;
        return new float[]{
                lumR + cos * (1 - lumR) + sin * (-lumR), lumG + cos * (-lumG) + sin * (-lumG), lumB + cos * (-lumB) + sin * (1 - lumB), 0, 0,
                lumR + cos * (-lumR) + sin * (0.143f), lumG + cos * (1 - lumG) + sin * (0.140f), lumB + cos * (-lumB) + sin * (-0.283f), 0, 0,
                lumR + cos * (-lumR) + sin * (-(1 - lumR)), lumG + cos * (-lumG) + sin * (lumG), lumB + cos * (1 - lumB) + sin * (lumB), 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] concat20(float[] first, float[] second) {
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

    private static int hslToRgb(float h, float s, float l) {
        float c = (1f - Math.abs(2f * l - 1f)) * s;
        float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
        float m = l - c / 2f;
        float r = 0, g = 0, b = 0;
        if (h < 60) { r = c; g = x; }
        else if (h < 120) { r = x; g = c; }
        else if (h < 180) { g = c; b = x; }
        else if (h < 240) { g = x; b = c; }
        else if (h < 300) { r = x; b = c; }
        else { r = c; b = x; }
        return (clampByte(Math.round((r + m) * 255f)) << 16)
                | (clampByte(Math.round((g + m) * 255f)) << 8)
                | clampByte(Math.round((b + m) * 255f));
    }

    private static float luma(int argb) {
        return 0.2126f * ((argb >>> 16) & 0xff)
                + 0.7152f * ((argb >>> 8) & 0xff)
                + 0.0722f * (argb & 0xff);
    }

    private static int lerpColor(int a, int r0, int g0, int b0, int r1, int g1, int b1, float t) {
        int r = clampByte(Math.round(r0 + (r1 - r0) * t));
        int g = clampByte(Math.round(g0 + (g1 - g0) * t));
        int b = clampByte(Math.round(b0 + (b1 - b0) * t));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static double clampFinite(double v, double min, double max, double fallback) {
        if (!Double.isFinite(v)) return fallback;
        return Math.max(min, Math.min(max, v));
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
