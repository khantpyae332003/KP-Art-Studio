package com.kp.artstudio;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.function.*;

/** Keyframe-based timeline export. Intermediate files are private and always cleaned up. */
final class VideoTimelineExport {
    static void write(Context context, List<VideoTimeline.Clip> clips, File output,
                      boolean audio, int rotation, BooleanSupplier cancelled,
                      IntConsumer progress) throws IOException {
        if (clips.isEmpty() || clips.size() > VideoTimeline.MAX_CLIPS)
            throw new IOException("Invalid timeline");
        if (clips.size() == 1) {
            VideoTimeline.Clip c = clips.get(0);
            VideoTrim.write(context, Uri.parse(c.uri), output, c.start*1000L, c.end*1000L,
                    audio, rotation, cancelled);
            progress.accept(1);
            return;
        }
        List<File> files = new ArrayList<>();
        List<Uri> inputs = new ArrayList<>();
        try {
            for (VideoTimeline.Clip c : clips) {
                if (cancelled.getAsBoolean()) throw new IOException("Canceled");
                File part = File.createTempFile("kp-timeline-", ".mp4", context.getCacheDir());
                files.add(part);
                VideoTrim.write(context, Uri.parse(c.uri), part, c.start*1000L, c.end*1000L,
                        audio, rotation, cancelled);
                inputs.add(Uri.fromFile(part));
                progress.accept(files.size());
            }
            VideoJoin.write(context, inputs, output, audio, cancelled,
                    count -> progress.accept(clips.size()+count));
        } finally {
            for (File file : files) file.delete();
        }
    }
    private VideoTimelineExport() {}
}
