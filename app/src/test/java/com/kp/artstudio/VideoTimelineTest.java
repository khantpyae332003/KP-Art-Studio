package com.kp.artstudio;
import org.junit.Test;
import java.io.IOException;
import static org.junit.Assert.*;
public class VideoTimelineTest {
    @Test public void splitTrimMoveAndReopen() throws Exception {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://a",3000,0,3000));
        t.add(new VideoTimeline.Clip("content://b",4000,1000,3000));
        t.split(0,1000);
        t.trim(1,1100,2800);
        t.move(2,0);
        VideoTimeline restored = VideoTimeline.decode(t.encode());
        assertEquals(3,restored.size());
        assertEquals("content://b",restored.get(0).uri);
        assertEquals(4700,restored.duration());
        assertEquals(1100,restored.get(2).start);
        restored.remove(0);
        assertEquals(2700,restored.duration());
    }
    @Test public void invalidEditsAndCorruptionRejected() throws Exception {
        VideoTimeline t = new VideoTimeline();
        t.add(new VideoTimeline.Clip("content://a",1000,0,1000));
        assertThrows(IllegalArgumentException.class, () -> t.split(0,1000));
        assertThrows(IllegalArgumentException.class, () -> t.trim(0,0,1001));
        assertEquals(1,t.size());
        assertEquals(1000,t.duration());
        assertThrows(IOException.class, () -> VideoTimeline.decode("not base64!"));
        assertThrows(IOException.class, () -> VideoTimeline.decode("AAAAAgAAAAA="));
    }
}
