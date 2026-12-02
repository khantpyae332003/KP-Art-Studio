package com.kp.artstudio;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.ZipOutputStream;

final class ProjectBundle {
    private static final String MANIFEST = "scene.json";
    private static final long MAX_TOTAL_BYTES = 256L * 1024 * 1024;

    static void write(File directory, Scene scene, OutputStream destination) throws IOException {
        Set<String> assets = validate(scene);
        byte[] manifest = scene.data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        long total = manifest.length;
        for (String asset : assets) {
            File source = ProjectStore.asset(directory, asset);
            if (!source.isFile() || source.length() > ProjectStore.MAX_ASSET_BYTES) {
                throw new IOException("Missing or oversized asset");
            }
            total += source.length();
        }
        if (manifest.length > ProjectStore.MAX_MANIFEST_BYTES || total > MAX_TOTAL_BYTES) {
            throw new IOException("Project exceeds bundle size");
        }
        try (ZipOutputStream zip = new ZipOutputStream(destination)) {
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(manifest);
            zip.closeEntry();
            for (String asset : assets) {
                zip.putNextEntry(new ZipEntry(asset));
                try (InputStream source = new FileInputStream(ProjectStore.asset(directory, asset))) {
                    copy(source, zip, ProjectStore.MAX_ASSET_BYTES);
                }
                zip.closeEntry();
            }
        }
    }

