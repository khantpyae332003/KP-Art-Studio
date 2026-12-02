package com.kp.artstudio.creative.video;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java video timeline model and compositor maths.
 *
 * <p>This class owns the non-Android half of video editing: the multi-track
 * timeline, clip trimming, keyframe interpolation, transition curves, speed
 * ramps and audio gain mixing. Frame decoding/encoding stays in the Android
 * layer; everything here is deterministic and unit-testable.
 */
public final class VideoEngine {
    private VideoEngine() {}

    public static final long US_PER_SECOND = 1_000_000L;

    // ---- Timeline model -----------------------------------------------------

    public enum TrackType { VIDEO, OVERLAY, AUDIO, TEXT }

    /** A clip placed on a track. Times are in microseconds. */
    public static final class Clip {
        public String id;
        public String sourceUri;
        public long timelineStartUs;
        public long sourceInUs;
        public long durationUs;
        public float speed = 1f;
        public float volume = 1f;
        public float opacity = 1f;
        public int trackIndex;
        public final List<Keyframe> keyframes = new ArrayList<>();

        public Clip(String id, long timelineStartUs, long durationUs) {
            this.id = id;
            this.timelineStartUs = Math.max(0, timelineStartUs);
            this.durationUs = Math.max(1, durationUs);
        }

        public long timelineEndUs() {
            return timelineStartUs + effectiveDurationUs();
        }

        /** Duration on the timeline after the speed ramp is applied. */
        public long effectiveDurationUs() {
            float s = speed <= 0.01f ? 0.01f : speed;
            return Math.max(1, Math.round(durationUs / s));
        }

        public boolean contains(long tUs) {
            return tUs >= timelineStartUs && tUs < timelineEndUs();
        }
    }

    /** A track holding clips in timeline order. */
    public static final class Track {
        public final int index;
        public final TrackType type;
        public final List<Clip> clips = new ArrayList<>();
        public boolean muted;
        public boolean locked;

        public Track(int index, TrackType type) {
            this.index = index;
            this.type = type;
        }
    }

    /** The whole project timeline. */
    public static final class Timeline {
        public final List<Track> tracks = new ArrayList<>();
        public int width = 1080;
        public int height = 1920;
        public int fps = 30;

        public Track addTrack(TrackType type) {
            Track t = new Track(tracks.size(), type);
            tracks.add(t);
            return t;
        }

        public long durationUs() {
            long max = 0;
            for (Track t : tracks) {
                for (Clip c : t.clips) max = Math.max(max, c.timelineEndUs());
            }
            return max;
        }

        public int frameCount() {
            return (int) Math.ceil(durationUs() / (double) US_PER_SECOND * fps);
        }
    }

    // ---- Keyframes ----------------------------------------------------------

    public enum Easing { LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, STEP }

    /** A single animated property value at a point in time. */
    public static final class Keyframe {
        public final long timeUs;
        public final float value;
        public final Easing easing;

        public Keyframe(long timeUs, float value, Easing easing) {
            this.timeUs = timeUs;
            this.value = value;
            this.easing = easing == null ? Easing.LINEAR : easing;
        }
    }

    /**
     * Samples a keyframe track at {@code tUs}. Returns {@code fallback} when the
     * track is empty; clamps outside the keyframe range.
     */
    public static float sampleKeyframes(List<Keyframe> keys, long tUs, float fallback) {
        if (keys == null || keys.isEmpty()) return fallback;
        List<Keyframe> sorted = new ArrayList<>(keys);
        Collections.sort(sorted, (a, b) -> Long.compare(a.timeUs, b.timeUs));
        if (tUs <= sorted.get(0).timeUs) return sorted.get(0).value;
        int last = sorted.size() - 1;
        if (tUs >= sorted.get(last).timeUs) return sorted.get(last).value;

        for (int i = 0; i < last; i++) {
            Keyframe a = sorted.get(i), b = sorted.get(i + 1);
            if (tUs >= a.timeUs && tUs <= b.timeUs) {
                long span = Math.max(1, b.timeUs - a.timeUs);
                float t = (tUs - a.timeUs) / (float) span;
                float e = applyEasing(t, a.easing);
                return a.value + (b.value - a.value) * e;
            }
        }
        return sorted.get(last).value;
    }

