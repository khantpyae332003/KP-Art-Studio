package com.kp.artstudio;

import android.graphics.RectF;

import org.json.JSONObject;

final class StudioLayout {
    static final int COLLAGE_SIZE = 1440;
    static final int MAX_PHOTOS = 9;
    static final int MIN_PHOTOS = 2;

    static RectF cell(int index, int count, boolean strip) {
        int columns = strip ? 1 : (int) Math.ceil(Math.sqrt(count));
        int rows = (count + columns - 1) / columns;
        int row = index / columns;
        int column = index % columns;
        int perRow = Math.min(columns, count - row * columns);
        float gap = 24;
        float width = (COLLAGE_SIZE - gap * (perRow + 1)) / perRow;
        float height = (COLLAGE_SIZE - gap * (rows + 1)) / rows;
        float x = gap + column * (width + gap);
        float y = gap + row * (height + gap);
        return new RectF(x, y, x + width, y + height);
    }

    static JSONObject shape(String name, String kind, float x, float y, float w, float h, int color) {
        JSONObject layer = Scene.layer("shape", name, x, y, w, h);
        Scene.put(layer, "shape", kind);
        Scene.put(layer, "color", color);
        return layer;
    }

    static Scene template(String name, String heading, String body, boolean story) {
        int width = 1080;
        int height = story ? 1920 : 1080;
        Scene scene = Scene.create(name, width, height);
        JSONObject background = shape(name, "rectangle", 0, 0, width, height, 0xff152938);
        Scene.put(background, "locked", true);
        scene.layers().put(background);
        scene.layers().put(shape(name, "rounded", 100, height * .15f, 880, height * .55f, 0xff255958));
        scene.layers().put(shape(name, "star", 130, height * .19f, 80, 80, 0xff64e6ca));
        scene.layers().put(text(heading, 170, height * .33f, 740, height * .28f, 95));
        scene.layers().put(text(body, 160, height * .78f, 760, height * .18f, 44));
        return scene;
    }

    private static JSONObject text(String value, float x, float y, float width, float height, int size) {
        JSONObject layer = Scene.layer("text", value, x, y, width, height);
        Scene.put(layer, "text", value);
        Scene.put(layer, "fontSize", size);
        return layer;
    }

    private StudioLayout() {}
}
