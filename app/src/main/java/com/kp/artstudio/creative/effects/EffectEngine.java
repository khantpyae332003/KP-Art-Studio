package com.kp.artstudio.creative.effects;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java stylistic effect engine operating on ARGB pixel buffers.
 *
 * <p>Every effect is deterministic, allocation-bounded and free of Android
 * dependencies so the exact same code path runs in JVM unit tests and on device.
 * Effects are applied in stack order; each entry carries its own intensity so a
 * user can dial a look back without removing it from the stack.
 */
public final class EffectEngine {
    private EffectEngine() {}

    // ---- Effect identifiers -------------------------------------------------
    public static final String NATURAL_TONE = "natural_tone";
    public static final String CINEMATIC = "cinematic";
    public static final String RETRO = "retro";
    public static final String PASTEL = "pastel";
    public static final String HDR = "hdr";
    public static final String NEON = "neon";
    public static final String CYBERPUNK = "cyberpunk";
    public static final String GLITCH = "glitch";
    public static final String SKETCH = "sketch";
    public static final String PAINTING = "painting";
    public static final String COMIC = "comic";
    public static final String CARTOON = "cartoon";
    public static final String DUOTONE = "duotone";
    public static final String GRADIENT = "gradient";
    public static final String BLUR = "blur";
    public static final String MOTION_BLUR = "motion_blur";
    public static final String BOKEH = "bokeh";
    public static final String LIGHT_LEAK = "light_leak";
    public static final String CHROMATIC = "chromatic";
    public static final String HALFTONE = "halftone";
    public static final String PIXEL_ART = "pixel_art";
    public static final String DISTORTION = "distortion";

    /** Ordered registry of every supported effect with display metadata. */
    public static final class EffectSpec {
        public final String id;
        public final String label;
        public final String group;
        public final boolean spatial;

        EffectSpec(String id, String label, String group, boolean spatial) {
            this.id = id;
            this.label = label;
            this.group = group;
            this.spatial = spatial;
        }
    }

    private static final Map<String, EffectSpec> REGISTRY = new LinkedHashMap<>();
    private static final List<EffectSpec> ORDERED = new ArrayList<>();

    private static void reg(String id, String label, String group, boolean spatial) {
        EffectSpec spec = new EffectSpec(id, label, group, spatial);
        REGISTRY.put(id, spec);
        ORDERED.add(spec);
    }

    static {
        reg(NATURAL_TONE, "Natural Tone", "tone", false);
        reg(CINEMATIC, "Cinematic", "tone", false);
        reg(RETRO, "Retro", "tone", false);
        reg(PASTEL, "Pastel", "tone", false);
        reg(HDR, "HDR Style", "tone", false);
        reg(NEON, "Neon", "stylize", true);
        reg(CYBERPUNK, "Cyberpunk", "stylize", true);
        reg(GLITCH, "Glitch", "stylize", true);
        reg(SKETCH, "Sketch", "art", true);
        reg(PAINTING, "Painting", "art", true);
        reg(COMIC, "Comic", "art", true);
        reg(CARTOON, "Cartoon", "art", true);
        reg(DUOTONE, "Duotone", "color", false);
        reg(GRADIENT, "Gradient Map", "color", false);
        reg(BLUR, "Blur", "blur", true);
        reg(MOTION_BLUR, "Motion Blur", "blur", true);
        reg(BOKEH, "Bokeh", "blur", true);
        reg(LIGHT_LEAK, "Light Leak", "light", true);
        reg(CHROMATIC, "Chromatic Aberration", "light", true);
        reg(HALFTONE, "Halftone", "print", true);
        reg(PIXEL_ART, "Pixel Art", "print", true);
        reg(DISTORTION, "Distortion", "warp", true);
    }

    public static List<EffectSpec> all() {
        return Collections.unmodifiableList(ORDERED);
    }

    public static EffectSpec find(String id) {
        return id == null ? null : REGISTRY.get(id);
    }

    public static boolean supports(String id) {
        return id != null && REGISTRY.containsKey(id);
    }

    public static List<EffectSpec> byGroup(String group) {
        List<EffectSpec> out = new ArrayList<>();
        for (EffectSpec spec : ORDERED) {
            if (spec.group.equals(group)) out.add(spec);
        }
        return out;
    }

