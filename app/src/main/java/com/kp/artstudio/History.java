package com.kp.artstudio;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Undo/redo of up to 20 steps. Each step stores the photo bitmap (shared when unchanged) and copies of the
 * layers. To stay memory-safe the oldest steps are dropped when distinct bitmaps exceed a heap budget.
 */
final class History {
    static final int MAX_STEPS = 20;

    static final class State {
        final Bitmap base;
        final ArrayList<Layer> layers;

        State(Bitmap base, List<Layer> live) {
            this.base = base;
            this.layers = new ArrayList<>();
            for (Layer l : live) this.layers.add(l.copy());
        }
    }

    private final ArrayList<State> undo = new ArrayList<>();
    private final ArrayList<State> redo = new ArrayList<>();
    private final long budget;

    History() {
        budget = Math.max(48L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 3);
    }

    boolean canUndo() { return !undo.isEmpty(); }
    boolean canRedo() { return !redo.isEmpty(); }
    int undoCount() { return undo.size(); }

    /** Record the state as it was before a change. */
    void push(State before, Bitmap currentBase) {
        undo.add(before);
        redo.clear();
        trim(currentBase);
    }

    State undo(State now) {
        if (undo.isEmpty()) return null;
        redo.add(now);
        return undo.remove(undo.size() - 1);
    }

    State redo(State now) {
        if (redo.isEmpty()) return null;
        undo.add(now);
        return redo.remove(redo.size() - 1);
    }

    void clear() {
        undo.clear();
        redo.clear();
    }

    private void trim(Bitmap currentBase) {
        while (undo.size() > MAX_STEPS) undo.remove(0);
        while (undo.size() > 1 && bytes(currentBase) > budget) undo.remove(0);
    }

    private long bytes(Bitmap current) {
        IdentityHashMap<Bitmap, Boolean> seen = new IdentityHashMap<>();
        long total = 0;
        ArrayList<State> all = new ArrayList<>(undo);
        all.addAll(redo);
        if (current != null) seen.put(current, true);
        for (State s : all) {
            if (s.base != null && !seen.containsKey(s.base)) {
                seen.put(s.base, true);
                total += s.base.getAllocationByteCount();
            }
        }
        return total;
    }
}
