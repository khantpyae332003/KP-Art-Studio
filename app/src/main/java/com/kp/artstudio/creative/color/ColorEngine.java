package com.kp.artstudio.creative.color;

/**
 * Pure-Java advanced colour engine. Every operation is a deterministic
 * per-pixel transform on an ARGB buffer, so the same code runs in JVM tests
 * and on device with no Android dependency.
 *
 * <p>All parameters are normalised to -1..1 (bipolar) or 0..1 (unipolar) and
 * are clamped, so a malformed project file can never produce a crash or a
 * buffer overrun.
 */
public final class ColorEngine {
    private ColorEngine() {}

    /** Full set of adjustments applied in one pass. */
    public static final class Adjustments {
        public float exposure;      // -1..1  (stops * 2)
        public float contrast;      // -1..1
        public float saturation;    // -1..1
        public float vibrance;      // -1..1
        public float temperature;   // -1..1  (blue <-> orange)
        public float tint;          // -1..1  (green <-> magenta)
        public float highlights;    // -1..1
        public float shadows;       // -1..1
        public float whites;        // -1..1
        public float blacks;        // -1..1
        public float clarity;       // -1..1
        public float sharpness;     // 0..1
        public float texture;       // -1..1
        public float dehaze;        // -1..1
        public float gamma;         // 0.2..5 (1 = neutral)
        public float vignette;      // -1..1
        public float grain;         // 0..1
        public float hueShift;      // -180..180 degrees

        public Adjustments() {
            gamma = 1f;
        }

        public boolean isNeutral() {
            return exposure == 0 && contrast == 0 && saturation == 0 && vibrance == 0
                    && temperature == 0 && tint == 0 && highlights == 0 && shadows == 0
                    && whites == 0 && blacks == 0 && clarity == 0 && sharpness == 0
                    && texture == 0 && dehaze == 0 && Math.abs(gamma - 1f) < 1e-4f
                    && vignette == 0 && grain == 0 && hueShift == 0;
        }
    }