    // ---- Stack model --------------------------------------------------------

    /** One entry in an effect stack: an effect id plus its own intensity. */
    public static final class StackEntry {
        public final String effectId;
        public final float intensity;

        public StackEntry(String effectId, float intensity) {
            this.effectId = effectId;
            this.intensity = clamp01(intensity);
        }
    }

    /**
     * Applies a whole stack in order. Unknown ids are skipped rather than
     * throwing, so a project saved by a newer build still opens.
     */
    public static void applyStack(int[] pixels, int width, int height, List<StackEntry> stack) {
        if (pixels == null || stack == null || stack.isEmpty()) return;
        if (width <= 0 || height <= 0 || pixels.length < width * height) return;
        for (StackEntry entry : stack) {
            if (entry == null || !supports(entry.effectId)) continue;
            if (entry.intensity <= 1e-4f) continue;
            apply(pixels, width, height, entry.effectId, entry.intensity, null);
        }
    }

    /**
     * Applies a single effect at the given intensity (0..1).
     *
     * @param params optional per-effect parameters; may be null.
     */
    public static void apply(int[] pixels, int width, int height,
                             String effectId, float intensity, Map<String, Double> params) {
        if (pixels == null || width <= 0 || height <= 0) return;
        if (pixels.length < width * height) return;
        float t = clamp01(intensity);
        if (t <= 1e-4f) return;

        switch (effectId == null ? "" : effectId) {
            case NATURAL_TONE: applyNaturalTone(pixels, t); break;
            case CINEMATIC: applyCinematic(pixels, t); break;
            case RETRO: applyRetro(pixels, t); break;
            case PASTEL: applyPastel(pixels, t); break;
            case HDR: applyHdr(pixels, t); break;
            case NEON: applyNeon(pixels, t); break;
            case CYBERPUNK: applyCyberpunk(pixels, t); break;
            case GLITCH: applyGlitch(pixels, width, height, t, param(params, "seed", 7)); break;
            case SKETCH: applySketch(pixels, width, height, t); break;
            case PAINTING: applyPainting(pixels, width, height, t); break;
            case COMIC: applyComic(pixels, width, height, t); break;
            case CARTOON: applyCartoon(pixels, width, height, t); break;
            case DUOTONE: applyDuotone(pixels, t,
                    (int) param(params, "primary", 0xff1e3a8a),
                    (int) param(params, "secondary", 0xfffdba74)); break;
            case GRADIENT: applyGradientMap(pixels, t,
                    (int) param(params, "primary", 0xff0f172a),
                    (int) param(params, "secondary", 0xfff472b6)); break;
            case BLUR: boxBlur(pixels, width, height, radiusFor(t, 12)); break;
            case MOTION_BLUR: motionBlur(pixels, width, height, radiusFor(t, 16),
                    param(params, "angle", 0)); break;
            case BOKEH: applyBokeh(pixels, width, height, t); break;
            case LIGHT_LEAK: applyLightLeak(pixels, width, height, t); break;
            case CHROMATIC: applyChromatic(pixels, width, height, t); break;
            case HALFTONE: applyHalftone(pixels, width, height, t); break;
            case PIXEL_ART: applyPixelArt(pixels, width, height, t); break;
            case DISTORTION: applyDistortion(pixels, width, height, t); break;
            default: break;
        }
    }

    // ---- Tone effects -------------------------------------------------------

