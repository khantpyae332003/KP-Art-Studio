package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class PdfTools {
    static final int MAX_IMAGES = 8;

    static void write(List<File> inputs, File output) throws IOException {
        if (inputs.isEmpty() || inputs.size() > MAX_IMAGES) throw new IOException("Invalid page count");
        List<Bitmap> images = new ArrayList<>();
        PdfDocument pdf = new PdfDocument();
        try {
            for (File input : inputs) {
                Bitmap bitmap = ProjectStore.decode(input, 1024);
                images.add(bitmap);
                PdfDocument.Page page = pdf.startPage(new PdfDocument.PageInfo.Builder(
                        bitmap.getWidth(), bitmap.getHeight(), images.size()).create());
                try {
                    page.getCanvas().drawColor(Color.WHITE);
                    page.getCanvas().drawBitmap(bitmap, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
                } finally {
                    pdf.finishPage(page);
                }
            }
            try (FileOutputStream stream = new FileOutputStream(output)) {
                pdf.writeTo(stream);
            }
        } finally {
            pdf.close();
            for (Bitmap bitmap : images) bitmap.recycle();
        }
    }

    static void renderPage(File input, int pageNumber, File output) throws IOException {
        try (ParcelFileDescriptor handle = ParcelFileDescriptor.open(input, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(handle)) {
            if (pageNumber < 1 || pageNumber > renderer.getPageCount()) throw new IOException("Invalid page number");
            try (PdfRenderer.Page page = renderer.openPage(pageNumber - 1)) {
                float scale = Math.min(2f, 2048f / Math.max(page.getWidth(), page.getHeight()));
                Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(page.getWidth() * scale)),
                        Math.max(1, Math.round(page.getHeight() * scale)), Bitmap.Config.ARGB_8888);
                try (FileOutputStream stream = new FileOutputStream(output)) {
                    bitmap.eraseColor(Color.WHITE);
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw new IOException("PNG failed");
                } finally {
                    bitmap.recycle();
                }
            }
        }
    }

    private PdfTools() {}
}
