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
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

final class VideoJoin {
    static final int MAX_CLIPS = 8;
    private static final int BUFFER_SIZE = 16 * 1024 * 1024;

    static void write(Context context, List<Uri> clips, File output, boolean keepAudio,
                      BooleanSupplier cancelled) throws IOException {
        write(context, clips, output, keepAudio, cancelled, completed -> {});
    }

    static void write(Context context, List<Uri> clips, File output, boolean keepAudio,
                      BooleanSupplier cancelled, java.util.function.IntConsumer completed) throws IOException {
        if (clips.size() < 2 || clips.size() > MAX_CLIPS) throw new IOException("Invalid number of clips");
        MediaMuxer muxer = new MediaMuxer(output.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        try {
            MediaFormat expectedVideo = null, expectedAudio = null;
            int videoOutput = -1, audioOutput = -1;
            ByteBuffer buffer = ByteBuffer.allocateDirect(BUFFER_SIZE);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long offset = 0;
            for (int clip = 0; clip < clips.size(); clip++) {
                if (cancelled.getAsBoolean()) throw new IOException("Canceled");
                MediaExtractor reader = new MediaExtractor();
                try {
                    reader.setDataSource(context, clips.get(clip), null);
                    int video = find(reader, "video/avc");
                    int audio = keepAudio ? find(reader, "audio/mp4a-latm") : -1;
                    if (video < 0) throw new IOException("An H.264 track is required");
                    MediaFormat videoFormat = reader.getTrackFormat(video);
                    MediaFormat audioFormat = audio < 0 ? null : reader.getTrackFormat(audio);
                    if (clip == 0) {
                        expectedVideo = videoFormat;
                        expectedAudio = audioFormat;
                        videoOutput = muxer.addTrack(videoFormat);
                        if (audioFormat != null) audioOutput = muxer.addTrack(audioFormat);
                        muxer.setOrientationHint(integer(videoFormat, MediaFormat.KEY_ROTATION));
                        muxer.start();
                    } else if (!compatible(expectedVideo, videoFormat, MediaFormat.KEY_WIDTH,
                            MediaFormat.KEY_HEIGHT, MediaFormat.KEY_ROTATION)
                            || !compatible(expectedAudio, audioFormat, MediaFormat.KEY_CHANNEL_COUNT,
                            MediaFormat.KEY_SAMPLE_RATE)) {
                        throw new IOException("Clip formats do not match");
                    }
                    reader.selectTrack(video);
                    if (audio >= 0) reader.selectTrack(audio);
                    // AAC priming can have a legitimate negative timestamp on MP4 inputs.
                    while (audio >= 0 && reader.getSampleTrackIndex() == audio && reader.getSampleTime() < 0) {
                        reader.advance();
                    }
                    if (reader.getSampleTrackIndex() < 0) throw new IOException("Empty clip");
                    long first = reader.getSampleTime(), last = 0;
                    boolean videoWritten = false;
                    while (reader.getSampleTrackIndex() >= 0) {
                        if (cancelled.getAsBoolean()) throw new IOException("Canceled");
                        int flags = reader.getSampleFlags();
                        if ((flags & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0) throw new IOException("Encrypted clip");
                        boolean isVideo = reader.getSampleTrackIndex() == video;
                        boolean keyframe = (flags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0;
                        if (isVideo && !videoWritten && !keyframe) throw new IOException("Clip starts without a sync frame");
                        buffer.clear();
                        int bytes = reader.readSampleData(buffer, 0);
                        if (bytes <= 0 || bytes > BUFFER_SIZE) throw new IOException("Invalid sample");
                        long time = reader.getSampleTime() - first;
                        if (time < 0) throw new IOException("Invalid timestamps");
                        info.set(0, bytes, offset + time, keyframe ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
                        muxer.writeSampleData(isVideo ? videoOutput : audioOutput, buffer, info);
                        videoWritten |= isVideo;
                        last = Math.max(last, time);
                        if (!reader.advance()) break;
                    }
                    if (!videoWritten) throw new IOException("Empty video track");
                    long frameTime = 1_000_000L / Math.max(1, integer(videoFormat, MediaFormat.KEY_FRAME_RATE));
                    if (!videoFormat.containsKey(MediaFormat.KEY_FRAME_RATE)) frameTime = 33_333;
                    offset += Math.max(last + frameTime, Math.max(duration(videoFormat), duration(audioFormat)));
                    completed.accept(clip + 1);
                } finally {
                    reader.release();
                }
            }
            if (cancelled.getAsBoolean()) throw new IOException("Canceled");
            muxer.stop();
        } finally {
            muxer.release();
        }
    }

    private static int find(MediaExtractor extractor, String mime) {
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            if (mime.equals(extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME))) return i;
        }
        return -1;
    }

    private static int integer(MediaFormat format, String key) {
        return format.containsKey(key) ? format.getInteger(key) : 0;
    }

    private static long duration(MediaFormat format) {
        return format != null && format.containsKey(MediaFormat.KEY_DURATION)
                ? format.getLong(MediaFormat.KEY_DURATION) : 0;
    }

    private static boolean compatible(MediaFormat expected, MediaFormat actual, String... keys) {
        if (expected == null || actual == null) return expected == actual;
        for (String key : keys) if (integer(expected, key) != integer(actual, key)) return false;
        for (int i = 0; i < 3; i++) {
            String key = "csd-" + i;
            if (!Objects.equals(expected.getByteBuffer(key), actual.getByteBuffer(key))) return false;
        }
        return true;
    }

    private VideoJoin() {}
}
