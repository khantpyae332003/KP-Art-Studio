package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

/** Pure-Java image processing: adjustments, effects, geometry and frames. Works on any size; scale-aware. */
final class Filters {
    private Filters() {}

    static final int MAX_SIDE = 2048;

    // ---------------------------------------------------------------- pixels
    static int[] pixels(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] p = new int[w * h];
        b.getPixels(p, 0, w, 0, 0, w, h);
        return p;
    }

    static Bitmap bitmap(int[] p, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(p, 0, w, 0, 0, w, h);
        return b;
    }

    static int clamp(float v) {
        if (v <= 0f) return 0;
        if (v >= 255f) return 255;
        return (int) (v + 0.5f);
    }

    static int argb(int a, float r, float g, float b) {
        return (a << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    static float lum(int c) {
        return 0.299f * ((c >> 16) & 255) + 0.587f * ((c >> 8) & 255) + 0.114f * (c & 255);
    }

    static Bitmap scaleToMax(Bitmap src, int max) {
        int w = src.getWidth(), h = src.getHeight();
        float k = Math.min(1f, max / (float) Math.max(w, h));
        if (k >= 1f) return src;
        return Bitmap.createScaledBitmap(src, Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), true);
    }

    /** Three-pass box blur (close to gaussian). */
    static int[] blur(int[] src, int w, int h, int r) {
        int[] a = src.clone();
        if (r < 1) return a;
        r = Math.min(r, Math.max(1, Math.min(w, h) / 2));
        int[] t = new int[w * h];
        for (int i = 0; i < 3; i++) {
            boxH(a, t, w, h, r);
            boxV(t, a, w, h, r);
        }
        return a;
    }

    private static void boxH(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int base = y * w, sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[base + Math.min(Math.max(i, 0), w - 1)];
                sa += c >>> 24; sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255;
            }
            for (int x = 0; x < w; x++) {
                out[base + x] = ((sa / div) << 24) | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int o = in[base + Math.max(x - r, 0)];
                int n = in[base + Math.min(x + r + 1, w - 1)];
                sa += (n >>> 24) - (o >>> 24);
                sr += ((n >> 16) & 255) - ((o >> 16) & 255);
                sg += ((n >> 8) & 255) - ((o >> 8) & 255);
                sb += (n & 255) - (o & 255);
            }
        }
    }

    private static void boxV(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[Math.min(Math.max(i, 0), h - 1) * w + x];
                sa += c >>> 24; sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = ((sa / div) << 24) | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int o = in[Math.max(y - r, 0) * w + x];
                int n = in[Math.min(y + r + 1, h - 1) * w + x];
                sa += (n >>> 24) - (o >>> 24);
                sr += ((n >> 16) & 255) - ((o >> 16) & 255);
                sg += ((n >> 8) & 255) - ((o >> 8) & 255);
                sb += (n & 255) - (o & 255);
            }
        }
    }

    private static float unit(int w, int h) {
        return Math.max(w, h) / 1000f;
    }

    // ---------------------------------------------------------------- adjust
    static final int BRIGHTNESS = 0, CONTRAST = 1, SATURATION = 2, EXPOSURE = 3, WARMTH = 4, TINT = 5,
            HIGHLIGHTS = 6, SHADOWS = 7, FADE = 8, VIGNETTE = 9, SHARPEN = 10, BLUR = 11;
    static final int ADJUST_COUNT = 12;

    static int adjustMin(int i) {
        return (i == FADE || i == VIGNETTE || i == SHARPEN || i == BLUR) ? 0 : -100;
    }

    static boolean isNeutral(int[] v) {
        for (int x : v) if (x != 0) return false;
        return true;
    }

    static Bitmap adjust(Bitmap src, int[] v) {
        int w = src.getWidth(), h = src.getHeight();
        float u = unit(w, h);
        int[] p = pixels(src);
        if (v[BLUR] > 0) p = blur(p, w, h, Math.max(1, Math.round(v[BLUR] / 100f * 24f * u)));
        if (v[SHARPEN] > 0) {
            int[] b = blur(p, w, h, Math.max(1, Math.round(1.5f * u)));
            float amt = v[SHARPEN] / 100f * 1.6f;
            for (int i = 0; i < p.length; i++) {
                int c = p[i], d = b[i];
                p[i] = argb(c >>> 24,
                        ((c >> 16) & 255) + amt * (((c >> 16) & 255) - ((d >> 16) & 255)),
                        ((c >> 8) & 255) + amt * (((c >> 8) & 255) - ((d >> 8) & 255)),
                        (c & 255) + amt * ((c & 255) - (d & 255)));
            }
        }
        float bri = v[BRIGHTNESS] * 0.8f;
        float con = v[CONTRAST] >= 0 ? 1f + v[CONTRAST] / 100f : 1f + v[CONTRAST] / 150f;
        float sat = 1f + v[SATURATION] / 100f;
        float exp = (float) Math.pow(2, v[EXPOSURE] / 100f * 1.5f);
        float warm = v[WARMTH] * 0.3f, tint = v[TINT] * 0.25f;
        float hi = v[HIGHLIGHTS] / 100f * 70f, sh = v[SHADOWS] / 100f * 70f;
        float fade = v[FADE] / 100f;
        float vig = v[VIGNETTE] / 100f;
        float cxp = w / 2f, cyp = h / 2f, maxD = (float) Math.hypot(cxp, cyp);
        for (int y = 0; y < h; y++) {
            float dy = (y - cyp) / maxD;
            for (int x = 0; x < w; x++) {
                int i = y * w + x, c = p[i];
                float r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                r *= exp; g *= exp; b *= exp;
                r += bri; g += bri; b += bri;
                r = (r - 128f) * con + 128f; g = (g - 128f) * con + 128f; b = (b - 128f) * con + 128f;
                if (hi != 0f || sh != 0f) {
                    float l = Math.max(0f, Math.min(1f, (0.299f * r + 0.587f * g + 0.114f * b) / 255f));
                    float d = hi * l * l + sh * (1f - l) * (1f - l);
                    r += d; g += d; b += d;
                }
                if (sat != 1f) {
                    float l = 0.299f * r + 0.587f * g + 0.114f * b;
                    r = l + (r - l) * sat; g = l + (g - l) * sat; b = l + (b - l) * sat;
                }
                r += warm + tint * 0.4f; g -= tint; b += -warm + tint * 0.5f;
                if (fade > 0f) {
                    r = r * (1f - 0.25f * fade) + 34f * fade; g = g * (1f - 0.25f * fade) + 34f * fade; b = b * (1f - 0.25f * fade) + 38f * fade;
                    float l = 0.299f * r + 0.587f * g + 0.114f * b, s2 = 1f - 0.3f * fade;
                    r = l + (r - l) * s2; g = l + (g - l) * s2; b = l + (b - l) * s2;
                }
                if (vig > 0f) {
                    float dx = (x - cxp) / maxD, d = (float) Math.sqrt(dx * dx + dy * dy);
                    float f = 1f - vig * 0.9f * smooth(0.35f, 1.05f, d);
                    r *= f; g *= f; b *= f;
                }
                p[i] = argb(c >>> 24, r, g, b);
            }
        }
        return bitmap(p, w, h);
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------- effects
    static final String[] EFFECTS = {"Original", "B&W", "Sepia", "Vintage", "Cool", "Warm", "Lomo", "Noir", "Pop",
            "Fade", "Film", "Cross", "Duotone", "Posterize", "Pixelate", "Sketch", "Emboss", "Glitch", "Halftone",
            "Soft blur", "Invert", "Solarize", "Glow", "Neon", "Mono tint"};

    static Bitmap effect(Bitmap src, int index, float intensity) {
        if (index <= 0 || intensity <= 0f) return src.copy(Bitmap.Config.ARGB_8888, false);
        int w = src.getWidth(), h = src.getHeight();
        int[] o = pixels(src);
        int[] f = effectPixels(o, w, h, index);
        if (intensity < 1f) {
            float t = intensity;
            for (int i = 0; i < f.length; i++) {
                int a = o[i], b = f[i];
                f[i] = argb(a >>> 24,
                        ((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t,
                        ((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t,
                        (a & 255) + ((b & 255) - (a & 255)) * t);
            }
        }
        return bitmap(f, w, h);
    }

    private interface PixelOp {
        int apply(float r, float g, float b, int a, int x, int y);
    }

    private static int[] map(int[] o, int w, int h, PixelOp op) {
        int[] f = new int[o.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x, c = o[i];
                f[i] = op.apply((c >> 16) & 255, (c >> 8) & 255, c & 255, c >>> 24, x, y);
            }
        }
        return f;
    }

    private static float vignetteFactor(int x, int y, int w, int h, float strength) {
        float dx = (x - w / 2f) / (w / 2f), dy = (y - h / 2f) / (h / 2f);
        float d = (float) Math.sqrt(dx * dx + dy * dy) / 1.4142f;
        return 1f - strength * smooth(0.3f, 1f, d);
    }

    private static float noise(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 1023) / 1023f - 0.5f;
    }

    private static float[] lumArray(int[] o) {
        float[] l = new float[o.length];
        for (int i = 0; i < o.length; i++) l[i] = lum(o[i]);
        return l;
    }

    private static float[] sobel(int[] o, int w, int h, int k) {
        float[] l = lumArray(o);
        float[] m = new float[o.length];
        for (int y = 0; y < h; y++) {
            int ym = Math.max(0, y - k) * w, yp = Math.min(h - 1, y + k) * w, y0 = y * w;
            for (int x = 0; x < w; x++) {
                int xm = Math.max(0, x - k), xp = Math.min(w - 1, x + k);
                float gx = (l[ym + xp] + 2 * l[y0 + xp] + l[yp + xp]) - (l[ym + xm] + 2 * l[y0 + xm] + l[yp + xm]);
                float gy = (l[yp + xm] + 2 * l[yp + x] + l[yp + xp]) - (l[ym + xm] + 2 * l[ym + x] + l[ym + xp]);
                m[y0 + x] = (float) Math.sqrt(gx * gx + gy * gy) / 4f;
            }
        }
        return m;
    }

    private static float curve(float v, float amount) {
        float t = v / 255f;
        float s = t * t * (3 - 2 * t);
        return 255f * (t + (s - t) * amount);
    }

    private static int[] effectPixels(int[] o, int w, int h, int index) {
        final float u = unit(w, h);
        switch (EFFECTS[index]) {
            case "B&W":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = (0.299f * r + 0.587f * g + 0.114f * b - 128f) * 1.1f + 128f;
                    return argb(a, l, l, l);
                });
            case "Sepia":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, .393f * r + .769f * g + .189f * b,
                        .349f * r + .686f * g + .168f * b, .272f * r + .534f * g + .131f * b));
            case "Vintage":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float sr = .393f * r + .769f * g + .189f * b, sg = .349f * r + .686f * g + .168f * b, sb = .272f * r + .534f * g + .131f * b;
                    float nr = (r + sr) / 2f * .85f + 34, ng = (g + sg) / 2f * .85f + 28, nb = (b + sb) / 2f * .8f + 22;
                    float v = vignetteFactor(x, y, w, h, .45f);
                    return argb(a, nr * v, ng * v, nb * v);
                });
            case "Cool":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, r * .88f, g * .98f + 4, b * 1.1f + 16));
            case "Warm":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, r * 1.08f + 16, g * 1.02f + 5, b * .84f));
            case "Lomo":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = .299f * r + .587f * g + .114f * b;
                    float nr = l + (r - l) * 1.35f, ng = l + (g - l) * 1.35f, nb = l + (b - l) * 1.35f;
                    nr = (nr - 128) * 1.3f + 128; ng = (ng - 128) * 1.3f + 128; nb = (nb - 128) * 1.3f + 118;
                    float v = vignetteFactor(x, y, w, h, .75f);
                    return argb(a, nr * v, ng * v, nb * v);
                });
            case "Noir":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = (.299f * r + .587f * g + .114f * b - 128) * 1.7f + 118;
                    l *= vignetteFactor(x, y, w, h, .55f);
                    return argb(a, l, l, l);
                });
            case "Pop":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = .299f * r + .587f * g + .114f * b;
                    return argb(a, ((l + (r - l) * 1.9f) - 128) * 1.15f + 128, ((l + (g - l) * 1.9f) - 128) * 1.15f + 128, ((l + (b - l) * 1.9f) - 128) * 1.15f + 128);
                });
            case "Fade":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = .299f * r + .587f * g + .114f * b;
                    return argb(a, (l + (r - l) * .65f) * .78f + 45, (l + (g - l) * .65f) * .78f + 45, (l + (b - l) * .65f) * .78f + 50);
                });
            case "Film":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = (.299f * r + .587f * g + .114f * b) / 255f;
                    float nr = curve(r, .5f), ng = curve(g, .5f), nb = curve(b, .5f);
                    float sh = (1 - l) * (1 - l) * 22, hi = l * l * 20;
                    float gr = noise(x, y) * 22;
                    return argb(a, nr - sh * .4f + hi + gr, ng + sh * .5f + hi * .45f + gr, nb + sh - hi * .6f + gr);
                });
            case "Cross":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, curve(r, 1f) * 1.05f, curve(g, .6f) * 1.08f - 6, b * .7f + 48));
            case "Duotone":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float t = (.299f * r + .587f * g + .114f * b) / 255f;
                    return argb(a, 0x2d + (0xff - 0x2d) * t, 0x1b + (0xc1 - 0x1b) * t, 0x69 + (0x5e - 0x69) * t);
                });
            case "Posterize":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, Math.round(r / 255f * 4) * 63.75f, Math.round(g / 255f * 4) * 63.75f, Math.round(b / 255f * 4) * 63.75f));
            case "Pixelate": {
                int bs = Math.max(2, Math.round(14 * u));
                int[] f = new int[o.length];
                for (int by = 0; by < h; by += bs) {
                    for (int bx = 0; bx < w; bx += bs) {
                        int c = o[Math.min(h - 1, by + bs / 2) * w + Math.min(w - 1, bx + bs / 2)];
                        for (int y = by; y < Math.min(h, by + bs); y++)
                            for (int x = bx; x < Math.min(w, bx + bs); x++) f[y * w + x] = c;
                    }
                }
                return f;
            }
            case "Sketch": {
                float[] m = sobel(o, w, h, Math.max(1, Math.round(u)));
                float[] l = lumArray(o);
                int[] f = new int[o.length];
                for (int i = 0; i < f.length; i++) {
                    float v = 255 - Math.min(255f, m[i] * 1.6f);
                    v = v * .85f + l[i] * .15f + 20;
                    f[i] = argb(o[i] >>> 24, v, v, v * .97f);
                }
                return f;
            }
            case "Emboss": {
                float[] l = lumArray(o);
                int k = Math.max(1, Math.round(u));
                int[] f = new int[o.length];
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        float d = l[Math.min(h - 1, y + k) * w + Math.min(w - 1, x + k)] - l[Math.max(0, y - k) * w + Math.max(0, x - k)];
                        float v = 128 + d * 2;
                        f[y * w + x] = argb(o[y * w + x] >>> 24, v, v, v);
                    }
                return f;
            }
            case "Glitch": {
                int d = Math.max(2, Math.round(10 * u));
                int band = Math.max(4, h / 22);
                int[] f = new int[o.length];
                for (int y = 0; y < h; y++) {
                    int bi = y / band;
                    float nz = noise(bi, 7);
                    int shift = Math.abs(nz) > .3f ? Math.round(nz * 50 * u) : 0;
                    for (int x = 0; x < w; x++) {
                        int xs = Math.min(w - 1, Math.max(0, x + shift));
                        int cr = o[y * w + Math.min(w - 1, xs + d)], cg = o[y * w + xs], cb = o[y * w + Math.max(0, xs - d)];
                        f[y * w + x] = (o[y * w + x] & 0xff000000) | (cr & 0xff0000) | (cg & 0xff00) | (cb & 0xff);
                    }
                }
                return f;
            }
            case "Halftone": {
                int s = Math.max(4, Math.round(9 * u));
                Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(out);
                c.drawColor(0xfff6f1e7);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                for (int by = 0; by < h; by += s) {
                    for (int bx = 0; bx < w; bx += s) {
                        long sr = 0, sg = 0, sb = 0; int n = 0;
                        for (int y = by; y < Math.min(h, by + s); y += 2)
                            for (int x = bx; x < Math.min(w, bx + s); x += 2) {
                                int col = o[y * w + x];
                                sr += (col >> 16) & 255; sg += (col >> 8) & 255; sb += col & 255; n++;
                            }
                        if (n == 0) continue;
                        int ar = (int) (sr / n), ag = (int) (sg / n), ab = (int) (sb / n);
                        float l = (.299f * ar + .587f * ag + .114f * ab) / 255f;
                        float rad = s * 0.5f * (float) Math.sqrt(1 - l) * 1.4f;
                        p.setColor(Color.rgb((int) (ar * .8f), (int) (ag * .8f), (int) (ab * .8f)));
                        c.drawCircle(bx + s / 2f, by + s / 2f, rad, p);
                    }
                }
                return pixels(out);
            }
            case "Soft blur":
                return blur(o, w, h, Math.max(1, Math.round(8 * u)));
            case "Invert":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, 255 - r, 255 - g, 255 - b));
            case "Solarize":
                return map(o, w, h, (r, g, b, a, x, y) -> argb(a, r > 128 ? 255 - r : r, g > 128 ? 255 - g : g, b > 128 ? 255 - b : b));
            case "Glow": {
                int[] bl = blur(o, w, h, Math.max(1, Math.round(14 * u)));
                int[] f = new int[o.length];
                for (int i = 0; i < f.length; i++) {
                    int a = o[i], b = bl[i];
                    f[i] = argb(a >>> 24, screen((a >> 16) & 255, (b >> 16) & 255), screen((a >> 8) & 255, (b >> 8) & 255), screen(a & 255, b & 255));
                }
                return f;
            }
            case "Neon": {
                float[] m = sobel(o, w, h, Math.max(1, Math.round(u)));
                int[] f = new int[o.length];
                float[] hsv = new float[3];
                for (int i = 0; i < f.length; i++) {
                    Color.colorToHSV(o[i], hsv);
                    hsv[1] = Math.max(.75f, hsv[1]);
                    hsv[2] = Math.min(1f, m[i] / 90f);
                    f[i] = (o[i] & 0xff000000) | (Color.HSVToColor(hsv) & 0xffffff);
                }
                return f;
            }
            case "Mono tint":
                return map(o, w, h, (r, g, b, a, x, y) -> {
                    float l = .299f * r + .587f * g + .114f * b;
                    return argb(a, l * .75f + 20, l * .85f + 18, l * 1.05f + 26);
                });
            default:
                return o.clone();
        }
    }

    private static float screen(int a, int b) {
        return 255f - (255f - a) * (255f - b) / 255f;
    }

    // ---------------------------------------------------------------- geometry
    static final class Geo {
        final Bitmap bitmap;
        final Matrix matrix;

        Geo(Bitmap bitmap, Matrix matrix) {
            this.bitmap = bitmap;
            this.matrix = matrix;
        }
    }

    static Geo transform(Bitmap src, Matrix m, int ow, int oh) {
        Bitmap out = Bitmap.createBitmap(Math.max(1, ow), Math.max(1, oh), Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return new Geo(out, m);
    }

    static Geo rotate90(Bitmap src, boolean clockwise) {
        int w = src.getWidth(), h = src.getHeight();
        Matrix m = new Matrix();
        if (clockwise) { m.setRotate(90); m.postTranslate(h, 0); } else { m.setRotate(-90); m.postTranslate(0, w); }
        return transform(src, m, h, w);
    }

    static Geo flip(Bitmap src, boolean horizontal) {
        int w = src.getWidth(), h = src.getHeight();
        Matrix m = new Matrix();
        if (horizontal) { m.setScale(-1, 1); m.postTranslate(w, 0); } else { m.setScale(1, -1); m.postTranslate(0, h); }
        return transform(src, m, w, h);
    }

    static Matrix straightenMatrix(int w, int h, float deg) {
        double t = Math.toRadians(Math.abs(deg));
        float cos = (float) Math.cos(t), sin = (float) Math.sin(t);
        float s = Math.max((w * cos + h * sin) / w, (w * sin + h * cos) / h);
        Matrix m = new Matrix();
        m.setTranslate(-w / 2f, -h / 2f);
        m.postRotate(deg);
        m.postScale(s, s);
        m.postTranslate(w / 2f, h / 2f);
        return m;
    }

    static Geo straighten(Bitmap src, float deg) {
        return transform(src, straightenMatrix(src.getWidth(), src.getHeight(), deg), src.getWidth(), src.getHeight());
    }

    static Geo crop(Bitmap src, int l, int t, int r, int b) {
        l = Math.max(0, l); t = Math.max(0, t);
        r = Math.min(src.getWidth(), r); b = Math.min(src.getHeight(), b);
        Bitmap out = Bitmap.createBitmap(src, l, t, Math.max(1, r - l), Math.max(1, b - t));
        Matrix m = new Matrix();
        m.setTranslate(-l, -t);
        return new Geo(out, m);
    }

    static Geo resize(Bitmap src, int nw, int nh) {
        Matrix m = new Matrix();
        m.setScale(nw / (float) src.getWidth(), nh / (float) src.getHeight());
        return new Geo(Bitmap.createScaledBitmap(src, Math.max(1, nw), Math.max(1, nh), true), m);
    }

    /** Places the photo on a canvas of the given aspect ratio with a blurred or solid background. */
    static Geo fit(Bitmap src, float ratio, boolean blurBackground, int color) {
        int w = src.getWidth(), h = src.getHeight();
        int ow, oh;
        if (ratio > w / (float) h) { oh = h; ow = Math.round(h * ratio); } else { ow = w; oh = Math.round(w / ratio); }
        float k = Math.min(1f, MAX_SIDE / (float) Math.max(ow, oh));
        ow = Math.max(1, Math.round(ow * k));
        oh = Math.max(1, Math.round(oh * k));
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        if (blurBackground) {
            float cover = Math.max(ow / (float) w, oh / (float) h);
            int sw = Math.max(1, Math.round(w * cover / 10f)), shh = Math.max(1, Math.round(h * cover / 10f));
            Bitmap small = Bitmap.createScaledBitmap(src, sw, shh, true);
            int[] px = blur(pixels(small), sw, shh, Math.max(1, Math.max(sw, shh) / 40));
            Bitmap bl = bitmap(px, sw, shh);
            float bw = sw * 10f, bh = shh * 10f;
            c.drawBitmap(bl, null, new RectF((ow - bw) / 2f, (oh - bh) / 2f, (ow + bw) / 2f, (oh + bh) / 2f), p);
            c.drawColor(0x26000000);
        } else {
            c.drawColor(color);
        }
        float s = Math.min(ow / (float) w, oh / (float) h);
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postTranslate((ow - w * s) / 2f, (oh - h * s) / 2f);
        c.drawBitmap(src, m, p);
        return new Geo(out, m);
    }

    // ---------------------------------------------------------------- frames
    static final String[] FRAMES = {"None", "Solid", "Polaroid", "Double", "Film", "Dashed", "Shadow", "Neon"};

    static Bitmap frame(Bitmap src, int style, int widthPct, int color, int radiusPct) {
        int w = src.getWidth(), h = src.getHeight(), minD = Math.min(w, h);
        float bw = widthPct / 100f * minD * 0.15f;
        float rad = radiusPct / 100f * minD * 0.25f;
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float l, t, r, b; // padding
        switch (style) {
            case 1: case 3: l = t = r = b = Math.max(bw, style == 3 ? minD * 0.03f : 0); break;
            case 2: l = t = r = Math.max(bw, minD * 0.04f); b = l * 3.5f; break;
            case 4: t = b = Math.max(bw, minD * 0.09f); l = r = Math.max(bw * 0.4f, minD * 0.02f); break;
            case 6: l = t = r = b = Math.max(bw, minD * 0.08f); break;
            case 7: l = t = r = b = Math.max(bw, minD * 0.06f); break;
            default: l = t = r = b = 0; break;
        }
        int ow = Math.round(w + l + r), oh = Math.round(h + t + b);
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        RectF img = new RectF(l, t, l + w, t + h);
        int contrast = lum(color) > 140 ? 0xff111111 : 0xfff5f5f5;
        if (style == 7) c.drawColor(0xff0b0b12); else if (style != 0 && style != 5) c.drawColor(color);
        if (style == 6) {
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setColor(0xffffffff);
            sp.setShadowLayer(l * 0.4f, 0, l * 0.12f, 0x88000000);
            c.drawRect(img, sp);
        }
        if (style == 7) {
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            g.setStyle(Paint.Style.STROKE);
            g.setColor(color);
            g.setStrokeWidth(l * 0.25f);
            g.setMaskFilter(new BlurMaskFilter(l * 0.35f, BlurMaskFilter.Blur.NORMAL));
            RectF gr = new RectF(img);
            gr.inset(-l * 0.35f, -l * 0.35f);
            c.drawRect(gr, g);
            g.setMaskFilter(null);
            g.setStrokeWidth(Math.max(2f, l * 0.06f));
            g.setColor(Color.WHITE);
            c.drawRect(gr, g);
        }
        // the photo, with softly rounded inner corners when the frame itself is rounded
        float inner = (style == 0 || rad <= 0) ? 0 : Math.min(rad * 0.5f, minD * 0.08f);
        if (inner > 0 && style != 4) {
            BitmapShader sh = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix sm = new Matrix();
            sm.setTranslate(l, t);
            sh.setLocalMatrix(sm);
            Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            ip.setShader(sh);
            c.drawRoundRect(img, inner, inner, ip);
        } else {
            c.drawBitmap(src, l, t, fp);
        }
        if (style == 3) {
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            lp.setStyle(Paint.Style.STROKE);
            lp.setColor(contrast);
            lp.setStrokeWidth(Math.max(2f, l * 0.12f));
            RectF lr = new RectF(img);
            lr.inset(-l * 0.5f, -l * 0.5f);
            c.drawRect(lr, lp);
        }
        if (style == 4) {
            Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
            hp.setColor(contrast);
            float hh = t * 0.32f, hw = hh * 1.3f, gap = hw * 0.9f;
            for (float x = gap / 2; x < ow - hw; x += hw + gap) {
                c.drawRoundRect(new RectF(x, t / 2f - hh / 2f, x + hw, t / 2f + hh / 2f), hh * 0.2f, hh * 0.2f, hp);
                c.drawRoundRect(new RectF(x, oh - b / 2f - hh / 2f, x + hw, oh - b / 2f + hh / 2f), hh * 0.2f, hh * 0.2f, hp);
            }
        }
        if (style == 5) {
            Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
            dp.setStyle(Paint.Style.STROKE);
            dp.setColor(color);
            float sw = Math.max(2f, Math.max(bw, minD * 0.02f) * 0.3f);
            dp.setStrokeWidth(sw);
            dp.setPathEffect(new DashPathEffect(new float[]{sw * 3, sw * 2}, 0));
            RectF dr = new RectF(img);
            float in = Math.max(bw, minD * 0.02f) / 2f + minD * 0.03f;
            dr.inset(in, in);
            c.drawRoundRect(dr, inner, inner, dp);
        }
        if (rad > 0) out = roundCorners(out, style == 0 ? rad : rad);
        return scaleToMax(out, MAX_SIDE + 512);
    }

    static Bitmap roundCorners(Bitmap src, float rad) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(out).drawRoundRect(new RectF(0, 0, src.getWidth(), src.getHeight()), rad, rad, p);
        return out;
    }
}