    private static void applyNaturalTone(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            // Gentle S-curve plus a touch of warmth; never clips.
            r = mix(r, sCurve(r, 0.10), t);
            g = mix(g, sCurve(g, 0.08), t);
            b = mix(b, sCurve(b, 0.06), t);
            r = clamp8(r + Math.round(3 * t));
            b = clamp8(b - Math.round(2 * t));
            px[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    private static void applyCinematic(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            // Teal shadows, orange highlights.
            double lum = luma(r, g, b) / 255.0;
            double shadowW = Math.max(0, 1.0 - lum * 2.0);
            double highW = Math.max(0, lum * 2.0 - 1.0);
            int tr = clamp8((int) Math.round(r + (255 - r) * 0.10 * highW * t - 18 * shadowW * t));
            int tg = clamp8((int) Math.round(g + 6 * highW * t + 10 * shadowW * t));
            int tb = clamp8((int) Math.round(b - 10 * highW * t + 26 * shadowW * t));
            // Mild contrast.
            tr = mix(tr, sCurve(tr, 0.18), t);
            tg = mix(tg, sCurve(tg, 0.18), t);
            tb = mix(tb, sCurve(tb, 0.18), t);
            px[i] = (a << 24) | (tr << 16) | (tg << 8) | tb;
        }
    }

    private static void applyRetro(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            // Faded blacks, lifted warm midtones, desaturated.
            int fr = clamp8((int) Math.round(r * 0.88 + 26));
            int fg = clamp8((int) Math.round(g * 0.86 + 20));
            int fb = clamp8((int) Math.round(b * 0.80 + 14));
            int gray = (int) Math.round(luma(fr, fg, fb));
            fr = mix(fr, gray, 0.18f);
            fg = mix(fg, gray, 0.18f);
            fb = mix(fb, gray, 0.18f);
            px[i] = (a << 24) | (mix(r, fr, t) << 16) | (mix(g, fg, t) << 8) | mix(b, fb, t);
        }
    }

