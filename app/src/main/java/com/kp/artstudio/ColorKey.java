package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.kp.artstudio.creative.mask.MaskEngine;

final class ColorKey {
    static Bitmap mask(Bitmap source, int key, int tolerance) {
        int width = source.getWidth(), height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        int[] alpha = new int[pixels.length];
        MaskEngine.colorKey(pixels, alpha, width, height, key, tolerance);
        Bitmap mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        int red = Color.red(key), green = Color.green(key), blue = Color.blue(key);
        for (int i = 0; i < alpha.length; i++) {
            if (alpha[i] == 255) {
                alpha[i] = 0;
            } else {
                int c = pixels[i];
                int dr = Color.red(c) - red, dg = Color.green(c) - green, db = Color.blue(c) - blue;
                double distance = Math.sqrt(dr * dr + dg * dg + db * db);
                double coverage = Math.max(0, Math.min(1,
                        (distance - tolerance) / Math.max(8, tolerance / 3)));
                alpha[i] = (int) Math.round(coverage * 255);
            }
            alpha[i] = (alpha[i] << 24) | 0x00ffffff;
        }
        mask.setPixels(alpha, 0, width, 0, 0, width, height);
        return mask;
    }

    private ColorKey() {}
}
