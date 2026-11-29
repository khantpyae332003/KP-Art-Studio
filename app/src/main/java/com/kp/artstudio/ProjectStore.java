package com.kp.artstudio;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.os.Build;
import android.util.AtomicFile;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;

final class ProjectStore {
    static final int MAX_EDGE = 4096;
    private static final long MAX_ASSET_BYTES = 64L * 1024 * 1024;
    private static final long MAX_MANIFEST_BYTES = 8L * 1024 * 1024;
    private final File root;

    ProjectStore(File files) {
        root = new File(files, "projects");
    }

    File create() throws IOException {
        File directory = new File(root, UUID.randomUUID().toString());
        if (!directory.mkdirs()) throw new IOException("Project directory");
        return directory;
    }

    File find(String id) {
        return id != null && id.matches("[0-9a-f-]{36}") ? new File(root, id) : null;
    }

    File[] list() {
        File[] projects = root.listFiles(file -> new File(file, "scene.json").isFile()
                || new File(file, "scene.json.bak").isFile());
        if (projects == null) return new File[0];
        Arrays.sort(projects, Comparator.comparingLong(ProjectStore::modified).reversed());
        return projects;
    }

    private static long modified(File project) {
        return new File(project, "scene.json").lastModified();
    }

    Scene load(File directory) throws Exception {
        AtomicFile manifest = manifest(directory);
        try (InputStream input = manifest.openRead()) {
            byte[] buffer = new byte[8192];
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            int count;
            while ((count = input.read(buffer)) != -1) {
                if ((long) bytes.size() + count > MAX_MANIFEST_BYTES) {
                    throw new IOException("Manifest too large");
                }
                bytes.write(buffer, 0, count);
            }
            Scene scene = new Scene(new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8)));
            if (scene.data.optInt("schema") != 1 || scene.layers() == null
                    || scene.width() < 1 || scene.height() < 1
                    || scene.width() > MAX_EDGE || scene.height() > MAX_EDGE) {
                throw new IOException("Invalid project manifest");
            }
            return scene;
        }
    }

    void save(File directory, Scene scene) throws IOException {
        byte[] bytes = scene.data.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_MANIFEST_BYTES) throw new IOException("Manifest too large");
        AtomicFile manifest = manifest(directory);
        FileOutputStream out = manifest.startWrite();
        try {
            out.write(bytes);
            manifest.finishWrite(out);
        } catch (IOException | RuntimeException error) {
            manifest.failWrite(out);
            throw error;
        }
    }

    private static AtomicFile manifest(File directory) {
        return new AtomicFile(new File(directory, "scene.json"));
    }

    File importAsset(File directory, InputStream in) throws IOException {
        if (in == null) throw new IOException("Missing input");
        File asset = new File(directory, UUID.randomUUID() + ".image");
        try (FileOutputStream out = new FileOutputStream(asset)) {
            byte[] buffer = new byte[32768];
            long total = 0;
            int count;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > MAX_ASSET_BYTES) throw new IOException("Image file too large");
                out.write(buffer, 0, count);
            }
            out.getFD().sync();
            return asset;
        } catch (IOException | RuntimeException error) {
            asset.delete();
            throw error;
        }
    }

    static Bitmap decode(File image, int edge) throws IOException {
        return decode(image, edge, null);
    }

    static Bitmap decode(File image, int edge, int[] dimensions) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(image), (decoder, info, source) -> {
                int width = info.getSize().getWidth();
                int height = info.getSize().getHeight();
                if (dimensions != null) {
                    dimensions[0] = width;
                    dimensions[1] = height;
                }
                float scale = Math.min(1f, edge / (float) Math.max(width, height));
                decoder.setTargetSize(Math.max(1, Math.round(width * scale)),
                        Math.max(1, Math.round(height * scale)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(image.getPath(), options);
        if (options.outWidth < 1 || options.outHeight < 1) throw new IOException("Invalid image");
        if (dimensions != null) {
            dimensions[0] = options.outWidth;
            dimensions[1] = options.outHeight;
        }
        options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > edge) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        Bitmap bitmap = BitmapFactory.decodeFile(image.getPath(), options);
        if (bitmap == null) throw new IOException("Invalid image");
        return bitmap;
    }

    static File asset(File directory, String name) throws IOException {
        if (!name.matches("[0-9a-f-]{36}\\.image")) throw new IOException("Invalid asset ID");
        return new File(directory, name);
    }
}
