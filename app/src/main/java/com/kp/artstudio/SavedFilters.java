package com.kp.artstudio;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class SavedFilters {
    private static final String KEY = "saved_filter_presets";
    private static final int MAX_PRESETS = 24;

    static boolean empty(JSONObject layer) {
        JSONArray list = layer.optJSONArray("filterStack");
        return layer.optString("filter").isEmpty() && (list == null || list.length() == 0);
    }

    static boolean save(SharedPreferences preferences, String name, JSONObject layer) {
        JSONObject catalog = read(preferences);
        if (name.isEmpty() || name.length() > 60 || catalog.has(name) || catalog.length() >= MAX_PRESETS || empty(layer)) {
            return false;
        }
        JSONObject preset = new JSONObject();
        apply(preset, layer);
        Scene.put(catalog, name, preset);
        preferences.edit().putString(KEY, catalog.toString()).apply();
        return true;
    }

    static List<String> names(SharedPreferences preferences) {
        ArrayList<String> result = new ArrayList<>();
        read(preferences).keys().forEachRemaining(result::add);
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    static JSONObject get(SharedPreferences preferences, String name) {
        return read(preferences).optJSONObject(name);
    }

    static void remove(SharedPreferences preferences, String name) {
        JSONObject catalog = read(preferences);
        catalog.remove(name);
        preferences.edit().putString(KEY, catalog.toString()).apply();
    }

    static void apply(JSONObject target, JSONObject preset) {
        for (String property : new String[]{"filter", "filterStack", "filterIntensity"}) {
            Object value = preset.opt(property);
            if (value == null) {
                target.remove(property);
            } else if (value instanceof JSONArray) {
                try {
                    Scene.put(target, property, new JSONArray(value.toString()));
                } catch (JSONException error) {
                    throw new IllegalStateException(error);
                }
            } else {
                Scene.put(target, property, value);
            }
        }
    }

    private static JSONObject read(SharedPreferences preferences) {
        try {
            return new JSONObject(preferences.getString(KEY, "{}"));
        } catch (JSONException badData) {
            return new JSONObject();
        }
    }

    private SavedFilters() {}
}