    /** Applies every non-neutral adjustment in a single pass. */
    public static void apply(int[] px, int w, int h, Adjustments a) {
        if (px == null || a == null || w <= 0 || h <= 0) return;
        if (px.length < w * h) return;
        if (a.isNeutral()) return;

        float gamma = clamp(a.gamma, 0.2f, 5f);
        boolean doGamma = Math.abs(gamma - 1f) > 1e-4f;
        float expMul = (float) Math.pow(2.0, clamp(a.exposure, -1f, 1f) * 2.0);
        float contrast = clamp(a.contrast, -1f, 1f);
        float sat = clamp(a.saturation, -1f, 1f);
        float vib = clamp(a.vibrance, -1f, 1f);
        float temp = clamp(a.temperature, -1f, 1f);
        float tint = clamp(a.tint, -1f, 1f);
        float hi = clamp(a.highlights, -1f, 1f);
        float sh = clamp(a.shadows, -1f, 1f);
        float wh = clamp(a.whites, -1f, 1f);
        float bl = clamp(a.blacks, -1f, 1f);
        float dehaze = clamp(a.dehaze, -1f, 1f);
        float hue = clamp(a.hueShift, -180f, 180f);

        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int alpha = (c >>> 24) & 0xff;
            if (alpha == 0) continue;
            float r = (c >>> 16) & 0xff;
            float g = (c >>> 8) & 0xff;
            float b = c & 0xff;

            // Exposure
            if (expMul != 1f) { r *= expMul; g *= expMul; b *= expMul; }

            // White balance
            if (temp != 0f) {
                r += temp * 28f;
                b -= temp * 28f;
            }
            if (tint != 0f) {
                g -= tint * 22f;
                r += tint * 8f;
                b += tint * 8f;
            }

            // Tone regions
            if (hi != 0f || sh != 0f || wh != 0f || bl != 0f) {
                float l = luma(r, g, b) / 255f;
                float hiW = smoothstep(0.5f, 1.0f, l);
                float shW = 1f - smoothstep(0.0f, 0.5f, l);
                float whW = smoothstep(0.75f, 1.0f, l);
                float blW = 1f - smoothstep(0.0f, 0.25f, l);
                float d = hi * hiW * 60f + sh * shW * 60f + wh * whW * 45f + bl * blW * 45f;
                r += d; g += d; b += d;
            }

            // Dehaze: pull toward the local mean, then re-contrast.
            if (dehaze != 0f) {
                float l = luma(r, g, b);
                float target = 128f;
                float k = dehaze * 0.35f;
                r += (r - target) * k;
                g += (g - target) * k;
                b += (b - target) * k;
                if (dehaze > 0) {
                    float lift = dehaze * 12f;
                    r += lift; g += lift; b += lift;
                }
            }

            // Contrast around mid-grey
            if (contrast != 0f) {
                float f = 1f + contrast;
                r = (r - 128f) * f + 128f;
                g = (g - 128f) * f + 128f;
                b = (b - 128f) * f + 128f;
            }

            // Gamma
            if (doGamma) {
                r = 255f * (float) Math.pow(clamp(r, 0f, 255f) / 255f, 1f / gamma);
                g = 255f * (float) Math.pow(clamp(g, 0f, 255f) / 255f, 1f / gamma);
                b = 255f * (float) Math.pow(clamp(b, 0f, 255f) / 255f, 1f / gamma);
            }

            // Hue rotation
            if (hue != 0f) {
                float[] hsv = rgbToHsv(r, g, b);
                hsv[0] = (hsv[0] + hue + 360f) % 360f;
                float[] rgb = hsvToRgb(hsv[0], hsv[1], hsv[2]);
                r = rgb[0]; g = rgb[1]; b = rgb[2];
            }

            // Saturation
            if (sat != 0f) {
                float l = luma(r, g, b);
                float f = 1f + sat;
                r = l + (r - l) * f;
                g = l + (g - l) * f;
                b = l + (b - l) * f;
            }

            // Vibrance: saturate low-saturation pixels more than saturated ones.
            if (vib != 0f) {
                float mx = Math.max(r, Math.max(g, b));
                float mn = Math.min(r, Math.min(g, b));
                float curSat = mx <= 0f ? 0f : (mx - mn) / mx;
                float amount = vib * (1f - curSat) * 0.9f;
                float l = luma(r, g, b);
                r = l + (r - l) * (1f + amount);
                g = l + (g - l) * (1f + amount);
                b = l + (b - l) * (1f + amount);
            }

            px[i] = (alpha << 24) | (clamp8(r) << 16) | (clamp8(g) << 8) | clamp8(b);
        }

