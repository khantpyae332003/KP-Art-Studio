package com.kp.artstudio;
import org.junit.Test;
import static org.junit.Assert.*;
public class TimelinePlaybackTest {
    @Test public void duplicatePreservesRangesAndOrderOnReopen() throws Exception {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://a",3000,1000,2500));
        t.add(new VideoTimeline.Clip("content://b",2000,0,2000));
        t.duplicate(0);
        VideoTimeline reopened = VideoTimeline.decode(t.encode());
        assertEquals(3,reopened.size());
        assertEquals(5000,reopened.duration());
        assertEquals(1000,reopened.get(1).start);
        assertEquals(2500,reopened.get(1).end);
        assertEquals("content://b",reopened.get(2).uri);
        assertEquals(1,reopened.next(0));
        assertEquals(2,reopened.next(1));
        assertEquals(-1,reopened.next(2));
    }
    @Test public void limitsAndPlaybackBounds() {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://a",3000,1000,2500));
        for(int i=1;i<VideoTimeline.MAX_CLIPS;i++) t.duplicate(0);
        assertThrows(IllegalStateException.class,()->t.duplicate(0));
        assertEquals(8,t.size());
        assertEquals(1000,VideoTimeline.clampPlayhead(1000,2500,0));
        assertEquals(2499,VideoTimeline.clampPlayhead(1000,2500,3000));
        assertEquals(1700,VideoTimeline.clampPlayhead(1000,2500,1700));
    }
}
