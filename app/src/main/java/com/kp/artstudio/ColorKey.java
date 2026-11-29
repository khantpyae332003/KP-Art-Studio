package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Color;

final class ColorKey {
    static Bitmap mask(Bitmap source, int key, int tolerance) {
        int width = source.getWidth(), height = source.getHeight();
        int red = Color.red(key), green = Color.green(key), blue = Color.blue(key);
        int[] row = new int[width];
        Bitmap mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < height; y++) {
            source.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width; x++) {
                int dr = Color.red(row[x]) - red, dg = Color.green(row[x]) - green, db = Color.blue(row[x]) - blue;
                double distance = Math.sqrt(dr * dr + dg * dg + db * db);
                double coverage = Math.max(0, Math.min(1, (distance - tolerance) / Math.max(8, tolerance / 3)));
                row[x] = Color.argb((int) Math.round(coverage * 255), 255, 255, 255);
            }
            mask.setPixels(row, 0, width, 0, y, width, 1);
        }
        return mask;
    }

    private ColorKey() {}
}
