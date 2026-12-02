package com.kp.artstudio;
import android.content.Context;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class TimelineExportTest {
    @Test public void exportTwoRangesFromSyntheticClip() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File input = File.createTempFile("timeline-in", ".mp4", context.getCacheDir());
        File output = File.createTempFile("timeline-out", ".mp4", context.getCacheDir());
        try {
            try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("trim-fixture.mp4");
                 OutputStream out = new FileOutputStream(input)) {
                byte[] buf = new byte[4096]; int n;
                while ((n = in.read(buf)) != -1) out.write(buf,0,n);
            }
            VideoTimeline t = new VideoTimeline();
            t.add(new VideoTimeline.Clip(Uri.fromFile(input).toString(),3000,0,3000));
            t.split(0,1000);
            java.util.List<Integer> progress = new java.util.ArrayList<>();
            VideoTimelineExport.write(context,t.snapshot(),output,false,0,()->false,progress::add);
            assertEquals(java.util.Arrays.asList(1,2,3,4),progress);
            MediaMetadataRetriever m = new MediaMetadataRetriever();
            try {
                m.setDataSource(output.getPath());
                int ms = Integer.parseInt(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                assertTrue(ms >= 2500 && ms <= 3500);
                assertNotNull(m.getFrameAtTime(1500000));
            } finally {m.release();}
        } finally {input.delete();output.delete();}
    }
}