    public static float applyEasing(float t, Easing easing) {
        float x = Math.max(0f, Math.min(1f, t));
        switch (easing) {
            case EASE_IN: return x * x;
            case EASE_OUT: return 1f - (1f - x) * (1f - x);
            case EASE_IN_OUT: return x < 0.5f ? 2f * x * x : 1f - 2f * (1f - x) * (1f - x);
            case STEP: return x < 1f ? 0f : 1f;
            case LINEAR:
            default: return x;
        }
    }

    // ---- Transitions --------------------------------------------------------

    public enum TransitionType {
        NONE, CROSSFADE, DIP_TO_BLACK, DIP_TO_WHITE, WIPE_LEFT, WIPE_RIGHT,
        SLIDE_UP, ZOOM_IN, CIRCLE, BLUR_DISSOLVE
    }

    /**
     * Returns the blend weight of the incoming clip at progress {@code t}
     * (0 = fully outgoing, 1 = fully incoming).
     */
    public static float transitionWeight(TransitionType type, float t) {
        float x = Math.max(0f, Math.min(1f, t));
        switch (type) {
            case CROSSFADE:
            case BLUR_DISSOLVE:
                return x;
            case DIP_TO_BLACK:
            case DIP_TO_WHITE:
                // Out then in: weight peaks at the midpoint.
                return x < 0.5f ? 0f : (x - 0.5f) * 2f;
            case WIPE_LEFT:
            case WIPE_RIGHT:
            case SLIDE_UP:
            case CIRCLE:
            case ZOOM_IN:
                return x < 0.5f ? 0f : 1f;
            case NONE:
            default:
                return x < 1f ? 0f : 1f;
        }
    }

    /** Duration of a transition, clamped to half the shorter neighbouring clip. */
    public static long clampTransitionUs(long requestedUs, Clip outgoing, Clip incoming) {
        long limit = Math.min(outgoing == null ? requestedUs : outgoing.effectiveDurationUs() / 2,
                incoming == null ? requestedUs : incoming.effectiveDurationUs() / 2);
        return Math.max(0, Math.min(requestedUs, limit));
    }

    // ---- Trimming & splitting ----------------------------------------------

    /**
     * Trims a clip's head by {@code deltaUs} (positive trims in, negative
     * extends). Never produces a zero-length clip.
     */
    public static void trimHead(Clip clip, long deltaUs) {
        if (clip == null) return;
        long maxIn = clip.durationUs - 1;
        long newIn = Math.max(0, Math.min(maxIn, clip.sourceInUs + deltaUs));
        long actual = newIn - clip.sourceInUs;
        clip.sourceInUs = newIn;
        clip.durationUs = Math.max(1, clip.durationUs - actual);
        clip.timelineStartUs = Math.max(0, clip.timelineStartUs + actual);
    }

    /** Trims a clip's tail by {@code deltaUs}. */
    public static void trimTail(Clip clip, long deltaUs) {
        if (clip == null) return;
        clip.durationUs = Math.max(1, clip.durationUs - deltaUs);
    }

    /**
     * Splits a clip at an absolute timeline position. Returns the new right-hand
     * clip, or null when the split point is outside the clip.
     */
    public static Clip split(Clip clip, long atTimelineUs) {
        if (clip == null || !clip.contains(atTimelineUs)) return null;
        long offset = atTimelineUs - clip.timelineStartUs;
        long leftDur = Math.max(1, offset);
        long rightDur = Math.max(1, clip.effectiveDurationUs() - leftDur);

        Clip right = new Clip(clip.id + "_b", atTimelineUs, rightDur);
        right.sourceUri = clip.sourceUri;
        right.sourceInUs = clip.sourceInUs + Math.round(leftDur * clip.speed);
        right.speed = clip.speed;
        right.volume = clip.volume;
        right.opacity = clip.opacity;
        right.trackIndex = clip.trackIndex;

        clip.durationUs = Math.max(1, Math.round(leftDur * clip.speed));
        return right;
    }

    // ---- Audio mixing -------------------------------------------------------

    /**
     * Mixes all audio clips active at {@code tUs} into a single gain value.
     * Muted tracks contribute nothing; the result is soft-clipped to 0..1.
     */
    public static float mixGainAt(Timeline timeline, long tUs) {
        if (timeline == null) return 0f;
        float sum = 0f;
        for (Track t : timeline.tracks) {
            if (t.muted) continue;
            if (t.type != TrackType.AUDIO && t.type != TrackType.VIDEO) continue;
            for (Clip c : t.clips) {
                if (!c.contains(tUs)) continue;
                float fade = fadeGain(c, tUs);
                sum += c.volume * fade;
            }
        }
        // Soft clip so overlapping tracks do not produce hard distortion.
        return (float) Math.tanh(sum);
    }

