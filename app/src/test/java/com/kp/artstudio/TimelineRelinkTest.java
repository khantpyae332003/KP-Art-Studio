package com.kp.artstudio;
import org.junit.Test;
import static org.junit.Assert.*;
public class TimelineRelinkTest {
    @Test public void replacesSourceAndPreservesRange() throws Exception {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://old",4000,1000,3000));
        t.duplicate(0);
        t.relink(0,"content://new",3500);
        VideoTimeline restored = VideoTimeline.decode(t.encode());
        assertEquals("content://new",restored.get(0).uri);
        assertEquals(3500,restored.get(0).duration);
        assertEquals(1000,restored.get(0).start);
        assertEquals(3000,restored.get(0).end);
        assertEquals("content://old",restored.get(1).uri);
        assertEquals(4000,restored.duration());
    }
    @Test public void rejectsShortReplacementWithoutMutatingOldClip() {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://old",4000,1000,3000));
        VideoTimeline.Clip old = t.get(0);
        assertThrows(IllegalArgumentException.class,()->t.relink(0,"content://new",2999));
        assertThrows(IllegalArgumentException.class,()->t.relink(0,"",4000));
        assertSame(old,t.get(0));
    }
}
