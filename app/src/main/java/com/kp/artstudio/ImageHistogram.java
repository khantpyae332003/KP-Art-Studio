package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Color;

final class ImageHistogram {
    static final int BINS = 64;

    static int[] luminance(Bitmap bitmap) {
        int[] histogram = new int[BINS];
        int[] row = new int[bitmap.getWidth()];
        for (int y = 0; y < bitmap.getHeight(); y++) {
            bitmap.getPixels(row, 0, row.length, 0, y, row.length, 1);
            for (int pixel : row) {
                if (Color.alpha(pixel) == 0) continue;
                int intensity = (54 * Color.red(pixel) + 183 * Color.green(pixel)
                        + 19 * Color.blue(pixel)) / 256;
                histogram[intensity / 4]++;
            }
        }
        return histogram;
    }

    private ImageHistogram() {}
}
