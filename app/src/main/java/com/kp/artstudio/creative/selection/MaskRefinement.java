package com.kp.artstudio.creative.selection;

/** Source-pixel coverage operations with bounded, linear-time separable morphology. */
public final class MaskRefinement {
    private MaskRefinement() {}

    private static int size(int w, int h) {
        if (w < 1 || h < 1 || w > 4096 || h > 4096)
            throw new IllegalArgumentException("Invalid dimensions");
        return w * h;
    }

    private static void check(byte[] mask, int n) {
        if (mask == null || mask.length != n) throw new IllegalArgumentException("Invalid mask");
    }

    /** Intersection uses minimum coverage. Inputs remain unchanged. */
    public static byte[] intersect(byte[] a, byte[] b, int w, int h) {
        int n = size(w, h);
        check(a, n); check(b, n);
        byte[] out = new byte[n];
        for (int i = 0; i < n; i++) out[i] = (byte) Math.min(a[i] & 255, b[i] & 255);
        return out;
    }

    /** Positive radius expands, negative contracts; square kernel, replicated edges. */
    public static byte[] offset(byte[] mask, int w, int h, int radius) {
        int n = size(w, h);
        check(mask, n);
        if (radius < -256 || radius > 256) throw new IllegalArgumentException("Invalid radius");
        if (radius == 0) return mask.clone();
        byte[] tmp = new byte[n], out = new byte[n];
        int[] deque = new int[Math.max(w, h)];
        int r = Math.abs(radius);
        pass(mask, tmp, w, h, r, radius > 0, true, deque);
        pass(tmp, out, w, h, r, radius > 0, false, deque);
        return out;
    }

    private static void pass(byte[] src, byte[] dst, int w, int h, int r,
                             boolean expand, boolean horizontal, int[] deque) {
        int lines = horizontal ? h : w, len = horizontal ? w : h, step = horizontal ? 1 : w;
        for (int line = 0; line < lines; line++) {
            int start = horizontal ? line * w : line;
            int first = 0, end = 0, next = 0;
            for (int i = 0; i < len; i++) {
                int left = Math.max(0, i - r), right = Math.min(len - 1, i + r);
                while (first < end && deque[first] < left) first++;
                while (next <= right) {
                    int v = src[start + next * step] & 255;
                    while (first < end) {
                        int tail = src[start + deque[end - 1] * step] & 255;
                        if (expand ? tail > v : tail < v) break;
                        end--;
                    }
                    deque[end++] = next++;
                }
                dst[start + i * step] = src[start + deque[first] * step];
            }
        }
    }
}
