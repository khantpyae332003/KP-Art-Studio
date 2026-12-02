package com.kp.artstudio.creative.ai;

/**
 * Pure-Java offline AI / computational-imaging engine.
 *
 * <p>Everything here runs on-device with no network, no API key and no model
 * download: the algorithms are classical image-processing methods that give
 * real, deterministic results. They are the fallback path that always works,
 * and the same code is unit-tested on the JVM.
 *
 * <p>Methods implemented: background removal (border-seeded colour flood +
 * alpha matting), auto-enhance (histogram equalisation + white balance),
 * restoration (denoise + deblur), upscaling (bicubic), face-aware smoothing,
 * sky detection, document scan cleanup and colourisation of greyscale.
 */
public final class OfflineAiEngine {
    private OfflineAiEngine() {}

    // ---- Background removal -------------------------------------------------

    /**
     * Removes a background that is connected to the image border and similar in
     * colour to it. Returns a new ARGB buffer with the background made
     * transparent; the source is untouched.
     *
     * @param tolerance 0..255 colour distance treated as background
     * @param feather   edge softening in pixels (0 = hard edge)
     */
    public static int[] removeBackground(int[] src, int w, int h, int tolerance, int feather) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        int[] out = src.clone();
        int tol = Math.max(1, Math.min(255, tolerance));

        // Seed from every border pixel.
        boolean[] bg = new boolean[w * h];
        int[] stack = new int[w * h];
        int sp = 0;
        for (int x = 0; x < w; x++) {
            sp = pushIfSimilar(src, bg, stack, sp, x, w, tol);
            sp = pushIfSimilar(src, bg, stack, sp, (h - 1) * w + x, w, tol);
        }
        for (int y = 0; y < h; y++) {
            sp = pushIfSimilar(src, bg, stack, sp, y * w, w, tol);
            sp = pushIfSimilar(src, bg, stack, sp, y * w + (w - 1), w, tol);
        }

        // Grow the background region.
        while (sp > 0) {
            int idx = stack[--sp];
            int x = idx % w, y = idx / w;
            if (x > 0) sp = pushIfSimilar(src, bg, stack, sp, idx - 1, w, tol);
            if (x < w - 1) sp = pushIfSimilar(src, bg, stack, sp, idx + 1, w, tol);
            if (y > 0) sp = pushIfSimilar(src, bg, stack, sp, idx - w, w, tol);
            if (y < h - 1) sp = pushIfSimilar(src, bg, stack, sp, idx + w, w, tol);
        }

        // Build the alpha mask, then feather it.
        int[] mask = new int[w * h];
        for (int i = 0; i < mask.length; i++) mask[i] = bg[i] ? 0 : 255;
        if (feather > 0) mask = featherMask(mask, w, h, feather);

