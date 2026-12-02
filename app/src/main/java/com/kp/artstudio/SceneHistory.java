package com.kp.artstudio;

import java.util.ArrayDeque;

final class SceneHistory {
    private static final int MAX_ENTRIES = 100;
    private static final int MAX_CHARACTERS = 3 * 1024 * 1024;
    private final ArrayDeque<String> entries = new ArrayDeque<>();
    private int characters;

    void push(String snapshot) {
        if (snapshot.length() > MAX_CHARACTERS) {
            clear();
            return;
        }
        entries.push(snapshot);
        characters += snapshot.length();
        while (entries.size() > MAX_ENTRIES || characters > MAX_CHARACTERS) {
            characters -= entries.removeLast().length();
        }
    }

    Scene pop() {
        String snapshot = entries.pop();
        characters -= snapshot.length();
        return Scene.parse(snapshot);
    }

    boolean isEmpty() { return entries.isEmpty(); }

    void clear() {
        entries.clear();
        characters = 0;
    }
}