    static File read(ProjectStore store, InputStream input) throws Exception {
        if (input == null) throw new IOException("Missing bundle input");
        File stage = store.stage();
        // Require a central directory, and bound both compressed and extracted data.
        File archive = new File(stage, ".bundle-input.zip");
        try {
            try (InputStream source = input; FileOutputStream output = new FileOutputStream(archive)) {
                copy(source, output, MAX_TOTAL_BYTES + 4L * 1024 * 1024, store, stage);
                output.getFD().sync();
            }
            Set<String> entries = new HashSet<>();
            long total = 0;
            try (ZipFile zip = new ZipFile(archive)) {
                java.util.Enumeration<? extends ZipEntry> items = zip.entries();
                while (items.hasMoreElements()) {
                    ZipEntry entry = items.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || !entries.add(name)
                            || entries.size() > ProjectStore.MAX_LAYERS * 2 + 1) {
                        throw new IOException("Invalid ZIP entry");
                    }
                    boolean manifest = MANIFEST.equals(name);
                    File file = manifest ? new File(stage, MANIFEST) : ProjectStore.asset(stage, name);
                    long limit = Math.min(manifest ? ProjectStore.MAX_MANIFEST_BYTES
                            : ProjectStore.MAX_ASSET_BYTES, MAX_TOTAL_BYTES - total);
                    if (entry.getSize() < 0 || entry.getSize() > limit || entry.getCrc() < 0) {
                        throw new IOException("Invalid ZIP entry bounds");
                    }
                    CRC32 crc = new CRC32();
                    long count;
                    try (CheckedInputStream source = new CheckedInputStream(zip.getInputStream(entry), crc);
                         FileOutputStream output = new FileOutputStream(file)) {
                        count = copy(source, output, limit, store, stage);
                        output.getFD().sync();
                    }
                    if (count != entry.getSize() || crc.getValue() != entry.getCrc()) {
                        throw new IOException("ZIP entry integrity mismatch");
                    }
                    total += count;
                }
            }
            if (!entries.remove(MANIFEST)) throw new IOException("Missing manifest");
            Scene scene = store.load(stage);
            if (!entries.equals(validate(scene))) throw new IOException("Asset list mismatch");
            for (String asset : entries) {
                ProjectStore.decode(ProjectStore.asset(stage, asset), 64).recycle();
            }
            // Delete only the temporary import copy; never publish it as project data.
            java.nio.file.Files.delete(archive.toPath());
            return store.publish(stage);
        } finally {
            store.discardStage(stage);
        }
    }

    private static long copy(InputStream source, OutputStream destination, long limit) throws IOException {
        return copy(source, destination, limit, null, null);
    }

    private static long copy(InputStream source, OutputStream destination, long limit,
                             ProjectStore store, File directory) throws IOException {
        byte[] buffer = new byte[32768];
        long bytes = 0;
        int count;
        while ((count = source.read(buffer)) != -1) {
            bytes += count;
            if (bytes > limit) throw new IOException("Project exceeds bundle size");
            if (store != null) store.requireSpace(directory, count);
            destination.write(buffer, 0, count);
        }
        return bytes;
    }

    static Set<String> validate(Scene scene) throws IOException {
        if (scene.data.optInt("schema") != 1 || scene.layers() == null
                || scene.layers().length() > ProjectStore.MAX_LAYERS
                || scene.width() < 1 || scene.height() < 1
                || scene.width() > ProjectStore.MAX_EDGE || scene.height() > ProjectStore.MAX_EDGE
                || scene.data.optString("title").length() > 500) {
            throw new IOException("Invalid project manifest");
        }
        Set<String> assets = new HashSet<>();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < scene.layers().length(); i++) {
            JSONObject layer = scene.layer(i);
            if (layer == null || !layer.optString("id").matches("[0-9a-f-]{36}")
                    || !ids.add(layer.optString("id")) || layer.optString("title").length() > 500) {
                throw new IOException("Invalid layer");
            }
            number(layer, "x", 0, -100000, 100000);
            number(layer, "y", 0, -100000, 100000);
            number(layer, "w", 1, .01, 8192);
            number(layer, "h", 1, .01, 8192);
            number(layer, "opacity", 1, 0, 1);
            number(layer, "angle", 0, -360, 360);
            switch (layer.optString("type")) {
                case "image":
                    String asset = layer.optString("asset");
                    if (!ProjectStore.assetName(asset)) throw new IOException("Invalid image asset");
                    assets.add(asset);
                    if (layer.has("personMask")) {
                        String key = layer.optString("personMask");
                        if (!ProjectStore.assetName(key)) throw new IOException("Invalid foreground mask");
                        assets.add(key);
                    }
                    PhotoMask.validate(layer.optJSONArray("mask"));
                    number(layer, "brightness", 0, -100, 100);
                    number(layer, "contrast", 1, 0, 2);
                    number(layer, "saturation", 1, 0, 2);
                    number(layer, "exposure", 0, -2, 2);
                    number(layer, "perspective", 0, -.4, .4);
                    number(layer, "skewX", 0, -.4, .4);
                    number(layer, "temperature", 0, -60, 60);
                    number(layer, "tint", 0, -60, 60);
                    number(layer, "fade", 0, 0, .75);
                    number(layer, "filterIntensity", 1, 0, 1);
                    for (com.kp.artstudio.creative.color.ColorAdjustmentSpec spec :
                            com.kp.artstudio.creative.color.ColorAdjustmentSpec.all().values()) {
                        if (!spec.legacy) number(layer, spec.key, spec.neutralValue(),
                                spec.min / (double) spec.divisor, spec.max / (double) spec.divisor);
                    }
                    number(layer, "frameZoom", 1, 1, 3);
                    number(layer, "frameX", 0, -1, 1);
                    number(layer, "frameY", 0, -1, 1);
                    number(layer, "frameRound", 0, 0, .5);
                    String blend = layer.optString("blend", "normal");
                    if (!LayerBlend.supports(blend)) throw new IOException("Unsupported blend mode");
                    break;
                case "text":
                    if (layer.optString("text").length() > 500) throw new IOException("Text too long");
                    number(layer, "fontSize", 32, 1, 8192);
                    number(layer, "fontStyle", 0, 0, 3);
                    number(layer, "lineSpacing", 1, .75, 2);
                    number(layer, "letterSpacing", 0, -.1, .5);
                    number(layer, "textStrokeWidth", 0, 0, 48);
                    if (layer.optString("fontFamily").length() > 32) throw new IOException("Invalid font family");
                    break;
                case "shape":
                    if (!Shapes.supports(layer.optString("shape"))) throw new IOException("Invalid shape");
                    break;
                case "stroke":
                    JSONArray points = layer.optJSONArray("points");
                    if (points == null || points.length() < 2 || points.length() > 4096
                            || points.length() % 2 != 0) throw new IOException("Invalid stroke");
                    for (int j = 0; j < points.length(); j++) {
                        double point = points.optDouble(j);
                        if (!Double.isFinite(point) || Math.abs(point) > 10000) {
                            throw new IOException("Invalid stroke point");
                        }
                    }
                    number(layer, "strokeWidth", 8, 1, 8192);
                    break;
                default:
                    throw new IOException("Unknown layer type");
            }
        }
        return assets;
    }

    private static void number(JSONObject object, String key, double fallback, double min, double max)
            throws IOException {
        double value = object.has(key) ? object.optDouble(key) : fallback;
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IOException("Invalid layer parameter");
        }
    }
}