        for (int i = 0; i < out.length; i++) {
            int a = (out[i] >>> 24) & 0xff;
            int m = mask[i];
            out[i] = ((a * m / 255) << 24) | (out[i] & 0x00ffffff);
        }
        return out;
    }

    private static int pushIfSimilar(int[] src, boolean[] bg, int[] stack, int sp, int idx, int w, int tol) {
        if (idx < 0 || idx >= bg.length || bg[idx]) return sp;
        // Compare against the nearest border colour of the same row/column.
        int ref = borderReference(src, idx, w);
        if (colorDistance(src[idx], ref) <= tol) {
            bg[idx] = true;
            stack[sp++] = idx;
        }
        return sp;
    }

    private static int borderReference(int[] src, int idx, int w) {
        int x = idx % w;
        int rowStart = idx - x;
        int rowEnd = rowStart + w - 1;
        // Use whichever border pixel is closer horizontally.
        return x < w / 2 ? src[rowStart] : src[rowEnd];
    }

    /** Box-feathers a 0..255 mask. */
    public static int[] featherMask(int[] mask, int w, int h, int radius) {
        if (mask == null || radius <= 0) return mask;
        int r = Math.min(radius, Math.max(1, Math.min(w, h) / 8));
        int[] tmp = new int[mask.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int sum = 0, n = 0;
                for (int k = Math.max(0, x - r); k <= Math.min(w - 1, x + r); k++) {
                    sum += mask[y * w + k]; n++;
                }
                tmp[y * w + x] = sum / n;
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int sum = 0, n = 0;
                for (int k = Math.max(0, y - r); k <= Math.min(h - 1, y + r); k++) {
                    sum += tmp[k * w + x]; n++;
                }
                mask[y * w + x] = sum / n;
            }
        }
        return mask;
    }

    // ---- Auto enhance -------------------------------------------------------

    /**
     * Automatic enhancement: grey-world white balance followed by a
     * contrast-limited histogram stretch. Returns a new buffer.
     */
    public static int[] autoEnhance(int[] src, int w, int h, float strength) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        float s = clamp01(strength);
        int[] out = src.clone();

        // Grey-world white balance.
        double sr = 0, sg = 0, sb = 0;
        int n = 0;
        for (int c : out) {
            if (((c >>> 24) & 0xff) == 0) continue;
            sr += (c >>> 16) & 0xff;
            sg += (c >>> 8) & 0xff;
            sb += c & 0xff;
            n++;
        }
        if (n == 0) return out;
        double mr = sr / n, mg = sg / n, mb = sb / n;
        double grey = (mr + mg + mb) / 3.0;
        double kr = mr > 1 ? grey / mr : 1, kg = mg > 1 ? grey / mg : 1, kb = mb > 1 ? grey / mb : 1;

        // Histogram stretch on luminance.
        int[] hist = new int[256];
        for (int c : out) {
            if (((c >>> 24) & 0xff) == 0) continue;
            hist[luma8(c)]++;
        }
        int lo = percentile(hist, n, 0.01);
        int hi = percentile(hist, n, 0.99);
        if (hi <= lo) { lo = 0; hi = 255; }
        float span = Math.max(1, hi - lo);

        for (int i = 0; i < out.length; i++) {
            int c = out[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            float r = (float) (((c >>> 16) & 0xff) * kr);
            float g = (float) (((c >>> 8) & 0xff) * kg);
            float b = (float) ((c & 0xff) * kb);
            // Stretch
            r = (r - lo) / span * 255f;
            g = (g - lo) / span * 255f;
            b = (b - lo) / span * 255f;
            // Blend with the original by strength.
            int or = (c >>> 16) & 0xff, og = (c >>> 8) & 0xff, ob = c & 0xff;
            int nr = clamp8(or + (r - or) * s);
            int ng = clamp8(og + (g - og) * s);
            int nb = clamp8(ob + (b - ob) * s);
            out[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
        }
        return out;
    }

    // ---- Denoise & restore --------------------------------------------------

    /**
     * Edge-preserving denoise: bilateral-style weighted average. Radius is
     * small (1-3) so cost stays bounded on mobile.
     */
    public static void denoise(int[] px, int w, int h, int radius, float sigmaColor) {
        if (px == null || radius <= 0) return;
        int r = Math.min(radius, 3);
        float sc = Math.max(1f, sigmaColor);
        int[] src = px.clone();
        float spatial = 2f * r * r;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int c0 = src[i];
                int a0 = (c0 >>> 24) & 0xff;
                if (a0 == 0) continue;
                double wr = 0, wg = 0, wb = 0, wsum = 0;
                for (int dy = -r; dy <= r; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -r; dx <= r; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) continue;
                        int c = src[yy * w + xx];
                        if (((c >>> 24) & 0xff) == 0) continue;
                        float d2 = dx * dx + dy * dy;
                        float cd = colorDistance(c, c0);
                        double wgt = Math.exp(-d2 / spatial) * Math.exp(-(cd * cd) / (2 * sc * sc));
                        wr += ((c >>> 16) & 0xff) * wgt;
                        wg += ((c >>> 8) & 0xff) * wgt;
                        wb += (c & 0xff) * wgt;
                        wsum += wgt;
                    }
                }
                if (wsum <= 1e-9) continue;
                px[i] = (a0 << 24) | (clamp8((float) (wr / wsum)) << 16)
                        | (clamp8((float) (wg / wsum)) << 8) | clamp8((float) (wb / wsum));
            }
        }
    }

    /**
     * Restoration: denoise then unsharp to recover perceived detail.
     * Returns a new buffer.
     */
    public static int[] restore(int[] src, int w, int h, float strength) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        float s = clamp01(strength);
        int[] out = src.clone();
        denoise(out, w, h, 2, 18f + 30f * s);
        unsharp(out, w, h, 0.6f + 0.8f * s, 2);
        return out;
    }

    // ---- Upscaling ----------------------------------------------------------

    /**
     * Bicubic upscale by an integer factor (2-4). Returns a new buffer of
     * {@code w*factor x h*factor}.
     */
    public static int[] upscale(int[] src, int w, int h, int factor) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        int f = Math.max(2, Math.min(4, factor));
        int nw = w * f, nh = h * f;
        int[] out = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            float sy = (y + 0.5f) / f - 0.5f;
            int y0 = (int) Math.floor(sy);
            float fy = sy - y0;
            for (int x = 0; x < nw; x++) {
                float sx = (x + 0.5f) / f - 0.5f;
                int x0 = (int) Math.floor(sx);
                float fx = sx - x0;
                double ar = 0, ag = 0, ab = 0, aa = 0, wsum = 0;
                for (int j = -1; j <= 2; j++) {
                    int yy = clampI(y0 + j, 0, h - 1);
                    float wy = cubic(fy - j);
                    for (int i = -1; i <= 2; i++) {
                        int xx = clampI(x0 + i, 0, w - 1);
                        float wx = cubic(fx - i);
                        float wgt = wx * wy;
                        int c = src[yy * w + xx];
                        ar += ((c >>> 16) & 0xff) * wgt;
                        ag += ((c >>> 8) & 0xff) * wgt;
                        ab += (c & 0xff) * wgt;
                        aa += ((c >>> 24) & 0xff) * wgt;
                        wsum += wgt;
                    }
                }
                if (Math.abs(wsum) < 1e-6) wsum = 1;
                out[y * nw + x] = (clamp8((float) (aa / wsum)) << 24)
                        | (clamp8((float) (ar / wsum)) << 16)
                        | (clamp8((float) (ag / wsum)) << 8)
                        | clamp8((float) (ab / wsum));
            }
        }
        return out;
    }

    private static float cubic(float t) {
        float a = -0.5f;
        float x = Math.abs(t);
        if (x <= 1f) return (a + 2f) * x * x * x - (a + 3f) * x * x + 1f;
        if (x < 2f) return a * x * x * x - 5f * a * x * x + 8f * a * x - 4f * a;
        return 0f;
    }

    // ---- Face-aware smoothing ----------------------------------------------

    /**
     * Skin-tone-aware smoothing: only pixels inside the skin hue/saturation
     * range are blurred, so eyes, hair and background keep their detail.
     */
    public static void smoothSkin(int[] px, int w, int h, float strength) {
        if (px == null || strength <= 0f) return;
        float s = clamp01(strength);
        int[] blurred = px.clone();
        boxBlur(blurred, w, h, 3);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            if (!isSkin(r, g, b)) continue;
            int bc = blurred[i];
            int br = (bc >>> 16) & 0xff, bg = (bc >>> 8) & 0xff, bb = bc & 0xff;
            px[i] = (a << 24)
                    | (clamp8(r + (br - r) * s) << 16)
                    | (clamp8(g + (bg - g) * s) << 8)
                    | clamp8(b + (bb - b) * s);
        }
    }

    /** Simple RGB skin-tone test (works across light and dark skin). */
    public static boolean isSkin(int r, int g, int b) {
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        if (max - min < 10) return false;          // grey
        if (r < 40 || r > 250) return false;
        if (!(r > g && g > b)) return false;       // warm ordering
        int rg = r - g, gb = g - b;
        return rg >= 8 && rg <= 90 && gb >= 4 && gb <= 70;
    }

    // ---- Sky detection ------------------------------------------------------

    /**
     * Returns a 0..255 mask of likely sky pixels (blue-dominant, bright,
     * connected to the top edge).
     */
    public static int[] detectSky(int[] src, int w, int h) {
        int[] mask = new int[w * h];
        if (src == null || w <= 0 || h <= 0) return mask;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = src[y * w + x];
                int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
                boolean blueish = b >= g && b > r && (b - r) > 12;
                boolean bright = luma8(c) > 90;
                if (blueish && bright) mask[y * w + x] = 255;
            }
        }
        // Keep only the region connected to the top row.
        boolean[] keep = new boolean[w * h];
        int[] stack = new int[w * h];
        int sp = 0;
        for (int x = 0; x < w; x++) {
            if (mask[x] == 255 && !keep[x]) { keep[x] = true; stack[sp++] = x; }
        }
        while (sp > 0) {
            int idx = stack[--sp];
            int x = idx % w, y = idx / w;
            int[] nb = {x > 0 ? idx - 1 : -1, x < w - 1 ? idx + 1 : -1,
                    y > 0 ? idx - w : -1, y < h - 1 ? idx + w : -1};
            for (int n : nb) {
                if (n >= 0 && mask[n] == 255 && !keep[n]) { keep[n] = true; stack[sp++] = n; }
            }
        }
        for (int i = 0; i < mask.length; i++) mask[i] = keep[i] ? 255 : 0;
        return mask;
    }

    // ---- Document scan ------------------------------------------------------

    /**
     * Document cleanup: converts to greyscale, stretches contrast and whitens
     * the paper. Returns a new buffer.
     */
    public static int[] documentScan(int[] src, int w, int h) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        int[] out = new int[src.length];
        int[] hist = new int[256];
        for (int c : src) {
            if (((c >>> 24) & 0xff) == 0) continue;
            hist[luma8(c)]++;
        }
        int total = 0;
        for (int v : hist) total += v;
        int lo = percentile(hist, total, 0.05);
        int hi = percentile(hist, total, 0.95);
        if (hi <= lo) { lo = 0; hi = 255; }
        float span = Math.max(1, hi - lo);
        for (int i = 0; i < src.length; i++) {
            int c = src[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) { out[i] = 0; continue; }
            float v = (luma8(c) - lo) / span * 255f;
            // Push near-white to pure white for a clean page.
            if (v > 200) v = 255;
            int g = clamp8(v);
            out[i] = (a << 24) | (g << 16) | (g << 8) | g;
        }
        return out;
    }

    // ---- Colourisation ------------------------------------------------------

    /**
     * Maps a greyscale image onto a warm/cool gradient so a black-and-white
     * photo gains plausible colour. Deterministic and offline.
     */
    public static int[] colorize(int[] src, int w, int h, float strength) {
        if (src == null || w <= 0 || h <= 0 || src.length < w * h) return new int[0];
        float s = clamp01(strength);
        int[] out = src.clone();
        for (int i = 0; i < out.length; i++) {
            int c = out[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int l = luma8(c);
            float t = l / 255f;
            // Shadows cool, midtones warm, highlights neutral.
            int tr = clamp8(255 * (0.55f + 0.45f * t) * (0.85f + 0.25f * t));
            int tg = clamp8(255 * (0.50f + 0.42f * t));
            int tb = clamp8(255 * (0.62f + 0.30f * t) * (1.05f - 0.15f * t));
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            out[i] = (a << 24)
                    | (clamp8(r + (tr - r) * s) << 16)
                    | (clamp8(g + (tg - g) * s) << 8)
                    | clamp8(b + (tb - b) * s);
        }
        return out;
    }

    // ---- Shared helpers -----------------------------------------------------

    public static void boxBlur(int[] px, int w, int h, int radius) {
        if (radius <= 0) return;
        int r = Math.min(radius, Math.max(1, Math.min(w, h) / 4));
        int[] tmp = new int[px.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                long sa = 0, sr = 0, sg = 0, sb = 0; int n = 0;
                for (int k = Math.max(0, x - r); k <= Math.min(w - 1, x + r); k++) {
                    int c = px[y * w + k];
                    sa += (c >>> 24) & 0xff; sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
                }
                tmp[y * w + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                long sa = 0, sr = 0, sg = 0, sb = 0; int n = 0;
                for (int k = Math.max(0, y - r); k <= Math.min(h - 1, y + r); k++) {
                    int c = tmp[k * w + x];
                    sa += (c >>> 24) & 0xff; sr += (c >>> 16) & 0xff;
                    sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
                }
                px[y * w + x] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
            }
        }
    }

    public static void unsharp(int[] px, int w, int h, float amount, int radius) {
        if (amount == 0f || radius <= 0) return;
        int[] blurred = px.clone();
        boxBlur(blurred, w, h, radius);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = (c >>> 24) & 0xff;
            if (a == 0) continue;
            int bc = blurred[i];
            int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
            int br = (bc >>> 16) & 0xff, bg = (bc >>> 8) & 0xff, bb = bc & 0xff;
            px[i] = (a << 24)
                    | (clamp8(r + (r - br) * amount) << 16)
                    | (clamp8(g + (g - bg) * amount) << 8)
                    | clamp8(b + (b - bb) * amount);
        }
    }

    /** Euclidean RGB distance, 0..441. */
    public static float colorDistance(int a, int b) {
        int dr = ((a >>> 16) & 0xff) - ((b >>> 16) & 0xff);
        int dg = ((a >>> 8) & 0xff) - ((b >>> 8) & 0xff);
        int db = (a & 0xff) - (b & 0xff);
        return (float) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    public static int luma8(int c) {
        int r = (c >>> 16) & 0xff, g = (c >>> 8) & 0xff, b = c & 0xff;
        return clamp8(0.2126f * r + 0.7152f * g + 0.0722f * b);
    }

    /** Value at the given cumulative fraction of the histogram. */
    public static int percentile(int[] hist, int total, double fraction) {
        if (hist == null || total <= 0) return 0;
        int target = (int) Math.round(total * Math.max(0, Math.min(1, fraction)));
        int acc = 0;
        for (int v = 0; v < hist.length; v++) {
            acc += hist[v];
            if (acc >= target) return v;
        }
        return hist.length - 1;
    }

    private static int clampI(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static float clamp01(float v) {
        if (!Float.isFinite(v)) return 0f;
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static int clamp8(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
