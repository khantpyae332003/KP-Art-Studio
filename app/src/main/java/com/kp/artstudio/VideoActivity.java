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
    private static final int OPEN_CLIP = 1, SAVE_CLIP = 2, SAVE_FRAME = 3, OPEN_JOIN = 4, SAVE_JOIN = 5;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopAtEnd = this::checkPlayback;
    private VideoView video;
    private SeekBar start, end;
    private TextView range, status;
    private Button play, export, thumbnail, cancel;
    private long thumbnailPosition;
    private final java.util.ArrayList<Uri> joinClips = new java.util.ArrayList<>();
    private Button join;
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
        LinearLayout outputActions = new LinearLayout(this);
        root.addView(outputActions);
        join = button(outputActions, R.string.video_join, this::pickJoin);
        thumbnail = button(outputActions, R.string.video_thumbnail, this::pickThumbnail);
        cancel = button(outputActions, R.string.cancel, () -> {
            cancelExport = true;
            cancel.setEnabled(false);
        });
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
        refresh();
        video.setOnPreparedListener(player -> {
            int duration = video.getDuration();
            if (duration <= 0) {
                status.setText(R.string.failed);
                return;
            }
            currentStart = Math.max(0, Math.min(currentStart, duration - 1));
            currentEnd = currentEnd < 0 ? duration : Math.min(duration, Math.max(currentStart + 1, currentEnd));
            start.setMax(duration);
            end.setMax(duration);
            start.setProgress(currentStart);
            end.setProgress(currentEnd);
            ready = true;
            video.seekTo(currentStart);
            refresh();
        });
        video.setOnErrorListener((player, what, extra) -> {
            ready = false;
            status.setText(R.string.failed);
            refresh();
            return true;
        });
        video.setOnCompletionListener(player -> refresh());
        if (state != null) {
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
            @Override public void onStartTrackingTouch(SeekBar bar) { video.pause(); }
            @Override public void onStopTrackingTouch(SeekBar bar) { refresh(); }
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (!fromUser || !ready || busy) return;
                if (startHandle) currentStart = Math.min(value, currentEnd - 1);
                else currentEnd = Math.max(currentStart + 1, value);
                int applied = startHandle ? currentStart : currentEnd;
                if (applied != value) bar.setProgress(applied);
                video.seekTo(applied);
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
        rotation.setEnabled(ready && !busy);
        cancel.setEnabled(busy && !cancelExport);
        start.setEnabled(ready && !busy);
        end.setEnabled(ready && !busy);
        if (ready) range.setText(getString(R.string.video_range, currentStart / 1000.0, currentEnd / 1000.0));
    }

    private void checkPlayback() {
        if (!video.isPlaying()) return;
        if (video.getCurrentPosition() >= currentEnd) {
            video.pause();
            video.seekTo(currentStart);
            refresh();
        } else {
            handler.postDelayed(stopAtEnd, 70);
        }
    }

    private void togglePlayback() {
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
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
                .addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, OPEN_CLIP);
    }

    private void pickOutput() {
        if (!ready || busy) return;
        video.pause();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("video/mp4")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "KP-Trim.mp4");
        startActivityForResult(intent, SAVE_CLIP);
    }

    private void pickThumbnail() {
        if (!ready || busy) return;
        thumbnailPosition = video.getCurrentPosition() * 1000L;
        video.pause();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/png")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "KP-Video-Frame.png");
        startActivityForResult(intent, SAVE_FRAME);
    }

    private void pickJoin() {
        if (busy) return;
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
        if (result != RESULT_OK || data == null || busy) return;
        if (request == OPEN_JOIN) {
            collectJoin(data);
            return;
        }
        if (data.getData() == null) return;
        Uri uri = data.getData();
        if (request == OPEN_CLIP) {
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
        }
    }

    private void saveOutput(Uri destination, boolean frame, boolean joining) {
        Uri input = source;
        java.util.List<Uri> clips = joining ? new java.util.ArrayList<>(joinClips) : java.util.Collections.emptyList();
        long from = currentStart * 1000L, to = currentEnd * 1000L, frameAt = thumbnailPosition;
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
                if (joining) VideoJoin.write(this, clips, temporary, keepAudio, () -> cancelExport,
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
                if (success) status.setText(frame || joining ? getString(R.string.exported)
                        : getString(R.string.video_saved, startTime / 1_000_000.0));
                else status.setText(cancelExport ? R.string.video_cancelled
                        : joining ? R.string.video_join_failed : R.string.video_failed);
                refresh();
            });
        }, "kp-video-export").start();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (source != null) state.putString("source", source.toString());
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
        handler.removeCallbacks(stopAtEnd);
        video.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        cancelExport = true;
        super.onDestroy();
    }
}
