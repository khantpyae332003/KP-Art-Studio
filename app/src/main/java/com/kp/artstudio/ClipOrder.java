package com.kp.artstudio;

import java.util.List;

/** Move a clip to its final zero-based position without changing other relative order. */
final class ClipOrder {
    static <T> void move(List<T> clips, int from, int to) {
        int size = clips.size();
        if (from < 0 || from >= size || to < 0 || to >= size)
            throw new IndexOutOfBoundsException("Invalid clip position");
        if (from != to) clips.add(to, clips.remove(from));
    }
    private ClipOrder() {}
}
