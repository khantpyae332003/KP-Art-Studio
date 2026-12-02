package com.kp.artstudio;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

public final class VideoActivity extends Activity {
    private static final int OPEN_CLIP = 1, SAVE_CLIP = 2, SAVE_FRAME = 3, OPEN_JOIN = 4, SAVE_JOIN = 5, OPEN_TIMELINE = 6, SAVE_TIMELINE = 7, RELINK_TIMELINE = 8;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopAtEnd = this::checkPlayback;
    private VideoView video;
    private SeekBar start, end, playhead;
    private TextView range, status;
    private Button play, export, thumbnail, cancel;
    private long thumbnailPosition;
    private final java.util.ArrayList<Uri> joinClips = new java.util.ArrayList<>();
    private Button join, timelineButton, sequenceButton;
    private boolean sequencePlaying, timelineReadOnly;
    private VideoTimeline timeline = new VideoTimeline();
    private final TimelineHistory timelineHistory = new TimelineHistory();
    private int selectedClip = -1, pendingRelink = -1;
    private Uri source;
    private int currentStart, currentEnd = -1;
    private volatile boolean cancelExport;
    private android.widget.CheckBox muteExport;
    private android.widget.Spinner rotation;
    private boolean ready, busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff121a26);
        int padding = Math.round(12 * getResources().getDisplayMetrics().density);
        root.setPadding(padding, padding, padding, padding);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                view.setPadding(padding + safe.left, padding + safe.top,
                        padding + safe.right, padding + safe.bottom);
                return insets;
            });
        }
        setContentView(root);
        root.requestApplyInsets();

        LinearLayout actions = new LinearLayout(this);
        root.addView(actions);
        button(actions, R.string.video_open, this::pickClip);
        play = button(actions, R.string.video_play, this::togglePlayback);
        export = button(actions, R.string.video_export, this::pickOutput);
        video = new VideoView(this);
        video.setContentDescription(getText(R.string.video_preview));
        root.addView(video, new LinearLayout.LayoutParams(-1, 0, 1));
        range = new TextView(this);
        range.setTextColor(Color.WHITE);
        root.addView(range);
        start = slider(root, R.string.video_start, true);
        end = slider(root, R.string.video_end, false);
        playhead = new SeekBar(this);
        playhead.setContentDescription(getText(R.string.timeline_playhead));
        root.addView(playhead);
        playhead.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { stopSequence(); video.pause(); }
            @Override public void onStopTrackingTouch(SeekBar bar) { refresh(); }
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (!fromUser || !ready || busy) return;
                int position = VideoTimeline.clampPlayhead(currentStart, currentEnd, value);
                if (position != value) bar.setProgress(position);
                video.seekTo(position);
            }
        });
        LinearLayout outputActions = new LinearLayout(this);
        root.addView(outputActions);
        join = button(outputActions, R.string.video_join, this::pickJoin);
        thumbnail = button(outputActions, R.string.video_thumbnail, this::pickThumbnail);
        cancel = button(outputActions, R.string.cancel, () -> {
            cancelExport = true;
            cancel.setEnabled(false);
        });
        LinearLayout timelineActions = new LinearLayout(this);
        root.addView(timelineActions);
        timelineButton = button(timelineActions, R.string.timeline_title, this::showTimeline);
        sequenceButton = button(timelineActions, R.string.timeline_play_all, this::playSequence);
        muteExport = new android.widget.CheckBox(this);
        muteExport.setText(R.string.video_mute_export);
        muteExport.setChecked(state != null && state.getBoolean("muteExport"));
        root.addView(muteExport);
        TextView rotationLabel = new TextView(this);
        rotationLabel.setText(R.string.video_export_rotation);
        root.addView(rotationLabel);
        rotation = new android.widget.Spinner(this);
        rotation.setContentDescription(getText(R.string.video_export_rotation));
        rotation.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"0°", "90°", "180°", "270°"}));
        rotation.setSelection(state == null ? 0 : state.getInt("rotation"));
        root.addView(rotation);
        status = new TextView(this);
        status.setTextColor(0xffa7c6ce);
        status.setText(R.string.video_keyframe);
        root.addView(status);
        try {
            timeline = VideoTimeline.decode(getPreferences(MODE_PRIVATE).getString("timeline_v1", ""));
        } catch (IOException invalid) {
            timelineReadOnly = true;
            status.setText(R.string.timeline_saved_invalid);
        }
        refresh();
        video.setOnPreparedListener(player -> {
            int duration = video.getDuration();
            if (duration <= 0) {
                stopSequence();
                status.setText(R.string.failed);
                refresh();
                return;
            }
            currentStart = Math.max(0, Math.min(currentStart, duration - 1));
            currentEnd = currentEnd < 0 ? duration : Math.min(duration, Math.max(currentStart + 1, currentEnd));
            start.setMax(duration);
            end.setMax(duration);
            playhead.setMax(duration);
            start.setProgress(currentStart);
            end.setProgress(currentEnd);
            ready = true;
            video.seekTo(currentStart);
            playhead.setProgress(currentStart);
            if (sequencePlaying) {
                video.start();
                handler.removeCallbacks(stopAtEnd);
                handler.postDelayed(stopAtEnd, 70);
            }
            refresh();
        });
        video.setOnErrorListener((player, what, extra) -> {
            ready = false;
            stopSequence();
            status.setText(R.string.failed);
            refresh();
            return true;
        });
        video.setOnCompletionListener(player -> {
            if (sequencePlaying) advanceSequence();
            else refresh();
        });
        if (state != null) {
            pendingRelink = state.getInt("pendingRelink", -1);
            selectedClip = state.getInt("selectedClip", -1);
            if (selectedClip >= timeline.size()) selectedClip = -1;
            thumbnailPosition = state.getLong("thumbnailPosition");
            java.util.ArrayList<String> pending = state.getStringArrayList("joinClips");
            if (pending != null) for (String uri : pending) joinClips.add(Uri.parse(uri));
            String uri = state.getString("source");
            if (uri != null) {
                source = Uri.parse(uri);
                currentStart = state.getInt("start");
                currentEnd = state.getInt("end", -1);
                video.setVideoURI(source);
            }
        }
    }

    private Button button(LinearLayout row, int label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private SeekBar slider(LinearLayout root, int label, boolean startHandle) {
        TextView caption = new TextView(this);
        caption.setText(label);
        root.addView(caption);
        SeekBar slider = new SeekBar(this);
        slider.setContentDescription(getText(label));
        root.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { stopSequence(); video.pause(); }
            @Override public void onStopTrackingTouch(SeekBar bar) { refresh(); }
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (!fromUser || !ready || busy) return;
                if (startHandle) currentStart = Math.min(value, currentEnd - 1);
                else currentEnd = Math.max(currentStart + 1, value);
                int applied = startHandle ? currentStart : currentEnd;
                if (applied != value) bar.setProgress(applied);
                video.seekTo(applied);
                playhead.setProgress(applied);
                refresh();
            }
        });
        return slider;
    }

    private void refresh() {
        play.setEnabled(ready && !busy);
        play.setText(video.isPlaying() ? R.string.video_pause : R.string.video_play);
        export.setEnabled(ready && !busy);
        thumbnail.setEnabled(ready && !busy);
        muteExport.setEnabled(!busy);
        join.setEnabled(!busy);
        timelineButton.setEnabled(!busy && !timelineReadOnly);
        sequenceButton.setEnabled(!busy && (sequencePlaying || timeline.size() > 0));
        sequenceButton.setText(sequencePlaying ? R.string.video_pause : R.string.timeline_play_all);
        playhead.setEnabled(ready && !busy && !sequencePlaying);
        rotation.setEnabled(ready && !busy);
        cancel.setEnabled(busy && !cancelExport);
        start.setEnabled(ready && !busy);
        end.setEnabled(ready && !busy);
        if (ready) range.setText(getString(R.string.video_range, currentStart / 1000.0, currentEnd / 1000.0));
    }

    private void checkPlayback() {
        if (!video.isPlaying()) return;
        playhead.setProgress(video.getCurrentPosition());
        if (video.getCurrentPosition() >= currentEnd) {
            if (sequencePlaying) { advanceSequence(); return; }
            video.pause();
            video.seekTo(currentStart);
            refresh();
        } else {
            handler.postDelayed(stopAtEnd, 70);
        }
    }

    private void stopSequence() {
        sequencePlaying = false;
        handler.removeCallbacks(stopAtEnd);
    }

    private void playSequence() {
        if (busy || timeline.size() == 0) return;
        if (sequencePlaying) {
            stopSequence(); video.pause(); refresh(); return;
        }
        sequencePlaying = true;
        loadTimelineClip(0);
    }

    private void advanceSequence() {
        if (!sequencePlaying) return;
        handler.removeCallbacks(stopAtEnd);
        int next = timeline.next(selectedClip);
        video.pause();
        if (next < 0) {
            stopSequence(); video.seekTo(currentStart); refresh();
        } else loadTimelineClip(next);
    }

    private void loadTimelineClip(int index) {
        VideoTimeline.Clip c = timeline.get(index);
        selectedClip = index;
        source = Uri.parse(c.uri);
        ready = false; currentStart = c.start; currentEnd = c.end;
        video.stopPlayback();
        video.setVideoURI(source);
        refresh();
    }

    private void togglePlayback() {
        if (sequencePlaying) { stopSequence(); video.pause(); refresh(); return; }
        handler.removeCallbacks(stopAtEnd);
        if (video.isPlaying()) {
            video.pause();
        } else {
            int position = video.getCurrentPosition();
            if (position < currentStart || position >= currentEnd) video.seekTo(currentStart);
            video.start();
            handler.postDelayed(stopAtEnd, 70);
        }
        refresh();
    }

    private void pickClip() {
        if (busy) return;
        stopSequence(); video.pause(); refresh();
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
                .addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, OPEN_CLIP);
    }

    private void pickOutput() {
        if (!ready || busy) return;
        stopSequence();
        video.pause();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("video/mp4")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "KP-Trim.mp4");
        startActivityForResult(intent, SAVE_CLIP);
    }

    private void pickThumbnail() {
        if (!ready || busy) return;
        stopSequence();
        thumbnailPosition = video.getCurrentPosition() * 1000L;
        video.pause();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/png")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "KP-Video-Frame.png");
        startActivityForResult(intent, SAVE_FRAME);
    }

    private void pickJoin() {
        if (busy) return;
        stopSequence(); video.pause(); refresh();
        new android.app.AlertDialog.Builder(this).setTitle(R.string.video_join)
                .setMessage(R.string.video_join_hint).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.video_open, (dialog, index) -> {
                    Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    startActivityForResult(picker, OPEN_JOIN);
                }).show();
    }

    private void collectJoin(Intent result) {
        android.content.ClipData clips = result.getClipData();
        if (clips == null || clips.getItemCount() < 2 || clips.getItemCount() > VideoJoin.MAX_CLIPS) {
            status.setText(R.string.video_join_hint);
            return;
        }
        joinClips.clear();
        for (int i = 0; i < clips.getItemCount(); i++) {
            Uri uri = clips.getItemAt(i).getUri();
            if (uri != null) joinClips.add(uri);
        }
        if (joinClips.size() < 2) {
            status.setText(R.string.video_join_hint);
            return;
        }
        showJoinOrder();
    }

    private void showJoinOrder() {
        String[] labels = new String[joinClips.size()];
        for (int i = 0; i < labels.length; i++) {
            Uri uri = joinClips.get(i);
            String name = uri.getLastPathSegment();
            try (android.database.Cursor cursor = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
            } catch (RuntimeException ignored) { }
            labels[i] = (i + 1) + ". " + (name == null ? uri.toString() : name);
        }
        new android.app.AlertDialog.Builder(this).setTitle(R.string.video_order_title)
                .setItems(labels, (dialog, index) -> showMoveClip(index))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.video_export, (dialog, index) -> {
                    video.pause();
                    Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("video/mp4")
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "KP-Joined.mp4");
                    startActivityForResult(picker, SAVE_JOIN);
                }).show();
    }

    private void showMoveClip(int index) {
        String[] positions = new String[joinClips.size()];
        for (int i = 0; i < positions.length; i++) positions[i] = Integer.toString(i + 1);
        new android.app.AlertDialog.Builder(this).setTitle(R.string.video_move_clip)
                .setSingleChoiceItems(positions, index, (dialog, destination) -> {
                    ClipOrder.move(joinClips, index, destination);
                    dialog.dismiss();
                    showJoinOrder();
                }).setNegativeButton(R.string.cancel, (dialog, which) -> showJoinOrder()).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == RELINK_TIMELINE) {
            int index = pendingRelink;
            pendingRelink = -1;
            if (result == RESULT_OK && data != null && data.getData() != null
                    && !busy && !timelineReadOnly && index >= 0 && index < timeline.size())
                relinkTimeline(index, data.getData());
            return;
        }
        if (result != RESULT_OK || data == null || busy) return;
        if (request == OPEN_TIMELINE) {
            importTimeline(data);
            return;
        }
        if (request == OPEN_JOIN) {
            collectJoin(data);
            return;
        }
        if (data.getData() == null) return;
        Uri uri = data.getData();
        if (request == OPEN_CLIP) {
            selectedClip = -1;
            source = uri;
            currentStart = 0;
            currentEnd = -1;
            ready = false;
            status.setText(R.string.video_keyframe);
            video.setVideoURI(source);
            refresh();
        } else if (request == SAVE_CLIP && source != null && currentEnd > currentStart) {
            saveOutput(uri, false, false);
        } else if (request == SAVE_FRAME && source != null) {
            saveOutput(uri, true, false);
        } else if (request == SAVE_JOIN && joinClips.size() >= 2) {
            saveOutput(uri, false, true);
        } else if (request == SAVE_TIMELINE && timeline.size() > 0) {
            saveOutput(uri, false, false, true);
        }
    }

    private void saveOutput(Uri destination, boolean frame, boolean joining) {
        saveOutput(destination, frame, joining, false);
    }

    private void saveOutput(Uri destination, boolean frame, boolean joining, boolean timelineExport) {
        java.util.List<VideoTimeline.Clip> snapshot = timeline.snapshot();
        Uri input = source;
        java.util.List<Uri> clips = joining ? new java.util.ArrayList<>(joinClips) : java.util.Collections.emptyList();
        long from = currentStart * 1000L, to = currentEnd * 1000L, frameAt = thumbnailPosition;
        if (!frame && !joining) {
            com.kp.artstudio.creative.video.VideoEngine.Timeline timeline =
                    new com.kp.artstudio.creative.video.VideoEngine.Timeline();
            com.kp.artstudio.creative.video.VideoEngine.Track track =
                    timeline.addTrack(com.kp.artstudio.creative.video.VideoEngine.TrackType.VIDEO);
            com.kp.artstudio.creative.video.VideoEngine.Clip clip =
                    new com.kp.artstudio.creative.video.VideoEngine.Clip(
                            input == null ? "source" : input.toString(), from, Math.max(1, to - from));
            clip.sourceUri = input == null ? "" : input.toString();
            track.clips.add(clip);
            if (!com.kp.artstudio.creative.video.VideoEngine.validate(timeline).isEmpty()) {
                status.setText(R.string.video_failed);
                return;
            }
        }
        boolean keepAudio = !muteExport.isChecked();
        int extraRotation = rotation.getSelectedItemPosition() * 90;
        busy = true;
        cancelExport = false;
        status.setText(R.string.working);
        refresh();
        new Thread(() -> {
            File temporary = null;
            boolean delivered = false;
            long actualStart = 0;
            try {
                temporary = File.createTempFile("video-export-", frame ? ".png" : ".mp4", getCacheDir());
                if (timelineExport) VideoTimelineExport.write(this, snapshot, temporary, keepAudio,
                        extraRotation, () -> cancelExport, completed -> runOnUiThread(() -> {
                            if (!isDestroyed() && busy && !cancelExport)
                                status.setText(getString(R.string.video_join_progress, completed,
                                        snapshot.size() == 1 ? 1 : snapshot.size() * 2));
                        }));
                else if (joining) VideoJoin.write(this, clips, temporary, keepAudio, () -> cancelExport,
                        completed -> runOnUiThread(() -> {
                            if (!isFinishing() && !isDestroyed() && busy && !cancelExport)
                                status.setText(getString(R.string.video_join_progress, completed, clips.size()));
                        }));
                else if (frame) VideoTrim.thumbnail(this, input, temporary, frameAt);
                else actualStart = VideoTrim.write(this, input, temporary, from, to, keepAudio, extraRotation, () -> cancelExport);
                if (cancelExport) throw new IOException("Export canceled");
                try (OutputStream output = getContentResolver().openOutputStream(destination, "wt")) {
                    if (output == null) throw new IOException("Unable to open video destination");
                    try (java.io.InputStream encoded = new java.io.FileInputStream(temporary)) {
                        byte[] buffer = new byte[32768];
                        int count;
                        while (!cancelExport && (count = encoded.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    if (cancelExport) throw new IOException("Export canceled");
                }
                delivered = true;
            } catch (IOException | RuntimeException failure) {
                android.util.Log.w("KPVideo", "Video trim failed: " + failure.getClass().getSimpleName());
            } finally {
                if (temporary != null) temporary.delete();
                if (!delivered) {
                    try {
                        android.provider.DocumentsContract.deleteDocument(getContentResolver(), destination);
                    } catch (IOException | RuntimeException ignored) {
                        // Some document providers cannot delete an unfinished file.
                    }
                }
            }
            final boolean success = delivered;
            final long startTime = actualStart;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                if (success) status.setText(frame || joining || timelineExport ? getString(R.string.exported)
                        : getString(R.string.video_saved, startTime / 1_000_000.0));
                else status.setText(cancelExport ? R.string.video_cancelled
                        : joining ? R.string.video_join_failed : R.string.video_failed);
                refresh();
            });
        }, "kp-video-export").start();
    }

    private void persistTimeline() {
        if (timelineReadOnly) return;
        try {
            getPreferences(MODE_PRIVATE).edit().putString("timeline_v1", timeline.encode()).apply();
        } catch (IOException invalid) { status.setText(R.string.timeline_invalid); }
    }

    private void restoreTimeline(boolean undo) {
        try {
            timeline = undo ? timelineHistory.undo(timeline) : timelineHistory.redo(timeline);
            selectedClip = -1;
            persistTimeline();
            showTimeline();
        } catch (IOException invalid) { status.setText(R.string.timeline_invalid); }
    }

    private void showTimeline() {
        if (busy || timelineReadOnly) return;
        video.pause();
        stopSequence();
        refresh();
        String[] labels = new String[timeline.size()+2];
        for (int i=0; i<timeline.size(); i++) {
            VideoTimeline.Clip c = timeline.get(i);
            labels[i] = getString(R.string.timeline_clip, i+1, c.start/1000.0, c.end/1000.0);
        }
        labels[timeline.size()] = getString(R.string.timeline_undo);
        labels[timeline.size()+1] = getString(R.string.timeline_redo);
        new android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.timeline_summary, timeline.size(), timeline.duration()/1000.0))
                .setItems(labels, (d,i) -> {
                    if (i < timeline.size()) showTimelineClip(i);
                    else restoreTimeline(i == timeline.size());
                })
                .setNeutralButton(R.string.video_open, (d,i) -> {
                    if (timeline.size() >= VideoTimeline.MAX_CLIPS) {
                        status.setText(R.string.timeline_invalid); return;
                    }
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), OPEN_TIMELINE);
                })
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.video_export, (d,i) -> {
                    if (timeline.size() == 0) return;
                    video.pause();
                    new android.app.AlertDialog.Builder(this).setMessage(R.string.timeline_limit)
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.video_export, (dialog, which) ->
                                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                    .setType("video/mp4").addCategory(Intent.CATEGORY_OPENABLE)
                                    .putExtra(Intent.EXTRA_TITLE, "KP-Timeline.mp4"), SAVE_TIMELINE)).show();
                }).show();
    }

    private void showTimelineClip(int index) {
        String[] actions = {getString(R.string.video_preview), getString(R.string.timeline_save_trim),
                getString(R.string.timeline_split), getString(R.string.timeline_up),
                getString(R.string.timeline_down), getString(R.string.timeline_remove),
                getString(R.string.timeline_duplicate), getString(R.string.timeline_relink)};
        new android.app.AlertDialog.Builder(this).setItems(actions, (d, action) -> {
            try {
                if (action == 0) {
                    loadTimelineClip(index);
                    return;
                }
                String before = timeline.encode();
                if (action == 1 || action == 2) {
                    if (!ready || selectedClip != index) {
                        status.setText(R.string.timeline_select_first); return;
                    }
                    int splitAt = video.getCurrentPosition();
                    if (action == 2 && (timeline.size() >= VideoTimeline.MAX_CLIPS
                            || splitAt <= currentStart || splitAt >= currentEnd))
                        throw new IllegalArgumentException("Invalid split");
                    timeline.trim(index, currentStart, currentEnd);
                    if (action == 2) {
                        timeline.split(index, splitAt);
                        currentEnd = timeline.get(index).end;
                        end.setProgress(currentEnd);
                        refresh();
                    }
                } else if (action == 3 && index > 0) {
                    timeline.move(index, index-1);
                    selectedClip = -1;
                } else if (action == 4 && index+1 < timeline.size()) {
                    timeline.move(index, index+1);
                    selectedClip = -1;
                } else if (action == 5) {
                    timeline.remove(index); selectedClip = -1;
                } else if (action == 6) {
                    timeline.duplicate(index);
                    selectedClip = -1;
                } else if (action == 7) {
                    pendingRelink = index;
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .setType("video/*").addCategory(Intent.CATEGORY_OPENABLE), RELINK_TIMELINE);
                    return;
                }
                timelineHistory.record(before, timeline);
                persistTimeline(); showTimeline();
            } catch (IOException | IllegalArgumentException | IllegalStateException invalid) {
                status.setText(R.string.timeline_invalid);
            }
        }).setNegativeButton(R.string.cancel, (d,i) -> showTimeline()).show();
    }

    private int readTimelineDuration(Uri uri) throws IOException {
        android.media.MediaMetadataRetriever metadata = new android.media.MediaMetadataRetriever();
        try {
            metadata.setDataSource(this, uri);
            if (!"yes".equals(metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))
                throw new IOException("No video");
            int duration = Integer.parseInt(metadata.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (duration <= 0) throw new IOException("Invalid duration");
            return duration;
        } finally { metadata.release(); }
    }

    private void relinkTimeline(int index, Uri uri) {
        VideoTimeline.Clip old = timeline.get(index);
        busy = true;
        cancelExport = false;
        status.setText(R.string.working);
        refresh();
        new Thread(() -> {
            int duration = -1;
            try {
                duration = readTimelineDuration(uri);
                if (duration < old.end || cancelExport) throw new IOException("Replacement too short or canceled");
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (IOException | RuntimeException invalid) {
                duration = -1;
                android.util.Log.w("KPVideo", "Relink rejected: " + invalid.getClass().getSimpleName());
            }
            final int length = duration;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                busy = false;
                if (length < 0 || cancelExport) {
                    status.setText(R.string.timeline_relink_failed);
                    refresh();
                    return;
                }
                try {
                    String before = timeline.encode();
                    timeline.relink(index, uri.toString(), length);
                    timelineHistory.record(before, timeline);
                    if (selectedClip == index) loadTimelineClip(index);
                    persistTimeline();
                    status.setText(R.string.timeline_relinked);
                    refresh();
                    showTimeline();
                } catch (IOException | IllegalArgumentException invalid) {
                    status.setText(R.string.timeline_relink_failed);
                    refresh();
                }
            });
        }, "kp-timeline-relink").start();
    }

    private void importTimeline(Intent data) {
        java.util.ArrayList<Uri> pending = new java.util.ArrayList<>();
        android.content.ClipData multi = data.getClipData();
        if (multi != null) {
            for (int i=0; i<multi.getItemCount(); i++) {
                Uri uri = multi.getItemAt(i).getUri();
                if (uri != null) pending.add(uri);
            }
        } else if (data.getData() != null) pending.add(data.getData());
        if (pending.isEmpty() || pending.size() + timeline.size() > VideoTimeline.MAX_CLIPS) {
            status.setText(R.string.timeline_invalid); return;
        }
        busy = true; cancelExport = false; refresh();
        status.setText(R.string.working);
        new Thread(() -> {
            java.util.ArrayList<VideoTimeline.Clip> imported = new java.util.ArrayList<>();
            try {
                for (Uri uri : pending) {
                    if (cancelExport) throw new IOException("Canceled");
                    int duration = readTimelineDuration(uri);
                    VideoTimeline.Clip clip = new VideoTimeline.Clip(uri.toString(), duration, 0, duration);
                    getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    imported.add(clip);
                }
            } catch (IOException | RuntimeException invalid) { imported.clear(); }
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                busy = false; refresh();
                if (cancelExport || imported.isEmpty()) { status.setText(R.string.timeline_invalid); return; }
                try {
                    String before = timeline.encode();
                    for (VideoTimeline.Clip c : imported) timeline.add(c);
                    timelineHistory.record(before, timeline);
                    persistTimeline(); showTimeline();
                } catch (IOException invalid) { status.setText(R.string.timeline_invalid); }
            });
        }, "kp-timeline-import").start();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (source != null) state.putString("source", source.toString());
        state.putInt("selectedClip", selectedClip);
        state.putInt("pendingRelink", pendingRelink);
        state.putInt("start", currentStart);
        state.putInt("end", currentEnd);
        state.putLong("thumbnailPosition", thumbnailPosition);
        state.putBoolean("muteExport", muteExport.isChecked());
        state.putInt("rotation", rotation.getSelectedItemPosition());
        java.util.ArrayList<String> pending = new java.util.ArrayList<>();
        for (Uri clip : joinClips) pending.add(clip.toString());
        state.putStringArrayList("joinClips", pending);
    }

    @Override protected void onPause() {
        stopSequence();
        video.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopSequence();
        cancelExport = true;
        super.onDestroy();
    }
}
