package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.IOException;

/** Bounded composition preview, not a compressed-file quality simulation. */
final class ExportPreview {
    static final int MAX_SIDE = 320;
    private ExportPreview() {}

    static int[] dimensions(int width, int height) {
        if (width < 1 || height < 1 || width > ProjectStore.MAX_EDGE || height > ProjectStore.MAX_EDGE) {
            throw new IllegalArgumentException("Invalid output dimensions");
        }
        double scale = Math.min(1.0, MAX_SIDE / (double) Math.max(width, height));
        return new int[]{Math.max(1, (int) Math.round(width * scale)),
                Math.max(1, (int) Math.round(height * scale))};
    }

    static Bitmap render(File folder, Scene scene, boolean opaque, int width, int height) throws IOException {
        int[] size = dimensions(width, height);
        return SceneRenderer.render(folder, scene, opaque, size[0], size[1]);
    }

    static final class Checkerboard extends Drawable {
        private final Paint paint = new Paint();
        private final int tile;
        Checkerboard(int tile) { this.tile = Math.max(1, tile); }
        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            canvas.save();
            canvas.clipRect(bounds);
            for (int y = bounds.top; y < bounds.bottom; y += tile) {
                for (int x = bounds.left; x < bounds.right; x += tile) {
                    paint.setColor(((x - bounds.left) / tile + (y - bounds.top) / tile) % 2 == 0
                            ? 0xff3c3e48 : 0xff555864);
                    canvas.drawRect(x, y, x + tile, y + tile, paint);
                }
            }
            canvas.restore();
        }
        @Override public void setAlpha(int alpha) { /* Background is opaque. */ }
        @Override public void setColorFilter(ColorFilter filter) { /* Fixed neutral colors. */ }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
