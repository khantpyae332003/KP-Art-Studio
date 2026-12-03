package com.kp.artstudio;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Decoding (capped at 2048 px), saving to a document, saving to the gallery for sharing, temp files. */
final class ImageIO {
    private ImageIO() {}

    static Bitmap decode(Context ctx, Uri uri, int maxSide) throws Exception {
        ContentResolver cr = ctx.getContentResolver();
        Bitmap decoded;
        if (Build.VERSION.SDK_INT >= 28) {
            decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(cr, uri), (decoder, info, src) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float f = Math.min(1f, maxSide / (float) Math.max(w, h));
                decoder.setTargetSize(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        } else {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = cr.openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > maxSide * 2) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            try (InputStream in = cr.openInputStream(uri)) { decoded = BitmapFactory.decodeStream(in, null, o); }
            if (decoded == null) throw new Exception("decode failed");
            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try (InputStream in = cr.openInputStream(uri)) {
                if (in != null) orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Exception ignored) { }
            Matrix m = new Matrix();
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) m.postRotate(270);
            if (!m.isIdentity()) decoded = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
            decoded = Filters.scaleToMax(decoded, maxSide);
        }
        if (decoded == null) throw new Exception("decode failed");
        if (decoded.getConfig() != Bitmap.Config.ARGB_8888) decoded = decoded.copy(Bitmap.Config.ARGB_8888, false);
        return decoded;
    }

    static boolean write(Context ctx, Uri uri, Bitmap image, boolean png, int quality) {
        try (OutputStream out = ctx.getContentResolver().openOutputStream(uri)) {
            return out != null && image.compress(png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, quality, out);
        } catch (Exception e) {
            return false;
        }
    }

    /** Saves into Pictures/KP Art Studio and returns a content:// Uri that other apps can read. */
    @SuppressWarnings("deprecation")
    static Uri saveToGallery(Context ctx, Bitmap image, boolean png, int quality) {
        String name = "KP-Art-" + System.currentTimeMillis() + (png ? ".png" : ".jpg");
        ContentResolver cr = ctx.getContentResolver();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, png ? "image/png" : "image/jpeg");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KP Art Studio");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
            if (uri == null) return null;
            if (!write(ctx, uri, image, png, quality)) {
                cr.delete(uri, null, null);
                return null;
            }
            v.clear();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            return uri;
        }
        String url = MediaStore.Images.Media.insertImage(cr, image, name, "KP Art Studio");
        return url == null ? null : Uri.parse(url);
    }

    static File saveTemp(Context ctx, Bitmap image, String name) throws Exception {
        File f = new File(ctx.getCacheDir(), name);
        try (FileOutputStream out = new FileOutputStream(f)) {
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new Exception("write failed");
        }
        return f;
    }
}
