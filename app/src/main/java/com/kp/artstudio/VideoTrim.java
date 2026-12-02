package com.kp.artstudio;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Remuxes a single clip without re-encoding. The first frame must be an existing keyframe. */
final class VideoTrim {
    private static final int BUFFER_LIMIT = 16 * 1024 * 1024;

    static long write(Context context, Uri source, File output, long start, long end,
                      BooleanSupplier cancelled) throws IOException {
        return write(context, source, output, start, end, true, cancelled);
    }

    static long write(Context context, Uri source, File output, long start, long end,
                      boolean keepAudio, BooleanSupplier cancelled) throws IOException {
        return write(context, source, output, start, end, keepAudio, 0, cancelled);
    }

    static long write(Context context, Uri source, File output, long start, long end, boolean keepAudio,
                      int extraRotation, BooleanSupplier cancelled) throws IOException {
        if (extraRotation % 90 != 0) throw new IOException("Invalid output rotation");
        if (start < 0 || end <= start) throw new IOException("Invalid trim interval");
        MediaExtractor extractor = new MediaExtractor();
        MediaMuxer muxer = null;
        try {
            extractor.setDataSource(context, source, null);
            int count = extractor.getTrackCount();
            int video = -1, audio = -1;
            for (int i = 0; i < count; i++) {
                String mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                if (video == -1 && ("video/avc".equals(mime) || "video/hevc".equals(mime))) video = i;
                if (keepAudio && audio == -1 && "audio/mp4a-latm".equals(mime)) audio = i;
            }
            if (video < 0) throw new IOException("Select an H.264 or HEVC clip");
            extractor.selectTrack(video);
            extractor.seekTo(start, MediaExtractor.SEEK_TO_NEXT_SYNC);
            long actualStart = extractor.getSampleTime();
            if (actualStart < 0 || actualStart >= end
                    || (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) == 0) {
                throw new IOException("No keyframe inside the selected interval");
            }
            muxer = new MediaMuxer(output.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int[] tracks = new int[count];
            Arrays.fill(tracks, -1);
            MediaFormat videoFormat = extractor.getTrackFormat(video);
            tracks[video] = muxer.addTrack(videoFormat);
            int sourceRotation = videoFormat.containsKey(MediaFormat.KEY_ROTATION)
                    ? videoFormat.getInteger(MediaFormat.KEY_ROTATION) : 0;
            muxer.setOrientationHint(Math.floorMod(sourceRotation + extraRotation, 360));
            if (audio >= 0) {
                tracks[audio] = muxer.addTrack(extractor.getTrackFormat(audio));
                extractor.selectTrack(audio);
                extractor.seekTo(actualStart, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            }
            muxer.start();
            ByteBuffer buffer = ByteBuffer.allocateDirect(BUFFER_LIMIT);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean videoWritten = false;
            int idlePastEnd = 0;
            while (extractor.getSampleTrackIndex() >= 0 && idlePastEnd < 128) {
                if (cancelled.getAsBoolean()) throw new IOException("Export canceled");
                long time = extractor.getSampleTime();
                int track = extractor.getSampleTrackIndex();
                if (time >= end) {
                    idlePastEnd++;
                } else if (time >= actualStart) {
                    idlePastEnd = 0;
                    int flags = extractor.getSampleFlags();
                    if ((flags & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0) throw new IOException("Encrypted video");
                    buffer.clear();
                    int size = extractor.readSampleData(buffer, 0);
                    if (size <= 0 || size > BUFFER_LIMIT) throw new IOException("Unsupported sample size");
                    info.set(0, size, time - actualStart, (flags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
                    muxer.writeSampleData(tracks[track], buffer, info);
                    videoWritten |= track == video;
                }
                if (!extractor.advance()) break;
            }
            if (!videoWritten) throw new IOException("No video sample exported");
            muxer.stop();
            return actualStart;
        } finally {
            if (muxer != null) muxer.release();
            extractor.release();
        }
    }

    static void thumbnail(Context context, Uri source, File output, long position) throws IOException {
        android.media.MediaMetadataRetriever metadata = new android.media.MediaMetadataRetriever();
        android.graphics.Bitmap bitmap = null;
        try {
            metadata.setDataSource(context, source);
            int mode = android.media.MediaMetadataRetriever.OPTION_CLOSEST;
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                int width = Integer.parseInt(metadata.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                int height = Integer.parseInt(metadata.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                if (width < 1 || height < 1) throw new IOException("Invalid video dimensions");
                String rotation = metadata.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
                if ("90".equals(rotation) || "270".equals(rotation)) {
                    int originalWidth = width;
                    width = height;
                    height = originalWidth;
                }
                float scale = Math.min(1, 1280f / Math.max(width, height));
                bitmap = metadata.getScaledFrameAtTime(position, mode,
                        Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
            } else {
                bitmap = metadata.getFrameAtTime(position, mode);
            }
            if (bitmap == null) throw new IOException("Video frame unavailable");
            try (java.io.FileOutputStream file = new java.io.FileOutputStream(output)) {
                if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, file)) {
                    throw new IOException("Frame encoding failed");
                }
            }
        } finally {
            if (bitmap != null) bitmap.recycle();
            metadata.release();
        }
    }

    private VideoTrim() {}
}
