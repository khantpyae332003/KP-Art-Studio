package com.kp.artstudio;

import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

/** Local user preference; never part of editable scene data or undo history. */
final class FilterFavorites {
    private static final String KEY = "ui_filter_favorites_v1";
    private final SharedPreferences preferences;

    FilterFavorites(SharedPreferences preferences) { this.preferences = preferences; }

    private Set<String> read() {
        return new HashSet<>(preferences.getStringSet(KEY, java.util.Collections.emptySet()));
    }

    boolean contains(String id) { return read().contains(id); }

    void toggle(String id) {
        Set<String> next = read();
        if (!next.remove(id)) next.add(id);
        preferences.edit().putStringSet(KEY, next).apply();
    }
}
