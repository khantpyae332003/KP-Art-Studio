package com.kp.artstudio.creative.color;

import android.graphics.Bitmap;
import android.graphics.ColorMatrix;

import org.json.JSONObject;

/**
 * Android Bitmap bridge for ColorMath. Never mutates the source Bitmap.
 */
public final class AndroidColorPipeline {
    private AndroidColorPipeline() {}

    public static ColorMatrix buildColorMatrix(JSONObject layer) {
        return new ColorMatrix(ColorMath.buildColorMatrix20(layer));
    }

    /**
     * Returns a newly allocated processed Bitmap when extended adjustments or spatial effects are active,
     * or returns the original Bitmap untouched when only ColorMatrix adjustments are needed.
     */
    public static Bitmap processExtended(Bitmap source, JSONObject layer, boolean matrixAlreadyApplied) {
        if (source == null || source.isRecycled() || !ColorMath.needsPixelPipeline(layer)) {
            return source;
        }
        int w = source.getWidth();
        int h = source.getHeight();
        if (w <= 0 || h <= 0) return source;
        Bitmap argb = source.copy(Bitmap.Config.ARGB_8888, true);
        if (argb == null) throw new IllegalStateException("Unable to allocate adjusted image");
        try {
            int[] pixels = new int[Math.multiplyExact(w, h)];
            argb.getPixels(pixels, 0, w, 0, 0, w, h);
            ColorMath.applyExtendedPipeline(pixels, w, h, layer, matrixAlreadyApplied);
            argb.setPixels(pixels, 0, w, 0, 0, w, h);
            return argb;
        } catch (RuntimeException | OutOfMemoryError error) {
            argb.recycle();
            throw error;
        }
    }

    public static int[][] computeHistogram(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return new int[4][256];
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[][] histogram = new int[4][256];
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1);
            ColorEngine.accumulateHistogram(row, histogram);
        }
        return histogram;
    }
}
