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
        if (argb == null) return source;
        int[] pixels = new int[w * h];
        argb.getPixels(pixels, 0, w, 0, 0, w, h);
        ColorMath.applyExtendedPipeline(pixels, w, h, layer, matrixAlreadyApplied);
        argb.setPixels(pixels, 0, w, 0, 0, w, h);
        return argb;
    }

    public static int[][] computeHistogram(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return new int[4][256];
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        int[][] channels = ColorEngine.channelHistograms(pixels);
        int[][] histogram = new int[4][256];
        System.arraycopy(channels[0], 0, histogram[0], 0, 256);
        System.arraycopy(channels[1], 0, histogram[1], 0, 256);
        System.arraycopy(channels[2], 0, histogram[2], 0, 256);
        histogram[3] = ColorEngine.histogram(pixels);
        return histogram;
    }
}
