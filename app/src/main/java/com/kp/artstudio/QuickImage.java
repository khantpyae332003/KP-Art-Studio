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
        encode(source, output, mime, edge, quality, OfflineImage.NONE, () -> false);
    }

    static void encode(File source, File output, String mime, int edge, int quality,
                       int operation, java.util.function.BooleanSupplier cancel) throws IOException {
        if (operation != OfflineImage.NONE && edge > OfflineImage.MAX_EDGE)
            throw new IOException("Offline processing supports up to 2048 pixels");
        if (edge < 1 || edge > ProjectStore.MAX_EDGE || quality < 1 || quality > 100) {
            throw new IOException("Invalid batch settings");
        }
        int[] dimensions = new int[2];
        Bitmap decoded = ProjectStore.decode(source, edge, dimensions);
        Bitmap result = decoded, processed = decoded;
        try {
            if (operation != OfflineImage.NONE)
                processed = OfflineImage.process(decoded, operation, edge, cancel);
            if (cancel.getAsBoolean()) throw new IOException("Canceled");
            float scale = Math.min(1, edge / (float) Math.max(dimensions[0], dimensions[1]));
            int width = Math.max(1, Math.round(dimensions[0] * scale));
            int height = Math.max(1, Math.round(dimensions[1] * scale));
            if (operation == OfflineImage.UPSCALE) {
                width = processed.getWidth(); height = processed.getHeight();
            }
            result = processed;
            boolean jpeg = "image/jpeg".equals(mime);
            if (jpeg || processed.getWidth() != width || processed.getHeight() != height) {
                result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(result);
                if (jpeg) canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(processed, null, new Rect(0, 0, width, height),
                        new Paint(Paint.FILTER_BITMAP_FLAG));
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
            if (result != decoded && result != processed) result.recycle();
            if (processed != decoded) processed.recycle();
            decoded.recycle();
        }
    }

    private QuickImage() {}
}