    private static void applyPastel(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            // Compress toward the upper range and desaturate slightly.
            int pr = clamp8((int) Math.round(r * 0.72 + 62));
            int pg = clamp8((int) Math.round(g * 0.72 + 62));
            int pb = clamp8((int) Math.round(b * 0.72 + 62));
            int gray = (int) Math.round(luma(pr, pg, pb));
            pr = mix(pr, gray, 0.12f);
            pg = mix(pg, gray, 0.12f);
            pb = mix(pb, gray, 0.12f);
            px[i] = (a << 24) | (mix(r, pr, t) << 16) | (mix(g, pg, t) << 8) | mix(b, pb, t);
        }
    }

    private static void applyHdr(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            // Local-contrast approximation: strong S-curve + shadow lift.
            int hr = clamp8((int) Math.round(sCurve(r, 0.42) * 0.9 + 12));
            int hg = clamp8((int) Math.round(sCurve(g, 0.42) * 0.9 + 12));
            int hb = clamp8((int) Math.round(sCurve(b, 0.42) * 0.9 + 12));
            px[i] = (a << 24) | (mix(r, hr, t) << 16) | (mix(g, hg, t) << 8) | mix(b, hb, t);
        }
    }

    // ---- Stylize ------------------------------------------------------------

    private static void applyNeon(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            double lum = luma(r, g, b) / 255.0;
            // Push saturation hard and add a magenta/cyan glow in the mids.
            int nr = clamp8((int) Math.round(r + (r - lum * 255) * 1.4 + 30 * lum));
            int ng = clamp8((int) Math.round(g + (g - lum * 255) * 1.4));
            int nb = clamp8((int) Math.round(b + (b - lum * 255) * 1.4 + 40 * lum));
            px[i] = (a << 24) | (mix(r, nr, t) << 16) | (mix(g, ng, t) << 8) | mix(b, nb, t);
        }
    }

    private static void applyCyberpunk(int[] px, float t) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            double lum = luma(r, g, b) / 255.0;
            // Magenta highlights, electric-blue shadows, crushed mids.
            int cr = clamp8((int) Math.round(r * 0.55 + 120 * lum * lum + 40 * (1 - lum)));
            int cg = clamp8((int) Math.round(g * 0.45 + 20 * lum));
            int cb = clamp8((int) Math.round(b * 0.85 + 90 * (1 - lum) + 30 * lum));
            cr = mix(cr, sCurve(cr, 0.30), t);
            cg = mix(cg, sCurve(cg, 0.30), t);
            cb = mix(cb, sCurve(cb, 0.30), t);
            px[i] = (a << 24) | (mix(r, cr, t) << 16) | (mix(g, cg, t) << 8) | mix(b, cb, t);
        }
    }

    private static void applyGlitch(int[] px, int w, int h, float t, double seed) {
        int[] src = px.clone();
        int maxShift = Math.max(1, Math.round(w * 0.02f * t));
        int bandH = Math.max(2, Math.round(h / 24f));
        java.util.Random rnd = new java.util.Random((long) seed * 2654435761L + 17);
        for (int y = 0; y < h; y++) {
            int band = y / bandH;
            rnd.setSeed((long) seed * 31L + band * 7919L);
            int shift = rnd.nextInt(maxShift * 2 + 1) - maxShift;
            boolean active = rnd.nextFloat() < 0.35f * t;
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = src[i];
                int a = (c >>> 24) & 0xff;
                if (a == 0) continue;
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                if (active) {
                    int sx = Math.max(0, Math.min(w - 1, x + shift));
                    int sc = src[y * w + sx];
                    r = (sc >>> 16) & 0xff;
                    b = sc & 0xff;
                }
                // Constant channel split.
                int rs = Math.max(0, Math.min(w - 1, x + Math.round(2 * t)));
                int bs = Math.max(0, Math.min(w - 1, x - Math.round(2 * t)));
                r = mix(r, (src[y * w + rs] >>> 16) & 0xff, 0.5f * t);
                b = mix(b, src[y * w + bs] & 0xff, 0.5f * t);
                px[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
    }

    // ---- Art ----------------------------------------------------------------

    private static void applySketch(int[] px, int w, int h, float t) {
        int[] gray = toGray(px);
        int[] edges = sobel(gray, w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            // Pencil look: light paper with dark edges.
            int paper = 245;
            int ink = 255 - Math.min(255, edges[i] * 2);
            int v = clamp8((int) Math.round(paper * (ink / 255.0)));
            int g0 = gray[i];
            int out = mix(g0, v, t);
            px[i] = (a << 24) | (out << 16) | (out << 8) | out;
        }
    }

    private static void applyPainting(int[] px, int w, int h, float t) {
        // Posterize + edge darkening approximates a painted canvas.
        int[] src = px.clone();
        int levels = 6;
        for (int i = 0; i < px.length; i++) {
            int c = src[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int pr = posterize(r, levels), pg = posterize(g, levels), pb = posterize(b, levels);
            px[i] = (a << 24) | (mix(r, pr, t) << 16) | (mix(g, pg, t) << 8) | mix(b, pb, t);
        }
        int[] gray = toGray(px);
        int[] edges = sobel(gray, w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int dark = Math.min(60, edges[i]);
            int nr = clamp8(r - Math.round(dark * t));
            int ng = clamp8(g - Math.round(dark * t));
            int nb = clamp8(b - Math.round(dark * t));
            px[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
    }

    private static void applyComic(int[] px, int w, int h, float t) {
        int[] src = px.clone();
        for (int i = 0; i < px.length; i++) {
            int c = src[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int pr = posterize(r, 4), pg = posterize(g, 4), pb = posterize(b, 4);
            px[i] = (a << 24) | (mix(r, pr, t) << 16) | (mix(g, pg, t) << 8) | mix(b, pb, t);
        }
        int[] gray = toGray(px);
        int[] edges = sobel(gray, w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            if (edges[i] > 90) {
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                px[i] = (a << 24) | (mix(r, 0, t) << 16) | (mix(g, 0, t) << 8) | mix(b, 0, t);
            }
        }
    }

    private static void applyCartoon(int[] px, int w, int h, float t) {
        // Smooth first, then flatten colour, then outline.
        int[] work = px.clone();
        boxBlur(work, w, h, 2);
        for (int i = 0; i < px.length; i++) {
            int c = work[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int pr = posterize(r, 5), pg = posterize(g, 5), pb = posterize(b, 5);
            int o = px[i];
            int or = (o >>> 16) & 0xff, og = (o >>> 8) & 0xff, ob = o & 0xff;
            px[i] = (a << 24) | (mix(or, pr, t) << 16) | (mix(og, pg, t) << 8) | mix(ob, pb, t);
        }
        int[] gray = toGray(px);
        int[] edges = sobel(gray, w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            if (edges[i] > 70) {
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                px[i] = (a << 24) | (mix(r, 20, t) << 16) | (mix(g, 20, t) << 8) | mix(b, 20, t);
            }
        }
    }

    // ---- Colour mapping -----------------------------------------------------

    private static void applyDuotone(int[] px, float t, int primary, int secondary) {
        int pr = (primary >>> 16) & 0xff, pg = (primary >>> 8) & 0xff, pb = primary & 0xff;
        int sr = (secondary >>> 16) & 0xff, sg = (secondary >>> 8) & 0xff, sb = secondary & 0xff;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            double l = luma(r, g, b) / 255.0;
            int dr = (int) Math.round(pr + (sr - pr) * l);
            int dg = (int) Math.round(pg + (sg - pg) * l);
            int db = (int) Math.round(pb + (sb - pb) * l);
            px[i] = (a << 24) | (mix(r, dr, t) << 16) | (mix(g, dg, t) << 8) | mix(b, db, t);
        }
    }

    private static void applyGradientMap(int[] px, float t, int primary, int secondary) {
        int pr = (primary >>> 16) & 0xff, pg = (primary >>> 8) & 0xff, pb = primary & 0xff;
        int sr = (secondary >>> 16) & 0xff, sg = (secondary >>> 8) & 0xff, sb = secondary & 0xff;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            double l = luma(r, g, b) / 255.0;
            // Smoothstep for a softer ramp than duotone.
            double s = l * l * (3 - 2 * l);
            int gr = (int) Math.round(pr + (sr - pr) * s);
            int gg = (int) Math.round(pg + (sg - pg) * s);
            int gb = (int) Math.round(pb + (sb - pb) * s);
            px[i] = (a << 24) | (mix(r, gr, t) << 16) | (mix(g, gg, t) << 8) | mix(b, gb, t);
        }
    }

    // ---- Spatial ------------------------------------------------------------

    /** Separable box blur; radius is clamped so cost stays linear in pixels. */
    public static void boxBlur(int[] px, int w, int h, int radius) {
        if (radius <= 0) return;
        int r = Math.min(radius, Math.max(1, Math.min(w, h) / 4));
        int[] tmp = new int[px.length];
        // Horizontal
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                int x0 = Math.max(0, x - r), x1 = Math.min(w - 1, x + r);
                for (int k = x0; k <= x1; k++) {
                    int c = px[row + k];
                    sa += (c >>> 24) & 0xff;
                    sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff;
                    sb += c & 0xff;
                    n++;
                }
                tmp[row + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
        // Vertical
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                int y0 = Math.max(0, y - r), y1 = Math.min(h - 1, y + r);
                for (int k = y0; k <= y1; k++) {
                    int c = tmp[k * w + x];
                    sa += (c >>> 24) & 0xff;
                    sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff;
                    sb += c & 0xff;
                    n++;
                }
                px[y * w + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
    }

    private static void motionBlur(int[] px, int w, int h, int radius, double angleDeg) {
        if (radius <= 0) return;
        int[] src = px.clone();
        double rad = Math.toRadians(angleDeg);
        double dx = Math.cos(rad), dy = Math.sin(rad);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                for (int s = -radius; s <= radius; s++) {
                    int sx = (int) Math.round(x + dx * s);
                    int sy = (int) Math.round(y + dy * s);
                    if (sx < 0 || sy < 0 || sx >= w || sy >= h) continue;
                    int c = src[sy * w + sx];
                    sa += (c >>> 24) & 0xff;
                    sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff;
                    sb += c & 0xff;
                    n++;
                }
                if (n == 0) continue;
                px[y * w + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
    }

    private static void applyBokeh(int[] px, int w, int h, float t) {
        int[] blurred = px.clone();
        boxBlur(blurred, w, h, Math.max(2, Math.round(Math.min(w, h) * 0.02f)));
        // Radial mask: sharp centre, blurred edges.
        double cx = w / 2.0, cy = h / 2.0;
        double maxR = Math.sqrt(cx * cx + cy * cy);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = px[i];
                int a = (c >>> 24) & 0xff;
                if (a == 0) continue;
                double d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / maxR;
                float k = (float) Math.max(0, Math.min(1, (d - 0.35) / 0.65)) * t;
                int b = blurred[i];
                int r0 = (c >>> 16) & 0xff, g0 = (c >>> 8) & 0xff, b0 = c & 0xff;
                int r1 = (b >>> 16) & 0xff, g1 = (b >>> 8) & 0xff, b1 = b & 0xff;
                px[i] = (a << 24) | (mix(r0, r1, k) << 16) | (mix(g0, g1, k) << 8) | mix(b0, b1, k);
            }
        }
    }

    private static void applyLightLeak(int[] px, int w, int h, float t) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = px[i];
                int a = (c >>> 24) & 0xff;
                if (a == 0) continue;
                double nx = x / (double) Math.max(1, w - 1);
                double ny = y / (double) Math.max(1, h - 1);
                // Warm streak from the top-right corner.
                double d = Math.sqrt(Math.pow(nx - 0.92, 2) + Math.pow(ny - 0.08, 2));
                double glow = Math.max(0, 1 - d / 0.85);
                glow = glow * glow * t;
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                int nr = clamp8((int) Math.round(r + (255 - r) * glow * 0.85));
                int ng = clamp8((int) Math.round(g + (210 - g) * glow * 0.55));
                int nb = clamp8((int) Math.round(b + (120 - b) * glow * 0.30));
                px[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
            }
        }
    }

    private static void applyChromatic(int[] px, int w, int h, float t) {
        int[] src = px.clone();
        int shift = Math.max(1, Math.round(3 * t));
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = src[i];
                int a = (c >>> 24) & 0xff;
                if (a == 0) continue;
                int g = (c >>> 8) & 0xff;
                int rx = Math.max(0, Math.min(w - 1, x + shift));
                int bx = Math.max(0, Math.min(w - 1, x - shift));
                int r = (src[y * w + rx] >>> 16) & 0xff;
                int b = src[y * w + bx] & 0xff;
                px[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
    }

    private static void applyHalftone(int[] px, int w, int h, float t) {
        int cell = Math.max(3, Math.round(6 - 3 * t));
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = px[i];
                int a = (c >>> 24) & 0xff;
                if (a == 0) continue;
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                double l = luma(r, g, b) / 255.0;
                int cx = (x / cell) * cell + cell / 2;
                int cy = (y / cell) * cell + cell / 2;
                double d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
                double radius = (cell / 2.0) * (1 - l);
                int v = d <= radius ? 0 : 255;
                int out = mix((int) Math.round(l * 255), v, t);
                px[i] = (a << 24) | (out << 16) | (out << 8) | out;
            }
        }
    }

    private static void applyPixelArt(int[] px, int w, int h, float t) {
        int block = Math.max(2, Math.round(2 + 6 * t));
        for (int by = 0; by < h; by += block) {
            for (int bx = 0; bx < w; bx += block) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                int y1 = Math.min(h, by + block), x1 = Math.min(w, bx + block);
                for (int y = by; y < y1; y++) {
                    for (int x = bx; x < x1; x++) {
                        int c = px[y * w + x];
                        sa += (c >>> 24) & 0xff;
                        sr += (c >>> 16) & 0xff;
                        sg += (c >>> 8) & 0xff;
                        sb += c & 0xff;
                        n++;
                    }
                }
                if (n == 0) continue;
                int avg = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
                for (int y = by; y < y1; y++) {
                    for (int x = bx; x < x1; x++) {
                        px[y * w + x] = avg;
                    }
                }
            }
        }
    }

    private static void applyDistortion(int[] px, int w, int h, float t) {
        int[] src = px.clone();
        double cx = w / 2.0, cy = h / 2.0;
        double maxR = Math.sqrt(cx * cx + cy * cy);
        double strength = 0.35 * t;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double dx = x - cx, dy = y - cy;
                double d = Math.sqrt(dx * dx + dy * dy) / maxR;
                double f = 1.0 + strength * d * d;
                int sx = (int) Math.round(cx + dx * f);
                int sy = (int) Math.round(cy + dy * f);
                if (sx < 0 || sy < 0 || sx >= w || sy >= h) continue;
                px[y * w + x] = src[sy * w + sx];
            }
        }
    }

    // ---- Live thumbnails ----------------------------------------------------

    /**
     * Renders a downscaled preview of an effect for the filter strip.
     * Returns a new buffer; the source is never mutated.
     */
    public static int[] thumbnail(int[] source, int width, int height,
                                  String effectId, float intensity, int maxDim) {
        if (source == null || width <= 0 || height <= 0) return new int[0];
        int scale = Math.max(1, Math.max(width, height) / Math.max(1, maxDim));
        int tw = Math.max(1, width / scale);
        int th = Math.max(1, height / scale);
        int[] small = new int[tw * th];
        for (int y = 0; y < th; y++) {
            int sy = Math.min(height - 1, y * scale);
            for (int x = 0; x < tw; x++) {
                int sx = Math.min(width - 1, x * scale);
                small[y * tw + x] = source[sy * width + sx];
            }
        }
        apply(small, tw, th, effectId, intensity, null);
        return small;
    }

    // ---- Selective mask -----------------------------------------------------

    /**
     * Blends an effected buffer back into the original through a per-pixel mask
     * (0 = untouched, 255 = fully effected). Used by "selective filter mask".
     */
    public static void blendWithMask(int[] original, int[] effected, int[] mask, int count) {
        if (original == null || effected == null || mask == null) return;
        int n = Math.min(count, Math.min(original.length, Math.min(effected.length, mask.length)));
        for (int i = 0; i < n; i++) {
            int m = mask[i] & 0xff;
            if (m == 0) continue;
            if (m == 255) {
                original[i] = effected[i];
                continue;
            }
            int a = original[i], b = effected[i];
            int aa = (a >>> 24) & 0xff;
            int ar = (a >>> 16) & 0xff, ag = (a >>> 8) & 0xff, ab = a & 0xff;
            int br = (b >>> 16) & 0xff, bg = (b >>> 8) & 0xff, bb = b & 0xff;
            float k = m / 255f;
            original[i] = (aa << 24)
                    | (mix(ar, br, k) << 16)
                    | (mix(ag, bg, k) << 8)
                    | mix(ab, bb, k);
        }
    }

    // ---- Helpers ------------------------------------------------------------

    private static int radiusFor(float t, int max) {
        return Math.max(1, Math.round(max * t));
    }

    private static double param(Map<String, Double> params, String key, double fallback) {
        if (params == null) return fallback;
        Double v = params.get(key);
        return v == null || !Double.isFinite(v) ? fallback : v;
    }

    private static int[] toGray(int[] px) {
        int[] g = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            g[i] = (int) Math.round(luma((c >>> 16) & 0xff, (c >>> 8) & 0xff, c & 0xff));
        }
        return g;
    }

    /** Sobel edge magnitude, clamped to 0..255. */
    static int[] sobel(int[] gray, int w, int h) {
        int[] out = new int[gray.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - 1), x1 = Math.min(w - 1, x + 1);
                int y0 = Math.max(0, y - 1), y1 = Math.min(h - 1, y + 1);
                int tl = gray[y0 * w + x0], tc = gray[y0 * w + x], tr = gray[y0 * w + x1];
                int ml = gray[y * w + x0], mr = gray[y * w + x1];
                int bl = gray[y1 * w + x0], bc = gray[y1 * w + x], br = gray[y1 * w + x1];
                int gx = (tr + 2 * mr + br) - (tl + 2 * ml + bl);
                int gy = (bl + 2 * bc + br) - (tl + 2 * tc + tr);
                out[y * w + x] = Math.min(255, (int) Math.round(Math.sqrt(gx * gx + gy * gy)));
            }
        }
        return out;
    }

    private static int posterize(int v, int levels) {
        int n = Math.max(2, levels);
        int step = 255 / (n - 1);
        return clamp8(Math.round((float) Math.round(v / (float) step) * step));
    }

    private static int sCurve(int v, double amount) {
        double x = v / 255.0;
        double y = x + amount * Math.sin(Math.PI * (x - 0.5)) * 0.5;
        return clamp8((int) Math.round(Math.max(0, Math.min(1, y)) * 255.0));
    }

    private static double luma(int r, int g, int b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static int mix(int a, int b, float t) {
        return clamp8(Math.round(a + (b - a) * t));
    }

    private static int clamp8(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static float clamp01(float v) {
        if (!Float.isFinite(v)) return 0f;
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    /** Normalises a user-supplied effect id, returning "" when unsupported. */
    public static String normalizeId(String raw) {
        if (raw == null) return "";
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return REGISTRY.containsKey(id) ? id : "";
    }
}
