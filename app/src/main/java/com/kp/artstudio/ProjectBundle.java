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
import java.util.zip.ZipInputStream;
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
        File stage = store.stage();
        try (ZipInputStream zip = new ZipInputStream(input)) {
            Set<String> entries = new HashSet<>();
            long total = 0;
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String name = entry.getName();
                if (entry.isDirectory() || !entries.add(name)
                        || entries.size() > ProjectStore.MAX_LAYERS * 2 + 1) {
                    throw new IOException("Invalid ZIP entry");
                }
                boolean manifest = MANIFEST.equals(name);
                File file = manifest ? new File(stage, MANIFEST) : ProjectStore.asset(stage, name);
                long limit = manifest ? ProjectStore.MAX_MANIFEST_BYTES : ProjectStore.MAX_ASSET_BYTES;
                try (FileOutputStream output = new FileOutputStream(file)) {
                    total += copy(zip, output, Math.min(limit, MAX_TOTAL_BYTES - total));
                    output.getFD().sync();
                }
                zip.closeEntry();
            }
            if (!entries.remove(MANIFEST)) throw new IOException("Missing manifest");
            Scene scene = store.load(stage);
            if (!entries.equals(validate(scene))) throw new IOException("Asset list mismatch");
            for (String asset : entries) {
                ProjectStore.decode(ProjectStore.asset(stage, asset), 64).recycle();
            }
            return store.publish(stage);
        } finally {
            store.discardStage(stage);
        }
    }

    private static long copy(InputStream source, OutputStream destination, long limit) throws IOException {
        byte[] buffer = new byte[32768];
        long bytes = 0;
        int count;
        while ((count = source.read(buffer)) != -1) {
            bytes += count;
            if (bytes > limit) throw new IOException("Project exceeds bundle size");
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
                    number(layer, "hue", 0, -180, 180);
                    number(layer, "blackPoint", 0, 0, 120);
                    number(layer, "whitePoint", 255, 135, 255);
                    number(layer, "vignette", 0, 0, 1);
                    number(layer, "filterIntensity", 1, 0, 1);
                    if (layer.has("filterStack")) {
                        JSONArray stack = layer.optJSONArray("filterStack");
                        if (stack == null || stack.length() > 8) throw new IOException("Invalid filter stack");
                        for (int filterIndex = 0; filterIndex < stack.length(); filterIndex++) {
                            if (!stack.optString(filterIndex).matches("mono|vivid|warm|invert|cool|film|sepia|natural|cinematic|retro|pastel|noir")) {
                                throw new IOException("Unsupported stacked filter");
                            }
                        }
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
                    number(layer, "textOutline", 0, 0, 32);
                    number(layer, "textShadow", 3, 0, 32);
                    if (layer.optString("fontFamily").length() > 32) throw new IOException("Invalid font family");
                    break;
                case "shape":
                    number(layer, "shapeStroke", 0, 0, 64);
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
