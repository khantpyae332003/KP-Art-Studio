package com.kp.artstudio.creative.mask;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java mask and retouch engine.
 *
 * <p>Masks are 8-bit alpha buffers (0 = excluded, 255 = included). Every
 * operation is deterministic and Android-free so it is unit-testable and
 * shared between preview and export.
 */
public final class MaskEngine {
    private MaskEngine() {}

    // ---- Mask creation ------------------------------------------------------

    /** Allocates a mask filled with {@code value}. */
    public static int[] create(int w, int h, int value) {
        int[] m = new int[Math.max(0, w * h)];
        java.util.Arrays.fill(m, clamp8(value));
        return m;
    }

    /** Paints a soft round brush dab into the mask. */
    public static void brush(int[] mask, int w, int h, float cx, float cy,
                             float radius, float hardness, int value) {
        if (mask == null || radius <= 0f) return;
        int x0 = Math.max(0, (int) Math.floor(cx - radius));
        int x1 = Math.min(w - 1, (int) Math.ceil(cx + radius));
        int y0 = Math.max(0, (int) Math.floor(cy - radius));
        int y1 = Math.min(h - 1, (int) Math.ceil(cy + radius));
        float hard = clamp01(hardness);
        int v = clamp8(value);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
                float d = (float) Math.sqrt(dx * dx + dy * dy) / radius;
                if (d > 1f) continue;
                float a = d <= hard ? 1f : 1f - (d - hard) / Math.max(1e-4f, 1f - hard);
                int i = y * w + x;
                mask[i] = clamp8(mask[i] + (v - mask[i]) * clamp01(a));
            }
        }
    }

    /** Fills a polygon (lasso selection) with {@code value}. */
    public static void polygon(int[] mask, int w, int h, float[] xs, float[] ys, int value) {
        if (mask == null || xs == null || ys == null || xs.length < 3) return;
        int n = Math.min(xs.length, ys.length);
        int v = clamp8(value);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (pointInPolygon(x + 0.5f, y + 0.5f, xs, ys, n)) {
                    mask[y * w + x] = v;
                }
            }
        }
    }

    /** Linear gradient mask from (x0,y0) to (x1,y1). */
    public static void linearGradient(int[] mask, int w, int h,
                                      float x0, float y0, float x1, float y1) {
        if (mask == null) return;
        float dx = x1 - x0, dy = y1 - y0;
        float len2 = dx * dx + dy * dy;
        if (len2 < 1e-6f) return;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float t = ((x - x0) * dx + (y - y0) * dy) / len2;
                mask[y * w + x] = clamp8(t * 255f);
            }
        }
    }

    /** Radial gradient mask centred at (cx,cy). */
    public static void radialGradient(int[] mask, int w, int h,
                                      float cx, float cy, float radius, boolean invert) {
        if (mask == null || radius <= 0f) return;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
                float d = (float) Math.sqrt(dx * dx + dy * dy) / radius;
                int v = clamp8((1f - Math.min(1f, d)) * 255f);
                mask[y * w + x] = invert ? 255 - v : v;
            }
        }
    }

    /** Selects pixels within {@code tolerance} of {@code color} (colour key). */
    public static void colorKey(int[] src, int[] mask, int w, int h, int color, int tolerance) {
        if (src == null || mask == null) return;
        int tol = Math.max(0, Math.min(255, tolerance));
        for (int i = 0; i < mask.length && i < src.length; i++) {
            int c = src[i];
            int dr = ((c >>> 16) & 0xff) - ((color >>> 16) & 0xff);
            int dg = ((c >>> 8) & 0xff) - ((color >>> 8) & 0xff);
            int db = (c & 0xff) - (color & 0xff);
            double d = Math.sqrt(dr * dr + dg * dg + db * db);
            mask[i] = d <= tol ? 255 : 0;
        }
    }

    // ---- Mask editing -------------------------------------------------------

    /** Inverts a mask in place. */
    public static void invert(int[] mask) {
        if (mask == null) return;
        for (int i = 0; i < mask.length; i++) mask[i] = 255 - clamp8(mask[i]);
    }

    /** Box-feathers a mask in place. */
    public static void feather(int[] mask, int w, int h, int radius) {
        if (mask == null || radius <= 0) return;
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
    }

    /** Morphological dilate (grow) or erode (shrink) by {@code radius}. */
    public static void morph(int[] mask, int w, int h, int radius, boolean dilate) {
        if (mask == null || radius <= 0) return;
        int r = Math.min(radius, 8);
        int[] src = mask.clone();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int best = dilate ? 0 : 255;
                for (int dy = -r; dy <= r; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -r; dx <= r; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) continue;
                        int v = src[yy * w + xx];
                        best = dilate ? Math.max(best, v) : Math.min(best, v);
                    }
                }
                mask[y * w + x] = best;
            }
        }
    }

    /** Refines edges by snapping the mask to nearby luminance edges. */
    public static void refineEdges(int[] src, int[] mask, int w, int h, int radius) {
        if (src == null || mask == null || radius <= 0) return;
        int r = Math.min(radius, 4);
        int[] out = mask.clone();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int m = mask[i];
                if (m == 0 || m == 255) continue;   // only touch the boundary band
                int bestV = m, bestGrad = -1;
                for (int dy = -r; dy <= r; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -r; dx <= r; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) continue;
                        int g = gradientAt(src, w, h, xx, yy);
                        if (g > bestGrad) { bestGrad = g; bestV = mask[yy * w + xx]; }
                    }
                }
                out[i] = bestV;
            }
        }
        System.arraycopy(out, 0, mask, 0, mask.length);
    }

    private static int gradientAt(int[] src, int w, int h, int x, int y) {
        int x0 = Math.max(0, x - 1), x1 = Math.min(w - 1, x + 1);
        int y0 = Math.max(0, y - 1), y1 = Math.min(h - 1, y + 1);
        int l = luma(src[y * w + x0]), r = luma(src[y * w + x1]);
        int t = luma(src[y0 * w + x]), b = luma(src[y1 * w + x]);
        return Math.abs(r - l) + Math.abs(b - t);
    }

    /** Applies a mask to an image's alpha channel (returns a new buffer). */
    public static int[] applyToAlpha(int[] src, int[] mask) {
        if (src == null || mask == null) return new int[0];
        int[] out = src.clone();
        int n = Math.min(out.length, mask.length);
        for (int i = 0; i < n; i++) {
            int a = (out[i] >>> 24) & 0xff;
            out[i] = ((a * clamp8(mask[i]) / 255) << 24) | (out[i] & 0x00ffffff);
        }
        return out;
    }

    /** Coverage fraction of the mask (0..1). */
    public static float coverage(int[] mask) {
        if (mask == null || mask.length == 0) return 0f;
        long sum = 0;
        for (int v : mask) sum += clamp8(v);
        return sum / (255f * mask.length);
    }

    // ---- Retouch / cleanup --------------------------------------------------

    /**
     * Content-aware fill: replaces the masked region with a smooth
     * interpolation of the surrounding unmasked pixels. Used by object removal
     * and healing.
     */
    public static int[] inpaint(int[] src, int[] mask, int w, int h, int iterations) {
        if (src == null || mask == null || w <= 0 || h <= 0) return new int[0];
        int[] out = src.clone();
        boolean[] hole = new boolean[w * h];
        for (int i = 0; i < hole.length && i < mask.length; i++) hole[i] = mask[i] > 127;

        int iters = Math.max(1, Math.min(200, iterations));
        for (int it = 0; it < iters; it++) {
            boolean changed = false;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (!hole[i]) continue;
                    long sa = 0, sr = 0, sg = 0, sb = 0;
                    int n = 0;
                    for (int dy = -1; dy <= 1; dy++) {
                        int yy = y + dy;
                        if (yy < 0 || yy >= h) continue;
                        for (int dx = -1; dx <= 1; dx++) {
                            int xx = x + dx;
                            if (xx < 0 || xx >= w) continue;
                            int j = yy * w + xx;
                            if (hole[j] && it == 0) continue;   // seed from known pixels
                            int c = out[j];
                            sa += (c >>> 24) & 0xff; sr += (c >>> 16) & 0xff;
                            sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
                        }
                    }
                    if (n == 0) continue;
                    out[i] = (int) ((sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n));
                    changed = true;
                }
            }
            if (!changed) break;
        }
        return out;
    }

    /** Clone stamp: copies a circular patch from (sx,sy) to (dx,dy). */
    public static void cloneStamp(int[] px, int w, int h, int sx, int sy, int dx, int dy,
                                  int radius, float opacity) {
        if (px == null || radius <= 0) return;
        float op = clamp01(opacity);
        int[] src = px.clone();
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y > radius * radius) continue;
                int tx = dx + x, ty = dy + y;
                int fx = sx + x, fy = sy + y;
                if (tx < 0 || ty < 0 || tx >= w || ty >= h) continue;
                if (fx < 0 || fy < 0 || fx >= w || fy >= h) continue;
                int from = src[fy * w + fx];
                int to = px[ty * w + tx];
                int a = (to >>> 24) & 0xff;
                int r = mix((to >>> 16) & 0xff, (from >>> 16) & 0xff, op);
                int g = mix((to >>> 8) & 0xff, (from >>> 8) & 0xff, op);
                int b = mix(to & 0xff, from & 0xff, op);
                px[ty * w + tx] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
    }

    /** Healing brush: blends the patch's low frequencies into the target. */
    public static void heal(int[] px, int w, int h, int sx, int sy, int dx, int dy,
                            int radius, float strength) {
        if (px == null || radius <= 0) return;
        float s = clamp01(strength);
        int[] src = px.clone();
        // Mean colour of the source patch.
        long sr = 0, sg = 0, sb = 0; int n = 0;
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y > radius * radius) continue;
                int fx = sx + x, fy = sy + y;
                if (fx < 0 || fy < 0 || fx >= w || fy >= h) continue;
                int c = src[fy * w + fx];
                sr += (c >>> 16) & 0xff; sg += (c >>> 8) & 0xff; sb += c & 0xff; n++;
            }
        }
        if (n == 0) return;
        int mr = (int) (sr / n), mg = (int) (sg / n), mb = (int) (sb / n);
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y > radius * radius) continue;
                int tx = dx + x, ty = dy + y;
                if (tx < 0 || ty < 0 || tx >= w || ty >= h) continue;
                int to = px[ty * w + tx];
                int a = (to >>> 24) & 0xff;
                int r = mix((to >>> 16) & 0xff, mr, s);
                int g = mix((to >>> 8) & 0xff, mg, s);
                int b = mix(to & 0xff, mb, s);
                px[ty * w + tx] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
    }

    /** Blemish fix: median-filters a small circular area. */
    public static void blemishFix(int[] px, int w, int h, int cx, int cy, int radius) {
        if (px == null || radius <= 0) return;
        int[] src = px.clone();
        List<Integer> rs = new ArrayList<>(), gs = new ArrayList<>(), bs = new ArrayList<>();
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y > radius * radius) continue;
                int fx = cx + x, fy = cy + y;
                if (fx < 0 || fy < 0 || fx >= w || fy >= h) continue;
                int c = src[fy * w + fx];
                rs.add((c >>> 16) & 0xff); gs.add((c >>> 8) & 0xff); bs.add(c & 0xff);
            }
        }
        if (rs.isEmpty()) return;
        int mr = median(rs), mg = median(gs), mb = median(bs);
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y > radius * radius) continue;
                int tx = cx + x, ty = cy + y;
                if (tx < 0 || ty < 0 || tx >= w || ty >= h) continue;
                int to = px[ty * w + tx];
                int a = (to >>> 24) & 0xff;
                px[ty * w + tx] = (a << 24) | (mr << 16) | (mg << 8) | mb;
            }
        }
    }

    private static int median(List<Integer> v) {
        java.util.Collections.sort(v);
        return v.get(v.size() / 2);
    }

    // ---- Helpers ------------------------------------------------------------

    private static boolean pointInPolygon(float px, float py, float[] xs, float[] ys, int n) {
        boolean in = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            if (((ys[i] > py) != (ys[j] > py))
                    && (px < (xs[j] - xs[i]) * (py - ys[i]) / (ys[j] - ys[i]) + xs[i])) {
                in = !in;
            }
        }
        return in;
    }

    private static int luma(int c) {
        return (int) (0.2126 * ((c >>> 16) & 0xff) + 0.7152 * ((c >>> 8) & 0xff) + 0.0722 * (c & 0xff));
    }

    private static int mix(int a, int b, float t) {
        return clamp8(a + (b - a) * t);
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
