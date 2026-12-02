package com.kp.artstudio;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class VideoJoinProgressTest {
    @Test public void joinReportsCompletedClipsAndCancels() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File input = File.createTempFile("kp-fixture", ".mp4", context.getCacheDir());
        File output = File.createTempFile("kp-join", ".mp4", context.getCacheDir());
        try {
            try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext()
                    .getAssets().open("trim-fixture.mp4");
                 OutputStream out = new FileOutputStream(input)) {
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            }
            List<Uri> clips = Arrays.asList(Uri.fromFile(input), Uri.fromFile(input));
            List<Integer> progress = new ArrayList<>();
            VideoJoin.write(context, clips, output, true, () -> false, progress::add);
            assertEquals(Arrays.asList(1, 2), progress);
            MediaMetadataRetriever metadata = new MediaMetadataRetriever();
            try {
                metadata.setDataSource(output.getPath());
                assertTrue(Integer.parseInt(metadata.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION)) >= 5900);
            } finally { metadata.release(); }
            progress.clear();
            assertThrows(IOException.class, () -> VideoJoin.write(context, clips, output,
                    true, () -> !progress.isEmpty(), progress::add));
            assertEquals(Collections.singletonList(1), progress);
        } finally { input.delete(); output.delete(); }
    }
}
