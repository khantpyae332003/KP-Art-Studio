package com.kp.artstudio;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class Scene {
    final JSONObject data;

    Scene(JSONObject data) {
        this.data = data;
    }

    static Scene create(String title, int width, int height) {
        JSONObject data = new JSONObject();
        put(data, "schema", 1);
        put(data, "title", title);
        put(data, "width", width);
        put(data, "height", height);
        put(data, "layers", new JSONArray());
        return new Scene(data);
    }

    Scene copy() {
        return parse(data.toString());
    }

    static Scene parse(String snapshot) {
        try {
            return new Scene(new JSONObject(snapshot));
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
    }

    int width() { return data.optInt("width"); }
    int height() { return data.optInt("height"); }
    JSONArray layers() { return data.optJSONArray("layers"); }
    JSONObject layer(int index) { return layers().optJSONObject(index); }

    Scene withFlattenedImage(String asset, String title) {
        Scene flattened = copy();
        JSONArray layers = new JSONArray();
        JSONObject image = layer("image", title, 0, 0, width(), height());
        put(image, "asset", asset);
        layers.put(image);
        put(flattened.data, "layers", layers);
        return flattened;
    }

    static void put(JSONObject target, String key, Object value) {
        try {
            target.put(key, value);
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }
    }

    static JSONObject layer(String type, String title, float x, float y, float width, float height) {
        JSONObject layer = new JSONObject();
        put(layer, "id", java.util.UUID.randomUUID().toString());
        put(layer, "type", type);
        put(layer, "title", title);
        put(layer, "x", (double) x);
        put(layer, "y", (double) y);
        put(layer, "w", (double) width);
        put(layer, "h", (double) height);
        return layer;
    }

    static float value(JSONObject layer, String key, float fallback) {
        return (float) layer.optDouble(key, fallback);
    }
}
