package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

final class QuickImage {
    static void encode(File source, File output, String mime, int edge, int quality) throws IOException {
        encode(source, output, mime, edge, quality, "");
    }

    static void encode(File source, File output, String mime, int edge, int quality, String filter) throws IOException {
        if (edge < 1 || edge > ProjectStore.MAX_EDGE || quality < 1 || quality > 100) {
            throw new IOException("Invalid batch settings");
        }
        int[] dimensions = new int[2];
        Bitmap decoded = ProjectStore.decode(source, edge, dimensions);
        Bitmap result = decoded;
        try {
            float scale = Math.min(1, edge / (float) Math.max(dimensions[0], dimensions[1]));
            int width = Math.max(1, Math.round(dimensions[0] * scale));
            int height = Math.max(1, Math.round(dimensions[1] * scale));
            boolean jpeg = "image/jpeg".equals(mime);
            if (jpeg || !filter.isEmpty() || decoded.getWidth() != width || decoded.getHeight() != height) {
                result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(result);
                if (jpeg) canvas.drawColor(Color.WHITE);
                Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
                if (!filter.isEmpty()) paint.setColorFilter(
                        new android.graphics.ColorMatrixColorFilter(SceneRenderer.preset(filter)));
                canvas.drawBitmap(decoded, null, new Rect(0, 0, width, height), paint);
            }
            Bitmap.CompressFormat format;
            if (jpeg) format = Bitmap.CompressFormat.JPEG;
            else if ("image/png".equals(mime)) format = Bitmap.CompressFormat.PNG;
            else if ("image/webp".equals(mime)) format = Build.VERSION.SDK_INT >= 30
                    ? (quality == 100 ? Bitmap.CompressFormat.WEBP_LOSSLESS : Bitmap.CompressFormat.WEBP_LOSSY)
                    : Bitmap.CompressFormat.WEBP;
            else throw new IOException("Unsupported image format");
            try (FileOutputStream encoded = new FileOutputStream(output)) {
                if (!result.compress(format, quality, encoded)) throw new IOException("Image encoding failed");
            }
        } finally {
            if (result != decoded) result.recycle();
            decoded.recycle();
        }
    }

    private QuickImage() {}
}