    /** Linear fade in/out over the first and last 250 ms of a clip. */
    public static float fadeGain(Clip clip, long tUs) {
        if (clip == null) return 0f;
        long fadeUs = Math.min(250_000L, clip.effectiveDurationUs() / 4);
        if (fadeUs <= 0) return 1f;
        long into = tUs - clip.timelineStartUs;
        long fromEnd = clip.timelineEndUs() - tUs;
        float g = 1f;
        if (into < fadeUs) g = Math.min(g, into / (float) fadeUs);
        if (fromEnd < fadeUs) g = Math.min(g, fromEnd / (float) fadeUs);
        return Math.max(0f, Math.min(1f, g));
    }

    // ---- Speed ramps --------------------------------------------------------

    /**
     * Builds a speed ramp: {@code speed} at the start easing to {@code endSpeed}
     * across the clip. Returns the instantaneous speed at progress t.
     */
    public static float speedAt(float startSpeed, float endSpeed, float t) {
        float x = Math.max(0f, Math.min(1f, t));
        float s = startSpeed + (endSpeed - startSpeed) * x;
        return Math.max(0.05f, Math.min(8f, s));
    }

    /** Maps a source timestamp to a timeline timestamp under a speed ramp. */
    public static long sourceToTimeline(float startSpeed, float endSpeed, long sourceUs, long totalSourceUs) {
        if (totalSourceUs <= 0) return 0;
        // Integrate 1/speed over the source span.
        int steps = 64;
        double acc = 0;
        double step = totalSourceUs / (double) steps;
        for (int i = 0; i < steps; i++) {
            float t = (float) ((i + 0.5) / steps);
            float s = speedAt(startSpeed, endSpeed, t);
            acc += step / s;
        }
        double frac = Math.min(1.0, sourceUs / (double) totalSourceUs);
        return Math.round(acc * frac);
    }

    // ---- Overlay geometry ---------------------------------------------------

    /** Normalised overlay rect (0..1 of the frame). */
    public static final class OverlayRect {
        public float x = 0.5f, y = 0.5f;   // centre
        public float w = 0.4f, h = 0.4f;
        public float rotationDeg = 0f;
        public float scale = 1f;

        public OverlayRect() {}

        public OverlayRect(float x, float y, float w, float h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
        }

        /** Applies a keyframed transform at time t. */
        public OverlayRect at(List<Keyframe> xKeys, List<Keyframe> yKeys,
                              List<Keyframe> scaleKeys, long tUs) {
            OverlayRect r = new OverlayRect(
                    sampleKeyframes(xKeys, tUs, x),
                    sampleKeyframes(yKeys, tUs, y),
                    w, h);
            r.scale = sampleKeyframes(scaleKeys, tUs, scale);
            r.rotationDeg = rotationDeg;
            return r;
        }

        /** Converts to pixel bounds for a frame of the given size. */
        public float[] toPixels(int frameW, int frameH) {
            float pw = w * scale * frameW;
            float ph = h * scale * frameH;
            float cx = x * frameW;
            float cy = y * frameH;
            return new float[]{cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f};
        }
    }

    // ---- Validation ---------------------------------------------------------

    /** Returns a list of human-readable problems; empty means the timeline is valid. */
    public static List<String> validate(Timeline timeline) {
        List<String> problems = new ArrayList<>();
        if (timeline == null) {
            problems.add("timeline is null");
            return problems;
        }
        if (timeline.fps <= 0 || timeline.fps > 240) problems.add("fps out of range: " + timeline.fps);
        if (timeline.width <= 0 || timeline.height <= 0) problems.add("invalid frame size");
        for (Track t : timeline.tracks) {
            List<Clip> sorted = new ArrayList<>(t.clips);
            Collections.sort(sorted, (a, b) -> Long.compare(a.timelineStartUs, b.timelineStartUs));
            for (int i = 0; i < sorted.size(); i++) {
                Clip c = sorted.get(i);
                if (c.durationUs <= 0) problems.add("clip " + c.id + " has non-positive duration");
                if (c.speed <= 0f) problems.add("clip " + c.id + " has non-positive speed");
                if (i > 0) {
                    Clip prev = sorted.get(i - 1);
                    if (c.timelineStartUs < prev.timelineEndUs()) {
                        problems.add("clip " + c.id + " overlaps " + prev.id + " on track " + t.index);
                    }
                }
            }
        }
        return problems;
    }
}
