package com.kp.artstudio.creative.color;

/** Deterministic 8-bit RGB lookup tables; no bitmap allocations or alpha changes. */
public final class ToneMapping {
    private ToneMapping() {}

    public static int[] identity() {
        int[] lut = new int[256];
        for (int i = 0; i < lut.length; i++) lut[i] = i;
        return lut;
    }

    /** Pairs (input, output), strictly increasing input, including 0 and 255. */
    public static int[] curve(int... points) {
        if (points == null || points.length < 4 || points.length > 64
                || points.length % 2 != 0 || points[0] != 0 || points[points.length - 2] != 255)
            throw new IllegalArgumentException("Invalid curve endpoints");
        for (int i = 0; i < points.length; i += 2) {
            if (points[i] < 0 || points[i] > 255 || points[i + 1] < 0 || points[i + 1] > 255
                    || (i > 0 && points[i] <= points[i - 2]))
                throw new IllegalArgumentException("Invalid curve point");
        }
        int[] lut = new int[256];
        for (int i = 0; i + 3 < points.length; i += 2) {
            int x0 = points[i], y0 = points[i + 1], x1 = points[i + 2], y1 = points[i + 3];
            for (int x = x0; x <= x1; x++)
                lut[x] = (int) Math.round(y0 + (y1 - y0) * (x - x0) / (double) (x1 - x0));
        }
        return lut;
    }

    /** Input black/white, midtone gamma, and output black/white. */
    public static int[] levels(int black, int white, double gamma, int outBlack, int outWhite) {
        if (black < 0 || white > 255 || black >= white || !Double.isFinite(gamma)
                || gamma < .25 || gamma > 4 || outBlack < 0 || outWhite > 255 || outBlack > outWhite)
            throw new IllegalArgumentException("Invalid levels");
        int[] lut = new int[256];
        for (int i = 0; i < 256; i++) {
            double t = Math.max(0, Math.min(1, (i - black) / (double) (white - black)));
            lut[i] = (int) Math.round(outBlack + (outWhite - outBlack) * Math.pow(t, 1 / gamma));
        }
        return lut;
    }

    /** Apply master then channel LUTs to exactly count pixels; fully transparent values are untouched. */
    public static void apply(int[] pixels, int count, int[] master, int[] red, int[] green, int[] blue) {
        if (pixels == null || count < 0 || count > pixels.length) throw new IllegalArgumentException("Invalid pixels");
        validate(master); validate(red); validate(green); validate(blue);
        for (int i = 0; i < count; i++) {
            int p = pixels[i];
            if ((p >>> 24) == 0) continue;
            pixels[i] = (p & 0xff000000) | (red[master[(p >>> 16) & 255]] << 16)
                    | (green[master[(p >>> 8) & 255]] << 8) | blue[master[p & 255]];
        }
    }

    private static void validate(int[] lut) {
        if (lut == null || lut.length != 256) throw new IllegalArgumentException("Invalid LUT");
        for (int value : lut) if (value < 0 || value > 255) throw new IllegalArgumentException("Invalid LUT value");
    }
}
