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
    private static final int PREVIEW_EDGE = 384;
    static final int MAX_LAYERS = 32;
    static final long MAX_ASSET_BYTES = 64L * 1024 * 1024;
    static final long MAX_MANIFEST_BYTES = 8L * 1024 * 1024;
    private final File root;

    ProjectStore(File files) {
        root = new File(files, "projects");
    }

    File create() throws IOException {
        File directory = new File(root, UUID.randomUUID().toString());
        if (!directory.mkdirs()) throw new IOException("Project directory");
        return directory;
    }

    File stage() throws IOException {
        File directory = new File(root, ".incoming-" + UUID.randomUUID());
        if (!directory.mkdirs()) throw new IOException("Bundle directory");
        return directory;
    }

    File publish(File stage) throws IOException {
        File directory = new File(root, UUID.randomUUID().toString());
        if (!stage.renameTo(directory)) throw new IOException("Could not publish project");
        return directory;
    }

    void discardStage(File stage) {
        try {
            deleteFiles(stage);
        } catch (IOException ignored) {
            // A hidden staging directory does not affect the visible project list.
        }
    }

    File duplicate(File project, Scene scene) throws IOException {
        File staged = stage();
        try {
            for (String name : ProjectBundle.validate(scene)) {
                File source = asset(project, name);
                File destination = asset(staged, name);
                java.nio.file.Files.copy(source.toPath(), destination.toPath());
            }
            save(staged, scene);
            return publish(staged);
        } finally {
            discardStage(staged);
        }
    }

    void trash(File project) throws IOException {
        File destination = new File(root, ".trash-" + project.getName());
        rename(project, destination);
    }

    File restore(File project) throws IOException {
        File destination = find(project.getName().substring(".trash-".length()));
        if (destination == null) throw new IOException("Invalid trash ID");
        rename(project, destination);
        return destination;
    }

    void deleteTrashed(File project) throws IOException {
        if (!project.getName().matches("[.]trash-[0-9a-f-]{36}")) throw new IOException("Invalid trash ID");
        // Hide the item before removing files so a partial deletion cannot be restored.
        File staged = new File(root, ".delete-" + UUID.randomUUID());
        rename(project, staged);
        deleteFiles(staged);
    }

    private static void rename(File source, File destination) throws IOException {
        if (destination.exists() || !source.renameTo(destination)) throw new IOException("Project move failed");
    }

    private static void deleteFiles(File directory) throws IOException {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (!file.delete()) throw new IOException("Could not remove project file");
        }
        if (!directory.delete()) throw new IOException("Could not remove project directory");
    }

    File find(String id) {
        return id != null && id.matches("[0-9a-f-]{36}") ? new File(root, id) : null;
    }

    File[] list(boolean trashed) {
        File[] projects = root.listFiles(file -> {
            String name = file.getName();
            boolean validId = trashed ? name.matches("[.]trash-[0-9a-f-]{36}") : name.matches("[0-9a-f-]{36}");
            return validId && (new File(file, "scene.json").isFile() || new File(file, "scene.json.bak").isFile());
        });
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
            ProjectBundle.validate(scene);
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

    static Bitmap preview(File image, int[] dimensions) throws IOException {
        Bitmap bitmap = decode(image, PREVIEW_EDGE, dimensions);
        if (bitmap.getConfig() == Bitmap.Config.ARGB_8888) return bitmap;
        Bitmap rgba;
        try {
            rgba = bitmap.copy(Bitmap.Config.ARGB_8888, false);
        } finally {
            bitmap.recycle();
        }
        if (rgba == null) throw new IOException("Could not convert preview");
        return rgba;
    }

    static Bitmap decode(File image, int edge) throws IOException {
        return decode(image, edge, null);
    }

    static Bitmap decode(File image, int edge, int[] dimensions) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(image), (decoder, info, source) -> {
                int width = info.getSize().getWidth();
                int height = info.getSize().getHeight();
                if ((long) width * height > 120_000_000) {
                    throw new IllegalArgumentException("Image exceeds pixel limit");
                }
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
        if (options.outWidth < 1 || options.outHeight < 1
                || (long) options.outWidth * options.outHeight > 120_000_000) {
            throw new IOException("Invalid image dimensions");
        }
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

    static boolean assetName(String name) {
        return name.matches("[0-9a-f-]{36}\\.image");
    }

    static File asset(File directory, String name) throws IOException {
        if (!assetName(name)) throw new IOException("Invalid asset ID");
        return new File(directory, name);
    }
}