        // Spatial passes run after the per-pixel pass.
        if (a.clarity != 0f) unsharp(px, w, h, a.clarity * 0.8f, 3);
        if (a.texture != 0f) unsharp(px, w, h, a.texture * 0.5f, 1);
        if (a.sharpness > 0f) unsharp(px, w, h, a.sharpness * 1.2f, 1);
        if (a.vignette != 0f) vignette(px, w, h, a.vignette);
        if (a.grain > 0f) grain(px, w, h, a.grain);
    }

    // ---- Curves & levels ----------------------------------------------------

    /**
     * Applies a monotone piecewise-linear curve through the supplied control
     * points (x,y in 0..255, sorted by x). Used by the Curves tool.
     */
    public static void applyCurve(int[] px, int[][] points) {
        if (px == null || points == null || points.length < 2) return;
        int[] lut = buildCurveLut(points);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = lut[(c >>> 16) & 0xff];
            int g = lut[(c >>> 8) & 0xff];
            int b = lut[c & 0xff];
            px[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    /** Builds a 256-entry lookup table from control points. */
    public static int[] buildCurveLut(int[][] points) {
        int[] lut = new int[256];
        int n = points.length;
        for (int x = 0; x < 256; x++) {
            int y;
            if (x <= points[0][0]) {
                y = points[0][1];
            } else if (x >= points[n - 1][0]) {
                y = points[n - 1][1];
            } else {
                int k = 0;
                while (k < n - 2 && x > points[k + 1][0]) k++;
                int x0 = points[k][0], y0 = points[k][1];
                int x1 = points[k + 1][0], y1 = points[k + 1][1];
                int dx = Math.max(1, x1 - x0);
                y = y0 + Math.round((y1 - y0) * (x - x0) / (float) dx);
            }
            lut[x] = clamp8(y);
        }
        return lut;
    }

    /** Levels: input black/white, gamma, output black/white. */
    public static void applyLevels(int[] px, int inBlack, int inWhite, float gamma,
                                   int outBlack, int outWhite) {
        if (px == null) return;
        int ib = clamp8(inBlack), iw = clamp8(inWhite);
        if (iw <= ib) iw = ib + 1;
        float g = clamp(gamma, 0.1f, 10f);
        int ob = clamp8(outBlack), ow = clamp8(outWhite);
        int[] lut = new int[256];
        for (int v = 0; v < 256; v++) {
            float t = (v - ib) / (float) (iw - ib);
            t = clamp(t, 0f, 1f);
            t = (float) Math.pow(t, 1f / g);
            lut[v] = clamp8(Math.round(ob + t * (ow - ob)));
        }
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            px[i] = (a << 24) | (lut[(c >>> 16) & 0xff] << 16)
                    | (lut[(c >>> 8) & 0xff] << 8) | lut[c & 0xff];
        }
    }

    // ---- HSL ----------------------------------------------------------------

    /** Per-hue-band HSL adjustment (selective colour). */
    public static final class HslBand {
        public float hueCenter;   // 0..360
        public float hueWidth;    // degrees of influence
        public float hueShift;    // -180..180
        public float saturation;  // -1..1
        public float lightness;   // -1..1

        public HslBand(float hueCenter, float hueWidth) {
            this.hueCenter = hueCenter;
            this.hueWidth = Math.max(1f, hueWidth);
        }
    }

    public static void applyHslBands(int[] px, HslBand[] bands) {
        if (px == null || bands == null || bands.length == 0) return;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            float r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            float[] hsv = rgbToHsv(r, g, b);
            float h = hsv[0], s = hsv[1], v = hsv[2];
            float dH = 0f, dS = 0f, dL = 0f;
            for (HslBand band : bands) {
                if (band == null) continue;
                float dist = Math.abs(angleDiff(h, band.hueCenter));
                if (dist > band.hueWidth) continue;
                float w = 1f - dist / band.hueWidth;   // linear falloff
                dH += band.hueShift * w;
                dS += band.saturation * w;
                dL += band.lightness * w;
            }
            if (dH == 0f && dS == 0f && dL == 0f) continue;
            h = (h + dH + 360f) % 360f;
            s = clamp(s * (1f + dS), 0f, 1f);
            v = clamp(v * (1f + dL), 0f, 1f);
            float[] rgb = hsvToRgb(h, s, v);
            px[i] = (a << 24) | (clamp8(rgb[0]) << 16) | (clamp8(rgb[1]) << 8) | clamp8(rgb[2]);
        }
    }

    // ---- Split toning -------------------------------------------------------

    /** Tints shadows and highlights with independent colours. */
    public static void applySplitTone(int[] px, int shadowColor, float shadowAmount,
                                      int highlightColor, float highlightAmount) {
        if (px == null) return;
        float sa = clamp(shadowAmount, 0f, 1f);
        float ha = clamp(highlightAmount, 0f, 1f);
        if (sa == 0f && ha == 0f) return;
        int sr = (shadowColor >>> 16) & 0xff, sg = (shadowColor >>> 8) & 0xff, sb = shadowColor & 0xff;
        int hr = (highlightColor >>> 16) & 0xff, hg = (highlightColor >>> 8) & 0xff, hb = highlightColor & 0xff;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            float r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            float l = luma(r, g, b) / 255f;
            float shW = (1f - smoothstep(0f, 0.6f, l)) * sa;
            float hiW = smoothstep(0.4f, 1f, l) * ha;
            r = r * (1f - shW) + sr * shW;
            g = g * (1f - shW) + sg * shW;
            b = b * (1f - shW) + sb * shW;
            r = r * (1f - hiW) + hr * hiW;
            g = g * (1f - hiW) + hg * hiW;
            b = b * (1f - hiW) + hb * hiW;
            px[i] = (a << 24) | (clamp8(r) << 16) | (clamp8(g) << 8) | clamp8(b);
        }
    }

    // ---- Histogram & clipping ----------------------------------------------

    /** Accumulates [R,G,B,Luma] bins from a bounded pixel chunk into an existing histogram. */
    public static void accumulateHistogram(int[] px, int[][] out) {
        if (px == null || out == null || out.length < 4) return;
        if (out[0] == null || out[1] == null || out[2] == null || out[3] == null
                || out[0].length < 256 || out[1].length < 256
                || out[2].length < 256 || out[3].length < 256) return;
        for (int c : px) {
            if (((c >>> 24) & 0xff) == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            out[0][r]++;
            out[1][g]++;
            out[2][b]++;
            out[3][clamp8(Math.round(luma(r, g, b)))]++;
        }
    }

    /** 256-bin luminance histogram. */
    public static int[] histogram(int[] px) {
        int[] hist = new int[256];
        if (px == null) return hist;
        for (int c : px) {
            if (((c >>> 24) & 0xff) == 0) continue;
            int l = (int) Math.round(luma((c >>> 16) & 0xff, (c >>> 8) & 0xff, c & 0xff));
            hist[clamp8(l)]++;
        }
        return hist;
    }

    /** Per-channel histograms: [0]=R, [1]=G, [2]=B. */
    public static int[][] channelHistograms(int[] px) {
        int[][] out = new int[3][256];
        if (px == null) return out;
        for (int c : px) {
            if (((c >>> 24) & 0xff) == 0) continue;
            out[0][(c >>> 16) & 0xff]++;
            out[1][(c >>> 8) & 0xff]++;
            out[2][c & 0xff]++;
        }
        return out;
    }

    /** Fraction of pixels clipped at either end (0..1 each). */
    public static float[] clipping(int[] px) {
        if (px == null || px.length == 0) return new float[]{0f, 0f};
        int shadow = 0, highlight = 0, total = 0;
        for (int c : px) {
            if (((c >>> 24) & 0xff) == 0) continue;
            total++;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            if (r == 0 || g == 0 || b == 0) shadow++;
            if (r == 255 || g == 255 || b == 255) highlight++;
        }
        if (total == 0) return new float[]{0f, 0f};
        return new float[]{shadow / (float) total, highlight / (float) total};
    }

    // ---- Spatial helpers ----------------------------------------------------

    /** Unsharp mask: adds a scaled high-pass signal back to the image. */
    public static void unsharp(int[] px, int w, int h, float amount, int radius) {
        if (px == null || amount == 0f || radius <= 0) return;
        int[] blurred = px.clone();
        boxBlur(blurred, w, h, radius);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int bc = blurred[i];
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int br = (bc >>> 16) & 0xff, bg = (bc >>> 8) & 0xff, bb = bc & 0xff;
            int nr = clamp8(Math.round(r + (r - br) * amount));
            int ng = clamp8(Math.round(g + (g - bg) * amount));
            int nb = clamp8(Math.round(b + (b - bb) * amount));
            px[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
    }

    public static void boxBlur(int[] px, int w, int h, int radius) {
        if (radius <= 0 || w <= 0 || h <= 0) return;
        int r = Math.min(radius, Math.max(1, Math.min(w, h) / 4));
        int[] tmp = new int[px.length];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                for (int k = Math.max(0, x - r); k <= Math.min(w - 1, x + r); k++) {
                    int c = px[row + k];
                    sa += (c >>> 24) & 0xff; sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
                }
                tmp[row + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                long sa = 0, sr = 0, sg = 0, sb = 0;
                int n = 0;
                for (int k = Math.max(0, y - r); k <= Math.min(h - 1, y + r); k++) {
                    int c = tmp[k * w + x];
                    sa += (c >>> 24) & 0xff; sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
                }
                px[y * w + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
    }

    /** Radial darkening (negative) or brightening (positive) toward the edges. */
    public static void vignette(int[] px, int w, int h, float amount) {
        if (px == null || amount == 0f) return;
        float a = clamp(amount, -1f, 1f);
        double cx = w / 2.0, cy = h / 2.0;
        double maxR = Math.sqrt(cx * cx + cy * cy);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c = px[i];
                int al = (c >>> 24) & 0xff;
                if (al == 0) continue;
                double d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / maxR;
                double k = smoothstep(0.45f, 1.0f, (float) d) * a;
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                if (k < 0) {
                    double f = 1.0 + k;
                    r = (int) Math.round(r * f); g = (int) Math.round(g * f); b = (int) Math.round(b * f);
                } else {
                    r = (int) Math.round(r + (255 - r) * k * 0.5);
                    g = (int) Math.round(g + (255 - g) * k * 0.5);
                    b = (int) Math.round(b + (255 - b) * k * 0.5);
                }
                px[i] = (al << 24) | (clamp8(r) << 16) | (clamp8(g) << 8) | clamp8(b);
            }
        }
    }

    /** Deterministic film grain. */
    public static void grain(int[] px, int w, int h, float amount) {
        if (px == null || amount <= 0f) return;
        float a = clamp(amount, 0f, 1f) * 40f;
        java.util.Random rnd = new java.util.Random(0x5EEDL);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int al = (c >>> 24) & 0xff;
            if (al == 0) continue;
            int n = Math.round((rnd.nextFloat() - 0.5f) * 2f * a);
            int r = clamp8(((c >>> 16) & 0xff) + n);
            int g = clamp8(((c >>> 8) & 0xff) + n);
            int b = clamp8((c & 0xff) + n);
            px[i] = (al << 24) | (r << 16) | (g << 8) | b;
        }
    }

    // ---- Colour space -------------------------------------------------------

    /** Returns {h in 0..360, s in 0..1, v in 0..1}. */
    public static float[] rgbToHsv(float r, float g, float b) {
        float rn = r / 255f, gn = g / 255f, bn = b / 255f;
        float mx = Math.max(rn, Math.max(gn, bn));
        float mn = Math.min(rn, Math.min(gn, bn));
        float d = mx - mn;
        float h = 0f;
        if (d > 1e-6f) {
            if (mx == rn) h = 60f * (((gn - bn) / d) % 6f);
            else if (mx == gn) h = 60f * (((bn - rn) / d) + 2f);
            else h = 60f * (((rn - gn) / d) + 4f);
        }
        if (h < 0) h += 360f;
        float s = mx <= 1e-6f ? 0f : d / mx;
        return new float[]{h, s, mx};
    }

    /** Returns {r,g,b} in 0..255. */
    public static float[] hsvToRgb(float h, float s, float v) {
        float hh = ((h % 360f) + 360f) % 360f;
        float c = v * s;
        float x = c * (1f - Math.abs((hh / 60f) % 2f - 1f));
        float m = v - c;
        float r, g, b;
        if (hh < 60) { r = c; g = x; b = 0; }
        else if (hh < 120) { r = x; g = c; b = 0; }
        else if (hh < 180) { r = 0; g = c; b = x; }
        else if (hh < 240) { r = 0; g = x; b = c; }
        else if (hh < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return new float[]{(r + m) * 255f, (g + m) * 255f, (b + m) * 255f};
    }

    /** Shortest signed angular distance between two hues. */
    public static float angleDiff(float a, float b) {
        float d = ((a - b) % 360f + 540f) % 360f - 180f;
        return d;
    }

    // ---- Helpers ------------------------------------------------------------

    public static float luma(float r, float g, float b) {
        return (float) (0.2126 * r + 0.7152 * g + 0.0722 * b);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        if (edge1 <= edge0) return x >= edge1 ? 1f : 0f;
        float t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float v, float lo, float hi) {
        if (!Float.isFinite(v)) return lo;
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int clamp8(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
