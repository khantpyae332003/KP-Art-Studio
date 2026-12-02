package com.kp.artstudio;

import java.io.*;
import java.util.*;

/** Small versioned, editable, non-destructive timeline; source times in milliseconds. */
final class VideoTimeline {
    static final int MAX_CLIPS = 8;
    static final int MAX_DATA = 65536;
    private final ArrayList<Clip> clips = new ArrayList<>();
    static final class Clip {
        final String uri;
        final int duration, start, end;
        Clip(String uri, int duration, int start, int end) {
            if (uri == null || uri.isEmpty() || uri.length() > 4096 || duration <= 0
                    || start < 0 || end <= start || end > duration)
                throw new IllegalArgumentException("Invalid clip");
            this.uri = uri; this.duration = duration; this.start = start; this.end = end;
        }
    }
    int size() { return clips.size(); }
    Clip get(int i) { return clips.get(i); }
    List<Clip> snapshot() { return new ArrayList<>(clips); }
    long duration() {
        long sum = 0;
        for (Clip c : clips) sum += (long)c.end - c.start;
        return sum;
    }
    void add(Clip clip) {
        if (size() >= MAX_CLIPS) throw new IllegalStateException("Timeline full");
        clips.add(Objects.requireNonNull(clip));
    }
    void trim(int i, int start, int end) {
        Clip c = get(i);
        clips.set(i, new Clip(c.uri, c.duration, start, end));
    }
    void split(int i, int at) {
        Clip c = get(i);
        if (size() >= MAX_CLIPS || at <= c.start || at >= c.end)
            throw new IllegalArgumentException("Invalid split or timeline full");
        Clip first = new Clip(c.uri, c.duration, c.start, at);
        Clip second = new Clip(c.uri, c.duration, at, c.end);
        clips.set(i, first); clips.add(i+1, second);
    }
    void move(int from, int to) { ClipOrder.move(clips, from, to); }
    void remove(int i) { clips.remove(i); }
    void duplicate(int i) {
        Clip c = get(i);
        if (size() >= MAX_CLIPS) throw new IllegalStateException("Timeline full");
        clips.add(i + 1, c);
    }
    /** Replace a lost source only if the existing selected range still fits. */
    void relink(int i, String uri, int duration) {
        Clip old = get(i);
        clips.set(i, new Clip(uri, duration, old.start, old.end));
    }
    int next(int i) {
        if (i < 0 || i >= size()) throw new IndexOutOfBoundsException("Invalid clip index");
        return i + 1 < size() ? i + 1 : -1;
    }
    static int clampPlayhead(int start, int end, int value) {
        if (start < 0 || end <= start) throw new IllegalArgumentException("Invalid interval");
        return Math.max(start, Math.min(end - 1, value));
    }
    String encode() throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeInt(1); out.writeInt(size());
            for (Clip c : clips) {
                out.writeUTF(c.uri); out.writeInt(c.duration);
                out.writeInt(c.start); out.writeInt(c.end);
            }
        }
        if (buffer.size() > MAX_DATA) throw new IOException("Timeline too large");
        return Base64.getEncoder().encodeToString(buffer.toByteArray());
    }
    static VideoTimeline decode(String value) throws IOException {
        VideoTimeline timeline = new VideoTimeline();
        if (value == null || value.isEmpty()) return timeline;
        if (value.length() > MAX_DATA * 2) throw new IOException("Timeline too large");
        try {
            byte[] data = Base64.getDecoder().decode(value);
            if (data.length > MAX_DATA) throw new IOException("Timeline too large");
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
                if (in.readInt() != 1) throw new IOException("Unsupported timeline version");
                int n = in.readInt();
                if (n < 0 || n > MAX_CLIPS) throw new IOException("Invalid clip count");
                for (int i=0; i<n; i++)
                    timeline.add(new Clip(in.readUTF(), in.readInt(), in.readInt(), in.readInt()));
                if (in.read() != -1) throw new IOException("Unexpected timeline data");
            }
            return timeline;
        } catch (IllegalArgumentException ex) { throw new IOException("Invalid timeline", ex); }
    }
}
