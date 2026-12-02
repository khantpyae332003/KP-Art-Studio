package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.video.VideoEngine;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class VideoEngineTest {

    private static VideoEngine.Timeline timeline() {
        VideoEngine.Timeline tl = new VideoEngine.Timeline();
        tl.fps = 30;
        return tl;
    }

    @Test public void clipDurationRespectsSpeed() {
        VideoEngine.Clip c = new VideoEngine.Clip("c1", 0, 2_000_000L);
        assertEquals(2_000_000L, c.effectiveDurationUs());
        c.speed = 2f;
        assertEquals(1_000_000L, c.effectiveDurationUs());
        c.speed = 0.5f;
        assertEquals(4_000_000L, c.effectiveDurationUs());
    }

    @Test public void timelineDurationIsMaxClipEnd() {
        VideoEngine.Timeline tl = timeline();
        VideoEngine.Track t = tl.addTrack(VideoEngine.TrackType.VIDEO);
        t.clips.add(new VideoEngine.Clip("a", 0, 1_000_000L));
        t.clips.add(new VideoEngine.Clip("b", 1_000_000L, 3_000_000L));
        assertEquals(4_000_000L, tl.durationUs());
        assertEquals(120, tl.frameCount());
    }

    @Test public void keyframeSamplingInterpolatesAndClamps() {
        List<VideoEngine.Keyframe> keys = new ArrayList<>();
        keys.add(new VideoEngine.Keyframe(0, 0f, VideoEngine.Easing.LINEAR));
        keys.add(new VideoEngine.Keyframe(1_000_000L, 100f, VideoEngine.Easing.LINEAR));

        assertEquals(0f, VideoEngine.sampleKeyframes(keys, -500L, -1f), 0.01f);
        assertEquals(50f, VideoEngine.sampleKeyframes(keys, 500_000L, -1f), 0.5f);
        assertEquals(100f, VideoEngine.sampleKeyframes(keys, 5_000_000L, -1f), 0.01f);
        assertEquals(42f, VideoEngine.sampleKeyframes(new ArrayList<>(), 0, 42f), 0.01f);
    }

    @Test public void easingCurvesAreMonotoneAndBounded() {
        for (VideoEngine.Easing e : VideoEngine.Easing.values()) {
            float prev = -1f;
            for (int i = 0; i <= 20; i++) {
                float v = VideoEngine.applyEasing(i / 20f, e);
                assertTrue("easing " + e + " out of range at " + i, v >= -0.001f && v <= 1.001f);
                assertTrue("easing " + e + " not monotone at " + i, v >= prev - 0.001f);
                prev = v;
            }
        }
    }

    @Test public void crossfadeWeightRampsFromZeroToOne() {
        assertEquals(0f, VideoEngine.transitionWeight(VideoEngine.TransitionType.CROSSFADE, 0f), 0.001f);
        assertEquals(0.5f, VideoEngine.transitionWeight(VideoEngine.TransitionType.CROSSFADE, 0.5f), 0.001f);
        assertEquals(1f, VideoEngine.transitionWeight(VideoEngine.TransitionType.CROSSFADE, 1f), 0.001f);
    }

    @Test public void dipToBlackHoldsOutgoingThenSwitches() {
        assertEquals(0f, VideoEngine.transitionWeight(VideoEngine.TransitionType.DIP_TO_BLACK, 0.25f), 0.001f);
        assertEquals(0f, VideoEngine.transitionWeight(VideoEngine.TransitionType.DIP_TO_BLACK, 0.5f), 0.001f);
        assertEquals(1f, VideoEngine.transitionWeight(VideoEngine.TransitionType.DIP_TO_BLACK, 1f), 0.001f);
    }

    @Test public void transitionDurationIsClampedToHalfTheShorterClip() {
        VideoEngine.Clip a = new VideoEngine.Clip("a", 0, 1_000_000L);
        VideoEngine.Clip b = new VideoEngine.Clip("b", 1_000_000L, 4_000_000L);
        // Requested 2s, but clip a is only 1s so the cap is 500ms.
        assertEquals(500_000L, VideoEngine.clampTransitionUs(2_000_000L, a, b));
    }

    @Test public void trimHeadMovesInPointAndStart() {
        VideoEngine.Clip c = new VideoEngine.Clip("c", 1_000_000L, 2_000_000L);
        VideoEngine.trimHead(c, 500_000L);
        assertEquals(500_000L, c.sourceInUs);
        assertEquals(1_500_000L, c.durationUs);
        assertEquals(1_500_000L, c.timelineStartUs);
    }

    @Test public void trimNeverProducesZeroLength() {
        VideoEngine.Clip c = new VideoEngine.Clip("c", 0, 1_000_000L);
        VideoEngine.trimTail(c, 99_000_000L);
        assertTrue("duration must stay positive", c.durationUs >= 1);
    }

    @Test public void splitProducesTwoContiguousClips() {
        VideoEngine.Clip c = new VideoEngine.Clip("c", 0, 2_000_000L);
        VideoEngine.Clip right = VideoEngine.split(c, 1_000_000L);
        assertNotNull(right);
        assertEquals(1_000_000L, c.effectiveDurationUs());
        assertEquals(1_000_000L, right.effectiveDurationUs());
        assertEquals(c.timelineEndUs(), right.timelineStartUs);
        assertEquals(1_000_000L, right.sourceInUs);
    }

    @Test public void splitOutsideClipReturnsNull() {
        VideoEngine.Clip c = new VideoEngine.Clip("c", 1_000_000L, 1_000_000L);
        assertNull(VideoEngine.split(c, 0));
        assertNull(VideoEngine.split(c, 5_000_000L));
    }

    @Test public void audioMixSumsActiveClipsAndRespectsMute() {
        VideoEngine.Timeline tl = timeline();
        VideoEngine.Track a = tl.addTrack(VideoEngine.TrackType.AUDIO);
        VideoEngine.Clip c1 = new VideoEngine.Clip("a1", 0, 4_000_000L);
        c1.volume = 0.5f;
        a.clips.add(c1);

        float single = VideoEngine.mixGainAt(tl, 2_000_000L);
        assertTrue("single track should be audible, got " + single, single > 0.3f);

        VideoEngine.Track b = tl.addTrack(VideoEngine.TrackType.AUDIO);
        VideoEngine.Clip c2 = new VideoEngine.Clip("a2", 0, 4_000_000L);
        c2.volume = 0.5f;
        b.clips.add(c2);
        float doubled = VideoEngine.mixGainAt(tl, 2_000_000L);
        assertTrue("two tracks should be louder", doubled > single);

        b.muted = true;
        assertEquals(single, VideoEngine.mixGainAt(tl, 2_000_000L), 0.001f);
    }

    @Test public void fadeGainRampsAtClipEdges() {
        VideoEngine.Clip c = new VideoEngine.Clip("c", 0, 2_000_000L);
        assertEquals(0f, VideoEngine.fadeGain(c, 0), 0.01f);
        assertEquals(1f, VideoEngine.fadeGain(c, 1_000_000L), 0.01f);
        assertTrue("near the end should fade", VideoEngine.fadeGain(c, 1_999_000L) < 0.1f);
    }

    @Test public void speedRampStaysWithinBounds() {
        assertEquals(1f, VideoEngine.speedAt(1f, 1f, 0.5f), 0.001f);
        assertTrue(VideoEngine.speedAt(0.1f, 0.1f, 0.5f) >= 0.05f);
        assertTrue(VideoEngine.speedAt(20f, 20f, 0.5f) <= 8f);
        float mid = VideoEngine.speedAt(1f, 3f, 0.5f);
        assertEquals(2f, mid, 0.01f);
    }

    @Test public void sourceToTimelineIsMonotone() {
        long prev = -1;
        for (int i = 0; i <= 10; i++) {
            long t = VideoEngine.sourceToTimeline(1f, 2f, i * 100_000L, 1_000_000L);
            assertTrue("must be monotone", t >= prev);
            prev = t;
        }
    }

    @Test public void overlayRectConvertsToPixelsAroundCentre() {
        VideoEngine.OverlayRect r = new VideoEngine.OverlayRect(0.5f, 0.5f, 0.5f, 0.5f);
        float[] px = r.toPixels(1000, 2000);
        assertEquals(250f, px[0], 0.01f);
        assertEquals(500f, px[1], 0.01f);
        assertEquals(750f, px[2], 0.01f);
        assertEquals(1500f, px[3], 0.01f);
    }

    @Test public void overlayKeyframesAnimatePosition() {
        VideoEngine.OverlayRect base = new VideoEngine.OverlayRect(0f, 0f, 0.2f, 0.2f);
        List<VideoEngine.Keyframe> xs = new ArrayList<>();
        xs.add(new VideoEngine.Keyframe(0, 0f, VideoEngine.Easing.LINEAR));
        xs.add(new VideoEngine.Keyframe(1_000_000L, 1f, VideoEngine.Easing.LINEAR));
        VideoEngine.OverlayRect mid = base.at(xs, new ArrayList<>(), new ArrayList<>(), 500_000L);
        assertEquals(0.5f, mid.x, 0.01f);
    }

    @Test public void validateDetectsOverlapAndBadFps() {
        VideoEngine.Timeline tl = timeline();
        VideoEngine.Track t = tl.addTrack(VideoEngine.TrackType.VIDEO);
        t.clips.add(new VideoEngine.Clip("a", 0, 2_000_000L));
        t.clips.add(new VideoEngine.Clip("b", 1_000_000L, 2_000_000L));  // overlaps a
        List<String> problems = VideoEngine.validate(tl);
        assertFalse("should report the overlap", problems.isEmpty());

        VideoEngine.Timeline ok = timeline();
        VideoEngine.Track t2 = ok.addTrack(VideoEngine.TrackType.VIDEO);
        t2.clips.add(new VideoEngine.Clip("a", 0, 1_000_000L));
        t2.clips.add(new VideoEngine.Clip("b", 1_000_000L, 1_000_000L));
        assertTrue("contiguous clips are valid", VideoEngine.validate(ok).isEmpty());

        ok.fps = 0;
        assertFalse(VideoEngine.validate(ok).isEmpty());
    }

    @Test public void nullTimelineIsReportedNotCrashed() {
        assertFalse(VideoEngine.validate(null).isEmpty());
        assertEquals(0f, VideoEngine.mixGainAt(null, 0), 0.001f);
        VideoEngine.trimHead(null, 100);
        VideoEngine.trimTail(null, 100);
        assertNull(VideoEngine.split(null, 0));
    }
}
