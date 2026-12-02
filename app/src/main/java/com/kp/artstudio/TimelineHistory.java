package com.kp.artstudio;
import java.io.IOException;
import java.util.ArrayDeque;
/** Main-thread session history. Bounded serialized snapshots; no media copies. */
final class TimelineHistory {
    static final int LIMIT = 32;
    private final ArrayDeque<String> past = new ArrayDeque<>(), future = new ArrayDeque<>();
    void record(String before, VideoTimeline after) throws IOException {
        if (before.equals(after.encode())) return;
        push(past,before); future.clear();
    }
    VideoTimeline undo(VideoTimeline current) throws IOException { return restore(current,past,future); }
    VideoTimeline redo(VideoTimeline current) throws IOException { return restore(current,future,past); }
    private static VideoTimeline restore(VideoTimeline current, ArrayDeque<String> from, ArrayDeque<String> to) throws IOException {
        if(from.isEmpty()) return current;
        VideoTimeline result=VideoTimeline.decode(from.peekLast());
        String snapshot=current.encode();
        from.removeLast(); push(to,snapshot);
        return result;
    }
    private static void push(ArrayDeque<String> stack,String value) {
        if(stack.size()==LIMIT)stack.removeFirst();
        stack.addLast(value);
    }
}
