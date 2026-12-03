package com.kp.artstudio;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The photo editor: canvas, top bar, tool panels and the bottom tool bar. */
public class EditorActivity extends Activity implements EditorView.Listener {
    static final String EXTRA_FILE = "com.kp.artstudio.FILE";
    static final String EXTRA_BLANK_W = "com.kp.artstudio.BLANK_W";
    static final String EXTRA_BLANK_H = "com.kp.artstudio.BLANK_H";
    static final String EXTRA_BLANK_COLOR = "com.kp.artstudio.BLANK_COLOR";

    private static final int REQ_EXPORT = 21, REQ_STICKER = 22, REQ_PERMISSION = 23;
    private static final int TOOL_NONE = -1, TOOL_CROP = 0, TOOL_TRANSFORM = 1, TOOL_ADJUST = 2, TOOL_EFFECTS = 3,
            TOOL_TEXT = 4, TOOL_STICKER = 5, TOOL_DRAW = 6, TOOL_FRAME = 7, TOOL_LAYERS = 8, TOOL_FIT = 9;

    private EditorView canvas;
    private LinearLayout panel;
    private final LinearLayout[] tabs = new LinearLayout[9];
    private FrameLayout busyView;
    private ImageView undoButton, redoButton;

    private Bitmap base, small;
    private final ArrayList<Layer> layers = new ArrayList<>();
    private final History history = new History();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Object previewLock = new Object();
    private Runnable pendingPreview;
    private boolean drainScheduled;
    private volatile int previewToken;

    private int tool = TOOL_NONE;
    private Runnable cancelAction;
    private boolean busy;
    private boolean exportPng = true;
    private int exportQuality = 95;
    private boolean pendingShareAfterPermission;
    private int drawCount;

    // per-tool state
    private final int[] adjustValues = new int[Filters.ADJUST_COUNT];
    private int adjustIndex;
    private int effectIndex;
    private int effectIntensity = 100;
    private int straightenDeg;
    private float fitRatio = 1f;
    private boolean fitBlur = true;
    private int fitColor = Color.WHITE;
    private int frameStyle = 1, frameWidth = 30, frameColor = Color.WHITE, frameRadius = 0;
    private Bitmap frameSource;
    private int textSection = 0;

    private int dp(float v) { return Ui.dp(this, v); }

    // =====================================================================================  lifecycle
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);
        Ui.setupWindow(this, root);

        LinearLayout top = Ui.row(this);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        Ui.add(top, Ui.iconButton(this, Icons.BACK, getString(R.string.back), v -> onBackPressed()), 2);
        TextView title = Ui.bold(this, getString(R.string.app_name), 15, Ui.TEXT);
        title.setSingleLine(true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        undoButton = Ui.iconButton(this, Icons.UNDO, getString(R.string.undo), v -> undo());
        redoButton = Ui.iconButton(this, Icons.REDO, getString(R.string.redo), v -> redo());
        ImageView compare = Ui.iconButton(this, Icons.COMPARE, getString(R.string.compare), null);
        compare.setOnTouchListener(this::onCompareTouch);
        Ui.add(top, undoButton, 2);
        Ui.add(top, redoButton, 2);
        Ui.add(top, compare, 2);
        Ui.add(top, Ui.pill(this, getString(R.string.save), true, v -> exportMenu()), 2);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout stage = new FrameLayout(this);
        canvas = new EditorView(this);
        canvas.setListener(this);
        stage.addView(canvas, new FrameLayout.LayoutParams(-1, -1));
        busyView = Ui.busyOverlay(this);
        stage.addView(busyView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        panel = Ui.column(this);
        panel.setBackground(Ui.round(Ui.SURFACE, dp(18)));
        panel.setPadding(0, dp(4), 0, dp(6));
        panel.setVisibility(View.GONE);
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(dp(4), dp(4), dp(4), dp(2));
        int[] icons = {Icons.CROP, Icons.TOOLS, Icons.ADJUST, Icons.EFFECTS, Icons.TEXT, Icons.STICKER, Icons.DRAW, Icons.FRAME, Icons.LAYERS};
        int[] labels = {R.string.tool_crop, R.string.tool_tools, R.string.tool_adjust, R.string.tool_effects, R.string.tool_text,
                R.string.tool_sticker, R.string.tool_draw, R.string.tool_frame, R.string.tool_layers};
        for (int i = 0; i < tabs.length; i++) {
            final int id = i;
            tabs[i] = Ui.toolTab(this, icons[i], getString(labels[i]), v -> onTab(id));
            bar.addView(tabs[i]);
        }
        HorizontalScrollView barScroll = Ui.hscroll(this, bar);
        barScroll.setBackgroundColor(Ui.BG);
        root.addView(barScroll, new LinearLayout.LayoutParams(-1, -2));

        updateUndo();
        loadInput();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }

    private boolean onCompareTouch(View v, MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            canvas.setComparing(true);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            canvas.setComparing(false);
            if (a == MotionEvent.ACTION_UP) v.performClick();
        }
        return true;
    }

    private void loadInput() {
        Intent in = getIntent();
        setBusy(true);
        worker.execute(() -> {
            Bitmap b = null;
            try {
                String file = in.getStringExtra(EXTRA_FILE);
                if (file != null) {
                    b = BitmapFactory.decodeFile(file);
                    if (b != null) b = Filters.scaleToMax(b, Filters.MAX_SIDE);
                } else if (in.getData() != null) {
                    b = ImageIO.decode(this, in.getData(), Filters.MAX_SIDE);
                } else {
                    int w = in.getIntExtra(EXTRA_BLANK_W, 1080), h = in.getIntExtra(EXTRA_BLANK_H, 1080);
                    b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    b.eraseColor(in.getIntExtra(EXTRA_BLANK_COLOR, Color.WHITE));
                }
                if (b != null && b.getConfig() != Bitmap.Config.ARGB_8888) b = b.copy(Bitmap.Config.ARGB_8888, false);
            } catch (Throwable t) {
                b = null;
            }
            final Bitmap result = b;
            main.post(() -> {
                setBusy(false);
                if (result == null) {
                    Ui.toast(this, R.string.open_failed);
                    finish();
                    return;
                }
                base = result;
                canvas.setOriginal(result);
                refreshSmall();
                canvas.setImage(base, layers);
                updateUndo();
            });
        });
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (busy) return;
        if (tool != TOOL_NONE) { cancelTool(); return; }
        if (history.canUndo() || !layers.isEmpty()) {
            Ui.dialog(this).setTitle(R.string.discard_title).setMessage(R.string.discard_message)
                    .setNegativeButton(R.string.keep_editing, null)
                    .setPositiveButton(R.string.discard, (d, w) -> finish()).show();
            return;
        }
        super.onBackPressed();
    }

    // =====================================================================================  state & history
    private void refreshSmall() {
        small = Filters.scaleToMax(base, 720);
    }

    private void setBusy(boolean on) {
        busy = on;
        busyView.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void updateUndo() {
        undoButton.setAlpha(history.canUndo() ? 1f : 0.35f);
        redoButton.setAlpha(history.canRedo() ? 1f : 0.35f);
    }

    private void checkpoint() {
        if (base == null) return;
        history.push(new History.State(base, layers), base);
        updateUndo();
    }

    /** Replaces the photo; m (may be null) maps old image coordinates to new so layers follow. */
    private void setBase(Bitmap next, Matrix m) {
        base = next;
        for (Layer l : layers) {
            if (m != null) l.applyMatrix(m);
            if (l instanceof DrawLayer) ((DrawLayer) l).setSize(next.getWidth(), next.getHeight());
        }
        refreshSmall();
        canvas.setImage(base, layers);
        updateUndo();
    }

    private boolean previewTool() {
        return tool == TOOL_CROP || tool == TOOL_TRANSFORM || tool == TOOL_ADJUST || tool == TOOL_EFFECTS || tool == TOOL_FRAME || tool == TOOL_FIT;
    }

    private void undo() {
        if (busy || base == null) return;
        if (previewTool()) cancelTool();
        History.State s = history.undo(new History.State(base, layers));
        if (s != null) restore(s); else Ui.toast(this, R.string.nothing_to_undo);
    }

    private void redo() {
        if (busy || base == null) return;
        if (previewTool()) cancelTool();
        History.State s = history.redo(new History.State(base, layers));
        if (s != null) restore(s);
    }

    private void restore(History.State s) {
        Layer sel = canvas.getSelected();
        long selId = sel == null ? -1 : sel.id;
        long drawId = canvas.drawTarget == null ? -1 : canvas.drawTarget.id;
        boolean sizeChanged = base.getWidth() != s.base.getWidth() || base.getHeight() != s.base.getHeight();
        base = s.base;
        layers.clear();
        layers.addAll(s.layers);
        refreshSmall();
        canvas.setImage(base, layers);
        canvas.drawTarget = null;
        for (Layer l : layers) {
            if (l.id == drawId && l instanceof DrawLayer) canvas.drawTarget = (DrawLayer) l;
        }
        if (tool == TOOL_DRAW && canvas.drawTarget == null) closeTool();
        Layer found = null;
        for (Layer l : layers) if (l.id == selId) found = l;
        canvas.select(found);
        if (sizeChanged) canvas.setCropRatio(0);
        refreshLayerPanel();
        updateUndo();
    }

    // =====================================================================================  preview / heavy work
    interface Job {
        Bitmap run() throws Exception;
    }

    /** Coalescing live preview: only the newest request is computed. */
    private void schedulePreview(Job job, boolean hideLayers) {
        final int token = ++previewToken;
        final float f = base.getWidth() / (float) small.getWidth();
        Runnable r = () -> {
            Bitmap b;
            try { b = job.run(); } catch (Throwable t) { return; }
            final Bitmap res = b;
            main.post(() -> {
                if (token != previewToken || tool == TOOL_NONE || res == null) return;
                canvas.setPreview(res, Math.round(res.getWidth() * f), Math.round(res.getHeight() * f), hideLayers);
            });
        };
        synchronized (previewLock) {
            pendingPreview = r;
            if (drainScheduled) return;
            drainScheduled = true;
        }
        worker.execute(() -> {
            while (true) {
                Runnable next;
                synchronized (previewLock) {
                    next = pendingPreview;
                    pendingPreview = null;
                    if (next == null) { drainScheduled = false; return; }
                }
                next.run();
            }
        });
    }

    private void clearPreview() {
        previewToken++;
        canvas.clearPreview();
    }

    private void runHeavy(Job job, Consumer<Bitmap> done) {
        setBusy(true);
        worker.execute(() -> {
            Bitmap r;
            try { r = job.run(); } catch (Throwable t) { r = null; }
            final Bitmap res = r;
            main.post(() -> {
                setBusy(false);
                if (res == null) Ui.toast(this, R.string.processing_failed); else done.accept(res);
            });
        });
    }

    /** Photo + all visible layers rendered at full size. Runs on the UI thread (drawing only). */
    private Bitmap flatten(boolean opaque) {
        Bitmap out = Bitmap.createBitmap(base.getWidth(), base.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if (opaque) c.drawColor(Color.WHITE);
        c.drawBitmap(base, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        for (Layer l : layers) l.draw(c);
        return out;
    }

    /** Photo + layers rendered at preview size. */
    private Bitmap flattenSmall() {
        Bitmap out = Bitmap.createBitmap(small.getWidth(), small.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(small, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        float k = small.getWidth() / (float) base.getWidth();
        c.scale(k, k);
        for (Layer l : layers) l.draw(c);
        return out;
    }

    // =====================================================================================  tool panel plumbing
    private void onTab(int id) {
        if (busy || base == null) return;
        int target = id;
        boolean same = tool == id || (id == TOOL_TRANSFORM && tool == TOOL_FIT);
        cancelTool();
        if (same) return;
        switch (target) {
            case TOOL_CROP: openCrop(); break;
            case TOOL_TRANSFORM: openTransform(); break;
            case TOOL_ADJUST: openAdjust(); break;
            case TOOL_EFFECTS: openEffects(); break;
            case TOOL_TEXT: openText(); break;
            case TOOL_STICKER: openSticker(); break;
            case TOOL_DRAW: openDraw(); break;
            case TOOL_FRAME: openFrame(); break;
            case TOOL_LAYERS: openLayers(); break;
            default: break;
        }
    }

    /** Shows the panel with a header (cancel, title, apply/done) and returns its content area. */
    private LinearLayout openPanel(int id, int title, Runnable onApply, Runnable onCancel) {
        tool = id;
        cancelAction = onCancel;
        panel.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.setPadding(dp(6), 0, dp(6), 0);
        if (onApply != null) {
            ImageView close = Ui.iconButton(this, Icons.CLOSE, getString(R.string.cancel), v -> cancelTool());
            close.setBackground(null);
            head.addView(close, new LinearLayout.LayoutParams(dp(40), dp(40)));
        }
        TextView t = Ui.bold(this, getString(title), 14, Ui.TEXT);
        t.setGravity(onApply != null ? Gravity.CENTER : Gravity.START);
        t.setPadding(dp(8), 0, 0, 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (onApply != null) {
            ImageView ok = Ui.iconButton(this, Icons.CHECK, getString(R.string.apply), v -> { if (!busy) onApply.run(); });
            ok.setBackground(null);
            ((Icons) ok.getDrawable()).setColor(Ui.ACCENT2);
            head.addView(ok, new LinearLayout.LayoutParams(dp(40), dp(40)));
        } else {
            head.addView(Ui.pill(this, getString(R.string.done), false, v -> closeTool()));
        }
        panel.addView(head, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout content = Ui.column(this);
        panel.addView(content, new LinearLayout.LayoutParams(-1, -2));
        panel.setVisibility(View.VISIBLE);
        int tabIndex = id == TOOL_FIT ? TOOL_TRANSFORM : id;
        for (int i = 0; i < tabs.length; i++) Ui.setTabActive(tabs[i], i == tabIndex);
        return content;
    }

    private void closeTool() {
        tool = TOOL_NONE;
        cancelAction = null;
        frameSource = null;
        panel.removeAllViews();
        panel.setVisibility(View.GONE);
        clearPreview();
        canvas.drawTarget = null;
        canvas.setMode(EditorView.MODE_LAYERS);
        for (LinearLayout t : tabs) Ui.setTabActive(t, false);
    }

    private void cancelTool() {
        Runnable c = cancelAction;
        cancelAction = null;
        if (c != null) c.run();
        if (tool != TOOL_NONE) closeTool();
    }

    private HorizontalScrollView chipGroup(String[] labels, int selected, IntConsumer pick) {
        LinearLayout r = Ui.row(this);
        r.setPadding(dp(8), dp(2), dp(8), dp(2));
        TextView[] chips = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            chips[i] = Ui.chip(this, labels[i], i == selected, v -> {
                for (int j = 0; j < chips.length; j++) Ui.setChipSelected(this, chips[j], j == idx);
                pick.accept(idx);
            });
            Ui.add(r, chips[i], 3);
        }
        return Ui.hscroll(this, r);
    }

    private HorizontalScrollView actionRow(Object... labelsAndActions) {
        LinearLayout r = Ui.row(this);
        r.setPadding(dp(8), dp(2), dp(8), dp(2));
        for (int i = 0; i + 1 < labelsAndActions.length; i += 2) {
            Runnable a = (Runnable) labelsAndActions[i + 1];
            Ui.add(r, Ui.pill(this, (String) labelsAndActions[i], false, v -> { if (!busy) a.run(); }), 3);
        }
        return Ui.hscroll(this, r);
    }

    // =====================================================================================  crop
    private void openCrop() {
        LinearLayout c = openPanel(TOOL_CROP, R.string.tool_crop, this::applyCrop, null);
        canvas.setMode(EditorView.MODE_CROP);
        canvas.setCropRatio(0);
        final float[] ratios = {0f, base.getWidth() / (float) base.getHeight(), 1f, 4f / 5f, 3f / 4f, 2f / 3f, 9f / 16f, 16f / 9f, 3f / 2f};
        String[] names = {getString(R.string.free), getString(R.string.original), "1:1", "4:5", "3:4", "2:3", "9:16", "16:9", "3:2"};
        c.addView(chipGroup(names, 0, i -> canvas.setCropRatio(ratios[i])));
        TextView hint = Ui.text(this, getString(R.string.crop_hint), 12, Ui.MUTED);
        hint.setPadding(dp(14), dp(4), dp(14), dp(4));
        c.addView(hint);
    }

    private void applyCrop() {
        int l = Math.round(canvas.crop.left), t = Math.round(canvas.crop.top), r = Math.round(canvas.crop.right), b = Math.round(canvas.crop.bottom);
        if (l <= 0 && t <= 0 && r >= base.getWidth() && b >= base.getHeight()) { closeTool(); return; }
        checkpoint();
        Filters.Geo g = Filters.crop(base, l, t, r, b);
        setBase(g.bitmap, g.matrix);
        closeTool();
    }

    // =====================================================================================  transform tools
    private void openTransform() {
        straightenDeg = 0;
        LinearLayout c = openPanel(TOOL_TRANSFORM, R.string.tool_tools, this::applyStraighten, this::clearPreview);
        canvas.setMode(EditorView.MODE_VIEW);
        LinearLayout[] sliderHolder = new LinearLayout[1];
        c.addView(actionRow(
                getString(R.string.rotate_left), (Runnable) () -> { resetStraighten(sliderHolder[0]); geometry(Filters.rotate90(base, false)); },
                getString(R.string.rotate_right), (Runnable) () -> { resetStraighten(sliderHolder[0]); geometry(Filters.rotate90(base, true)); },
                getString(R.string.flip_horizontal), (Runnable) () -> { resetStraighten(sliderHolder[0]); geometry(Filters.flip(base, true)); },
                getString(R.string.flip_vertical), (Runnable) () -> { resetStraighten(sliderHolder[0]); geometry(Filters.flip(base, false)); },
                getString(R.string.resize), (Runnable) this::resizeDialog,
                getString(R.string.fit), (Runnable) () -> { cancelTool(); openFit(); }));
        sliderHolder[0] = Ui.slider(this, getString(R.string.straighten), -45, 45, 0, (v, user) -> {
            if (!user) return;
            straightenDeg = v;
            if (v == 0) { clearPreview(); return; }
            Bitmap s = small;
            schedulePreview(() -> Filters.straighten(s, v).bitmap, true);
        }, null);
        c.addView(sliderHolder[0]);
    }

    private void resetStraighten(LinearLayout slider) {
        straightenDeg = 0;
        if (slider != null) Ui.seekOf(slider).setProgress(0);
        clearPreview();
    }

    private void geometry(Filters.Geo g) {
        checkpoint();
        setBase(g.bitmap, g.matrix);
    }

    private void applyStraighten() {
        if (straightenDeg == 0) { closeTool(); return; }
        final int deg = straightenDeg;
        final Bitmap src = base;
        runHeavy(() -> Filters.straighten(src, deg).bitmap, b -> {
            checkpoint();
            setBase(b, Filters.straightenMatrix(src.getWidth(), src.getHeight(), deg));
            closeTool();
        });
    }

    private void resizeDialog() {
        LinearLayout box = Ui.column(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView info = Ui.text(this, getString(R.string.current_size, base.getWidth(), base.getHeight()), 13, Ui.MUTED);
        box.addView(info);
        EditText w = new EditText(this), h = new EditText(this);
        w.setInputType(InputType.TYPE_CLASS_NUMBER);
        h.setInputType(InputType.TYPE_CLASS_NUMBER);
        w.setHint(R.string.width);
        h.setHint(R.string.height);
        w.setText(String.valueOf(base.getWidth()));
        h.setText(String.valueOf(base.getHeight()));
        w.setTextColor(Ui.TEXT);
        h.setTextColor(Ui.TEXT);
        CheckBox keep = new CheckBox(this);
        keep.setText(R.string.keep_ratio);
        keep.setTextColor(Ui.TEXT);
        keep.setChecked(true);
        final float ratio = base.getWidth() / (float) base.getHeight();
        final boolean[] guard = {false};
        w.addTextChangedListener(new SimpleWatcher(() -> {
            if (guard[0] || !keep.isChecked()) return;
            int v = parse(w);
            if (v <= 0) return;
            guard[0] = true; h.setText(String.valueOf(Math.max(1, Math.round(v / ratio)))); guard[0] = false;
        }));
        h.addTextChangedListener(new SimpleWatcher(() -> {
            if (guard[0] || !keep.isChecked()) return;
            int v = parse(h);
            if (v <= 0) return;
            guard[0] = true; w.setText(String.valueOf(Math.max(1, Math.round(v * ratio)))); guard[0] = false;
        }));
        box.addView(w);
        box.addView(h);
        box.addView(keep);
        LinearLayout quick = Ui.row(this);
        int[] pct = {25, 50, 75};
        for (int p : pct) {
            Ui.add(quick, Ui.chip(this, p + "%", false, v -> {
                guard[0] = true;
                w.setText(String.valueOf(Math.max(1, base.getWidth() * p / 100)));
                h.setText(String.valueOf(Math.max(1, base.getHeight() * p / 100)));
                guard[0] = false;
            }), 3);
        }
        box.addView(quick);
        Ui.dialog(this).setTitle(R.string.resize).setView(box).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (d, which) -> {
                    int nw = parse(w), nh = parse(h);
                    if (nw < 8 || nh < 8 || nw > Filters.MAX_SIDE || nh > Filters.MAX_SIDE) {
                        Ui.toast(this, getString(R.string.size_limit, Filters.MAX_SIDE));
                        return;
                    }
                    if (nw == base.getWidth() && nh == base.getHeight()) return;
                    geometry(Filters.resize(base, nw, nh));
                }).show();
    }

    private static int parse(EditText e) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (Exception x) { return -1; }
    }

    static final class SimpleWatcher implements android.text.TextWatcher {
        private final Runnable r;
        SimpleWatcher(Runnable r) { this.r = r; }
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void afterTextChanged(android.text.Editable s) { r.run(); }
    }

    // =====================================================================================  fit
    private void openFit() {
        LinearLayout c = openPanel(TOOL_FIT, R.string.fit, this::applyFit, this::clearPreview);
        canvas.setMode(EditorView.MODE_VIEW);
        final float[] ratios = {1f, 4f / 5f, 9f / 16f, 16f / 9f, 3f / 4f};
        String[] names = {"1:1", "4:5", "9:16", "16:9", "3:4"};
        fitRatio = 1f;
        c.addView(chipGroup(names, 0, i -> { fitRatio = ratios[i]; previewFit(); }));
        c.addView(chipGroup(new String[]{getString(R.string.blur_background), getString(R.string.colour_background)}, fitBlur ? 0 : 1,
                i -> { fitBlur = i == 0; previewFit(); }));
        c.addView(Ui.palette(this, fitColor, col -> { fitColor = col; fitBlur = false; previewFit(); }));
        previewFit();
    }

    private void previewFit() {
        Bitmap s = flattenSmall();
        float r = fitRatio;
        boolean bl = fitBlur;
        int col = fitColor;
        schedulePreview(() -> Filters.fit(s, r, bl, col).bitmap, true);
    }

    private void applyFit() {
        final float r = fitRatio;
        final boolean bl = fitBlur;
        final int col = fitColor;
        final Bitmap src = base;
        runHeavy(() -> {
            Filters.Geo g = Filters.fit(src, r, bl, col);
            pendingGeoMatrix = g.matrix;
            return g.bitmap;
        }, b -> {
            checkpoint();
            setBase(b, pendingGeoMatrix);
            closeTool();
        });
    }

    private volatile Matrix pendingGeoMatrix;

    // =====================================================================================  adjust
    private void openAdjust() {
        java.util.Arrays.fill(adjustValues, 0);
        adjustIndex = 0;
        LinearLayout c = openPanel(TOOL_ADJUST, R.string.tool_adjust, this::applyAdjust, this::clearPreview);
        canvas.setMode(EditorView.MODE_VIEW);
        LinearLayout holder = Ui.column(this);
        String[] names = adjustNames();
        c.addView(holder);
        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            holder.removeAllViews();
            final int i = adjustIndex;
            holder.addView(Ui.slider(this, names[i], Filters.adjustMin(i), 100, adjustValues[i], (v, user) -> {
                if (!user) return;
                adjustValues[i] = v;
                previewAdjust();
            }, null));
        };
        build[0].run();
        String[] withReset = java.util.Arrays.copyOf(names, names.length + 1);
        withReset[names.length] = getString(R.string.reset);
        c.addView(chipGroup(withReset, 0, i -> {
            if (i == names.length) {
                java.util.Arrays.fill(adjustValues, 0);
                clearPreview();
            } else {
                adjustIndex = i;
            }
            build[0].run();
        }));
    }

    private String[] adjustNames() {
        return new String[]{getString(R.string.adj_brightness), getString(R.string.adj_contrast), getString(R.string.adj_saturation),
                getString(R.string.adj_exposure), getString(R.string.adj_warmth), getString(R.string.adj_tint),
                getString(R.string.adj_highlights), getString(R.string.adj_shadows), getString(R.string.adj_fade),
                getString(R.string.adj_vignette), getString(R.string.adj_sharpen), getString(R.string.adj_blur)};
    }

    private void previewAdjust() {
        final int[] v = adjustValues.clone();
        final Bitmap s = small;
        if (Filters.isNeutral(v)) { clearPreview(); return; }
        schedulePreview(() -> Filters.adjust(s, v), false);
    }

    private void applyAdjust() {
        final int[] v = adjustValues.clone();
        if (Filters.isNeutral(v)) { closeTool(); return; }
        final Bitmap src = base;
        runHeavy(() -> Filters.adjust(src, v), b -> {
            checkpoint();
            setBase(b, null);
            closeTool();
        });
    }

    // =====================================================================================  effects
    private void openEffects() {
        effectIndex = 0;
        effectIntensity = 100;
        LinearLayout c = openPanel(TOOL_EFFECTS, R.string.tool_effects, this::applyEffect, this::clearPreview);
        canvas.setMode(EditorView.MODE_VIEW);
        c.addView(Ui.slider(this, getString(R.string.intensity), 0, 100, 100, (v, user) -> {
            if (!user) return;
            effectIntensity = v;
            previewEffect();
        }, null));
        LinearLayout row = Ui.row(this);
        row.setPadding(dp(8), dp(2), dp(8), dp(4));
        int n = Filters.EFFECTS.length;
        ImageView[] thumbs = new ImageView[n];
        LinearLayout[] cells = new LinearLayout[n];
        for (int i = 0; i < n; i++) {
            final int idx = i;
            LinearLayout cell = Ui.column(this);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(3), dp(3), dp(3), dp(3));
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(Ui.round(Ui.SURFACE2, dp(10)));
            iv.setClipToOutline(true);
            iv.setContentDescription(Filters.EFFECTS[i]);
            cell.addView(iv, new LinearLayout.LayoutParams(dp(62), dp(62)));
            TextView label = Ui.text(this, Filters.EFFECTS[i], 11, Ui.MUTED);
            label.setGravity(Gravity.CENTER);
            cell.addView(label);
            cell.setBackground(i == 0 ? Ui.outline(0, Ui.ACCENT, dp(2), dp(12)) : null);
            cell.setOnClickListener(v -> {
                for (int j = 0; j < n; j++) cells[j].setBackground(j == idx ? Ui.outline(0, Ui.ACCENT, dp(2), dp(12)) : null);
                effectIndex = idx;
                previewEffect();
            });
            thumbs[i] = iv;
            cells[i] = cell;
            row.addView(cell);
        }
        c.addView(Ui.hscroll(this, row));
        final Bitmap tiny = Filters.scaleToMax(small, 150);
        worker.execute(() -> {
            for (int i = 0; i < n; i++) {
                if (tool != TOOL_EFFECTS) return;
                final int idx = i;
                final Bitmap t;
                try { t = Filters.effect(tiny, i, 1f); } catch (Throwable x) { continue; }
                main.post(() -> thumbs[idx].setImageBitmap(t));
            }
        });
    }

    private void previewEffect() {
        if (effectIndex == 0 || effectIntensity == 0) { clearPreview(); return; }
        final int idx = effectIndex;
        final float t = effectIntensity / 100f;
        final Bitmap s = small;
        schedulePreview(() -> Filters.effect(s, idx, t), false);
    }

    private void applyEffect() {
        if (effectIndex == 0 || effectIntensity == 0) { closeTool(); return; }
        final int idx = effectIndex;
        final float t = effectIntensity / 100f;
        final Bitmap src = base;
        runHeavy(() -> Filters.effect(src, idx, t), b -> {
            checkpoint();
            setBase(b, null);
            closeTool();
        });
    }

    // =====================================================================================  text
    private TextLayer selectedText() {
        Layer l = canvas.getSelected();
        return l instanceof TextLayer ? (TextLayer) l : null;
    }

    private void openText() {
        if (selectedText() == null) {
            promptText(null);
            return;
        }
        buildTextPanel();
    }

    private void promptText(TextLayer existing) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        input.setHint(R.string.text_hint);
        input.setTextColor(Ui.TEXT);
        if (existing != null) {
            input.setText(existing.text);
            input.setSelection(existing.text.length());
        }
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input);
        Ui.dialog(this).setTitle(existing == null ? R.string.add_text : R.string.edit_text).setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String s = input.getText().toString();
                    if (s.trim().isEmpty()) return;
                    if (existing != null) {
                        checkpoint();
                        existing.text = s;
                        canvas.invalidate();
                    } else {
                        TextLayer t = new TextLayer(s, Math.min(base.getWidth(), base.getHeight()) * 0.09f);
                        t.cx = base.getWidth() / 2f;
                        t.cy = base.getHeight() / 2f;
                        checkpoint();
                        layers.add(t);
                        canvas.select(t);
                        canvas.invalidate();
                    }
                    if (tool != TOOL_TEXT) { cancelTool(); buildTextPanel(); } else buildTextPanel();
                }).show();
    }

    private void buildTextPanel() {
        LinearLayout c;
        if (tool == TOOL_TEXT) {
            panel.removeViewAt(1);
            c = Ui.column(this);
            panel.addView(c, new LinearLayout.LayoutParams(-1, -2));
        } else {
            c = openPanel(TOOL_TEXT, R.string.tool_text, null, null);
        }
        TextLayer t = selectedText();
        if (t == null) {
            c.addView(actionRow(getString(R.string.add_text), (Runnable) () -> promptText(null)));
            TextView hint = Ui.text(this, getString(R.string.text_select_hint), 12, Ui.MUTED);
            hint.setPadding(dp(14), dp(2), dp(14), dp(6));
            c.addView(hint);
            return;
        }
        LinearLayout area = Ui.column(this);
        String[] sections = {getString(R.string.font), getString(R.string.colour), getString(R.string.stroke), getString(R.string.shadow),
                getString(R.string.background), getString(R.string.opacity), getString(R.string.align)};
        c.addView(actionRow(
                "+ " + getString(R.string.add_text), (Runnable) () -> promptText(null),
                getString(R.string.edit_text), (Runnable) () -> promptText(t),
                getString(R.string.duplicate), (Runnable) () -> duplicateSelected(),
                getString(R.string.delete), (Runnable) () -> onDeleteLayer(t)));
        c.addView(chipGroup(sections, textSection, i -> { textSection = i; buildTextSection(area, t); }));
        c.addView(area);
        buildTextSection(area, t);
    }

    private void buildTextSection(LinearLayout area, TextLayer t) {
        area.removeAllViews();
        Ui.SliderEdges edges = new Ui.SliderEdges() {
            @Override public void onStart() { checkpoint(); }
            @Override public void onStop() { updateUndo(); }
        };
        switch (textSection) {
            case 0: {
                LinearLayout r = Ui.row(this);
                r.setPadding(dp(8), dp(2), dp(8), dp(2));
                TextView[] chips = new TextView[TextLayer.FONT_NAMES.length];
                for (int i = 0; i < chips.length; i++) {
                    final int idx = i;
                    chips[i] = Ui.chip(this, "Aa  " + TextLayer.FONT_NAMES[i], t.font == i, v -> {
                        checkpoint();
                        t.font = idx;
                        for (int j = 0; j < chips.length; j++) Ui.setChipSelected(this, chips[j], j == idx);
                        canvas.invalidate();
                    });
                    chips[i].setTypeface(TextLayer.font(i));
                    Ui.add(r, chips[i], 3);
                }
                area.addView(Ui.hscroll(this, r));
                break;
            }
            case 1:
                area.addView(Ui.palette(this, t.color, col -> { checkpoint(); t.color = col; canvas.invalidate(); buildTextSection(area, t); }));
                break;
            case 2:
                area.addView(Ui.slider(this, getString(R.string.stroke_width), 0, 25, Math.round(t.strokeWidth * 100), (v, u) -> {
                    if (!u) return;
                    t.strokeWidth = v / 100f;
                    canvas.invalidate();
                }, edges));
                area.addView(Ui.palette(this, t.strokeColor, col -> {
                    checkpoint();
                    t.strokeColor = col;
                    if (t.strokeWidth == 0) t.strokeWidth = 0.06f;
                    canvas.invalidate();
                    buildTextSection(area, t);
                }));
                break;
            case 3:
                area.addView(Ui.slider(this, getString(R.string.shadow), 0, 100, Math.round(t.shadow * 100), (v, u) -> {
                    if (!u) return;
                    t.shadow = v / 100f;
                    canvas.invalidate();
                }, edges));
                break;
            case 4:
                area.addView(chipGroup(new String[]{getString(R.string.off), getString(R.string.on)}, t.background ? 1 : 0, i -> {
                    checkpoint();
                    t.background = i == 1;
                    canvas.invalidate();
                }));
                area.addView(Ui.palette(this, t.backgroundColor | 0xff000000, col -> {
                    checkpoint();
                    t.background = true;
                    t.backgroundColor = (col & 0xffffff) | 0xdd000000;
                    canvas.invalidate();
                    buildTextSection(area, t);
                }));
                break;
            case 5:
                area.addView(opacitySlider(t, edges));
                break;
            default:
                area.addView(chipGroup(new String[]{getString(R.string.left), getString(R.string.center), getString(R.string.right)}, t.align, i -> {
                    checkpoint();
                    t.align = i;
                    canvas.invalidate();
                }));
                break;
        }
    }

    private LinearLayout opacitySlider(Layer l, Ui.SliderEdges edges) {
        return Ui.slider(this, getString(R.string.opacity), 0, 100, Math.round(l.opacity * 100), (v, u) -> {
            if (!u) return;
            l.opacity = v / 100f;
            canvas.invalidate();
        }, edges);
    }

    private void duplicateSelected() {
        Layer l = canvas.getSelected();
        Layer copy = null;
        if (l instanceof TextLayer) copy = ((TextLayer) l).duplicate();
        else if (l instanceof StickerLayer) copy = ((StickerLayer) l).duplicate();
        if (copy == null) return;
        float off = Math.min(base.getWidth(), base.getHeight()) * 0.04f;
        copy.cx += off;
        copy.cy += off;
        checkpoint();
        layers.add(layers.indexOf(l) + 1, copy);
        canvas.select(copy);
        canvas.invalidate();
    }

    // =====================================================================================  stickers
    private StickerLayer selectedSticker() {
        Layer l = canvas.getSelected();
        return l instanceof StickerLayer ? (StickerLayer) l : null;
    }

    private void openSticker() {
        buildStickerPanel();
    }

    private void buildStickerPanel() {
        LinearLayout c;
        if (tool == TOOL_STICKER) {
            panel.removeViewAt(1);
            c = Ui.column(this);
            panel.addView(c, new LinearLayout.LayoutParams(-1, -2));
        } else {
            c = openPanel(TOOL_STICKER, R.string.tool_sticker, null, null);
        }
        StickerLayer s = selectedSticker();
        if (s != null) {
            Ui.SliderEdges edges = new Ui.SliderEdges() {
                @Override public void onStart() { checkpoint(); }
                @Override public void onStop() { updateUndo(); }
            };
            c.addView(actionRow(
                    getString(R.string.flip), (Runnable) () -> { checkpoint(); s.flip = !s.flip; canvas.invalidate(); },
                    getString(R.string.duplicate), (Runnable) this::duplicateSelected,
                    getString(R.string.bring_front), (Runnable) () -> moveLayer(s, layers.size()),
                    getString(R.string.send_back), (Runnable) () -> moveLayer(s, -layers.size()),
                    getString(R.string.delete), (Runnable) () -> onDeleteLayer(s)));
            c.addView(opacitySlider(s, edges));
        }
        c.addView(actionRow("+ " + getString(R.string.sticker_from_gallery), (Runnable) this::pickStickerImage));
        LinearLayout grid = Ui.column(this);
        int rows = 3, perRow = (StickerLayer.EMOJI.length + rows - 1) / rows;
        for (int r = 0; r < rows; r++) {
            LinearLayout line = Ui.row(this);
            for (int i = r * perRow; i < Math.min(StickerLayer.EMOJI.length, (r + 1) * perRow); i++) {
                final String e = StickerLayer.EMOJI[i];
                TextView tv = Ui.text(this, e, 26, Ui.TEXT);
                tv.setGravity(Gravity.CENTER);
                tv.setOnClickListener(v -> addEmoji(e));
                line.addView(tv, new LinearLayout.LayoutParams(dp(46), dp(46)));
            }
            grid.addView(line);
        }
        grid.setPadding(dp(8), 0, dp(8), 0);
        c.addView(Ui.hscroll(this, grid));
    }

    private void addEmoji(String e) {
        float size = Math.min(base.getWidth(), base.getHeight()) * 0.22f;
        StickerLayer s = new StickerLayer(e, size);
        placeNew(s);
    }

    private void placeNew(Layer l) {
        float jitter = (layers.size() % 5) * Math.min(base.getWidth(), base.getHeight()) * 0.03f;
        l.cx = base.getWidth() / 2f + jitter;
        l.cy = base.getHeight() / 2f + jitter;
        checkpoint();
        layers.add(l);
        canvas.select(l);
        canvas.invalidate();
        if (tool == TOOL_STICKER) buildStickerPanel();
    }

    private void pickStickerImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_STICKER);
    }

    private void loadStickerImage(Uri uri) {
        runHeavy(() -> ImageIO.decode(this, uri, 1024), b -> {
            StickerLayer s = new StickerLayer(b);
            s.scale = Math.min(base.getWidth(), base.getHeight()) * 0.5f / Math.max(b.getWidth(), b.getHeight());
            if (tool != TOOL_STICKER) { cancelTool(); openSticker(); }
            placeNew(s);
        });
    }

    private void moveLayer(Layer l, int delta) {
        int i = layers.indexOf(l);
        if (i < 0) return;
        int j = Math.max(0, Math.min(layers.size() - 1, i + delta));
        if (i == j) return;
        checkpoint();
        layers.remove(i);
        layers.add(j, l);
        canvas.invalidate();
        refreshLayerPanel();
    }

    // =====================================================================================  draw
    private void openDraw() {
        DrawLayer target = null;
        Layer sel = canvas.getSelected();
        if (sel instanceof DrawLayer) target = (DrawLayer) sel;
        else if (!layers.isEmpty() && layers.get(layers.size() - 1) instanceof DrawLayer) target = (DrawLayer) layers.get(layers.size() - 1);
        if (target == null) {
            drawCount++;
            target = new DrawLayer(getString(R.string.drawing_n, drawCount), base.getWidth(), base.getHeight());
            checkpoint();
            layers.add(target);
        }
        canvas.select(null);
        LinearLayout c = openPanel(TOOL_DRAW, R.string.tool_draw, null, null);
        canvas.drawTarget = target;
        canvas.setMode(EditorView.MODE_DRAW);
        String[] tools = {getString(R.string.brush), getString(R.string.eraser), getString(R.string.line), getString(R.string.rectangle),
                getString(R.string.circle), getString(R.string.arrow)};
        c.addView(chipGroup(tools, canvas.drawTool, i -> canvas.drawTool = i));
        final float unit = Math.max(base.getWidth(), base.getHeight()) / 800f;
        int sizeValue = Math.max(1, Math.min(100, Math.round(canvas.drawSize / unit)));
        if (canvas.drawSize <= 0 || sizeValue == 0) sizeValue = 10;
        canvas.drawSize = sizeValue * unit;
        c.addView(Ui.slider(this, getString(R.string.size), 1, 100, sizeValue, (v, u) -> canvas.drawSize = Math.max(1f, v * unit), null));
        c.addView(Ui.slider(this, getString(R.string.opacity), 5, 100, Math.round(canvas.drawAlpha / 2.55f), (v, u) -> canvas.drawAlpha = Math.round(v * 2.55f), null));
        HorizontalScrollView[] pal = new HorizontalScrollView[1];
        LinearLayout palHolder = Ui.column(this);
        Runnable[] buildPal = new Runnable[1];
        buildPal[0] = () -> {
            palHolder.removeAllViews();
            pal[0] = Ui.palette(this, canvas.drawColor, col -> {
                canvas.drawColor = col;
                if (canvas.drawTool == DrawLayer.ERASER) canvas.drawTool = DrawLayer.BRUSH;
                buildPal[0].run();
            });
            palHolder.addView(pal[0]);
        };
        buildPal[0].run();
        c.addView(palHolder);
    }

    // =====================================================================================  frames
    private void openFrame() {
        LinearLayout c = openPanel(TOOL_FRAME, R.string.tool_frame, this::applyFrame, this::clearPreview);
        canvas.setMode(EditorView.MODE_VIEW);
        frameSource = flattenSmall();
        c.addView(chipGroup(Filters.FRAMES, frameStyle, i -> { frameStyle = i; previewFrame(); }));
        c.addView(Ui.slider(this, getString(R.string.border_width), 0, 100, frameWidth, (v, u) -> { if (u) { frameWidth = v; previewFrame(); } }, null));
        c.addView(Ui.slider(this, getString(R.string.corner_radius), 0, 100, frameRadius, (v, u) -> { if (u) { frameRadius = v; previewFrame(); } }, null));
        LinearLayout palHolder = Ui.column(this);
        Runnable[] buildPal = new Runnable[1];
        buildPal[0] = () -> {
            palHolder.removeAllViews();
            palHolder.addView(Ui.palette(this, frameColor, col -> { frameColor = col; previewFrame(); buildPal[0].run(); }));
        };
        buildPal[0].run();
        c.addView(palHolder);
        previewFrame();
    }

    private void previewFrame() {
        final Bitmap s = frameSource;
        if (s == null) return;
        final int st = frameStyle, w = frameWidth, col = frameColor, r = frameRadius;
        schedulePreview(() -> Filters.frame(s, st, w, col, r), true);
    }

    private void applyFrame() {
        if (frameStyle == 0 && frameRadius == 0) { closeTool(); return; }
        final Bitmap flat = flatten(false);
        final int st = frameStyle, w = frameWidth, col = frameColor, r = frameRadius;
        final boolean hadLayers = !layers.isEmpty();
        runHeavy(() -> Filters.frame(flat, st, w, col, r), b -> {
            checkpoint();
            layers.clear();
            canvas.select(null);
            setBase(b, null);
            closeTool();
            if (hadLayers) Ui.toast(this, R.string.layers_merged);
        });
    }

    // =====================================================================================  layers
    private void openLayers() {
        openPanel(TOOL_LAYERS, R.string.tool_layers, null, null);
        refreshLayerPanel();
    }

    private void refreshLayerPanel() {
        if (tool == TOOL_TEXT) { buildTextPanel(); return; }
        if (tool == TOOL_STICKER) { buildStickerPanel(); return; }
        if (tool != TOOL_LAYERS) return;
        if (panel.getChildCount() > 1) panel.removeViewAt(1);
        LinearLayout c = Ui.column(this);
        panel.addView(c, new LinearLayout.LayoutParams(-1, -2));
        if (layers.isEmpty()) {
            TextView t = Ui.text(this, getString(R.string.no_layers), 13, Ui.MUTED);
            t.setPadding(dp(14), dp(6), dp(14), dp(10));
            c.addView(t);
            return;
        }
        LinearLayout list = Ui.column(this);
        Layer sel = canvas.getSelected();
        for (int i = layers.size() - 1; i >= 0; i--) {
            final Layer l = layers.get(i);
            LinearLayout r = Ui.row(this);
            r.setPadding(dp(8), dp(2), dp(8), dp(2));
            r.setBackground(l == sel ? Ui.round(Ui.SURFACE2, dp(10)) : null);
            ImageView eye = miniButton(Icons.EYE, getString(R.string.visibility), v -> {
                checkpoint();
                l.visible = !l.visible;
                canvas.invalidate();
                refreshLayerPanel();
            });
            eye.setAlpha(l.visible ? 1f : 0.35f);
            r.addView(eye);
            TextView name = Ui.text(this, layerName(l), 14, l == sel ? Ui.ACCENT : Ui.TEXT);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(dp(8), dp(10), dp(8), dp(10));
            name.setOnClickListener(v -> {
                if (l.transformable()) canvas.select(l);
                refreshLayerPanel();
            });
            r.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(miniButton(Icons.UP, getString(R.string.move_up), v -> moveLayer(l, 1)));
            r.addView(miniButton(Icons.DOWN, getString(R.string.move_down), v -> moveLayer(l, -1)));
            r.addView(miniButton(Icons.TRASH, getString(R.string.delete), v -> onDeleteLayer(l)));
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(list);
        c.addView(sv, new LinearLayout.LayoutParams(-1, Math.min(dp(200), dp(48) * layers.size() + dp(8))));
        c.addView(actionRow(getString(R.string.merge_layers), (Runnable) this::mergeLayers));
    }

    private ImageView miniButton(int icon, String desc, View.OnClickListener l) {
        ImageView v = Ui.iconButton(this, icon, desc, l);
        v.setBackground(null);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        return v;
    }

    private String layerName(Layer l) {
        if (l instanceof TextLayer) {
            String t = ((TextLayer) l).text.replace('\n', ' ');
            return "T   " + (t.length() > 24 ? t.substring(0, 24) + "…" : t);
        }
        if (l instanceof StickerLayer) {
            StickerLayer s = (StickerLayer) l;
            return s.emoji != null ? s.emoji + "   " + getString(R.string.tool_sticker) : getString(R.string.image_layer);
        }
        return "✎   " + l.name;
    }

    private void mergeLayers() {
        if (layers.isEmpty()) return;
        Bitmap flat = flatten(false);
        checkpoint();
        layers.clear();
        canvas.select(null);
        setBase(flat, null);
        refreshLayerPanel();
    }

    // =====================================================================================  EditorView.Listener
    @Override
    public void onLayerSelected(Layer layer) {
        if (tool == TOOL_TEXT || tool == TOOL_STICKER) {
            if (layer instanceof TextLayer && tool != TOOL_TEXT) { cancelTool(); buildTextPanel(); return; }
            if (layer instanceof StickerLayer && tool != TOOL_STICKER) { cancelTool(); buildStickerPanel(); return; }
            refreshLayerPanel();
            return;
        }
        if (tool == TOOL_LAYERS) { refreshLayerPanel(); return; }
        if (tool == TOOL_NONE && layer instanceof TextLayer) buildTextPanel();
        else if (tool == TOOL_NONE && layer instanceof StickerLayer) buildStickerPanel();
    }

    @Override public void onBeforeEdit() { checkpoint(); }

    @Override public void onLayerEdited(Layer layer) { updateUndo(); }

    @Override
    public void onLayerDoubleTap(Layer layer) {
        if (layer instanceof TextLayer) promptText((TextLayer) layer);
    }

    @Override
    public void onDeleteLayer(Layer layer) {
        if (!layers.contains(layer)) return;
        checkpoint();
        layers.remove(layer);
        if (canvas.drawTarget == layer) { canvas.drawTarget = null; if (tool == TOOL_DRAW) closeTool(); }
        if (canvas.getSelected() == layer) canvas.select(null); else refreshLayerPanel();
        canvas.invalidate();
    }

    // =====================================================================================  export & share
    private void exportMenu() {
        if (busy || base == null) return;
        if (previewTool()) cancelTool();
        String[] items = {getString(R.string.export_png), getString(R.string.export_jpg), getString(R.string.save_gallery), getString(R.string.share)};
        Ui.dialog(this).setTitle(R.string.export_title).setItems(items, (d, which) -> {
            switch (which) {
                case 0: exportPng = true; exportQuality = 100; createDocument(); break;
                case 1: jpgQualityDialog(); break;
                case 2: saveOrShare(false); break;
                default: saveOrShare(true); break;
            }
        }).show();
    }

    private void jpgQualityDialog() {
        final int[] q = {92};
        LinearLayout box = Ui.column(this);
        box.setPadding(dp(8), dp(8), dp(8), 0);
        box.addView(Ui.slider(this, getString(R.string.quality), 40, 100, 92, (v, u) -> q[0] = v, null));
        Ui.dialog(this).setTitle(R.string.export_jpg).setView(box).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, w) -> { exportPng = false; exportQuality = q[0]; createDocument(); }).show();
    }

    private void createDocument() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(exportPng ? "image/png" : "image/jpeg");
        i.putExtra(Intent.EXTRA_TITLE, "KP-Art-" + System.currentTimeMillis() + (exportPng ? ".png" : ".jpg"));
        startActivityForResult(i, REQ_EXPORT);
    }

    private void writeTo(Uri uri) {
        final boolean png = exportPng;
        final int q = exportQuality;
        final Bitmap flat = flatten(!png);
        setBusy(true);
        worker.execute(() -> {
            boolean ok = ImageIO.write(this, uri, flat, png, q);
            main.post(() -> {
                setBusy(false);
                Ui.toast(this, ok ? R.string.exported : R.string.export_failed);
            });
        });
    }

    private void saveOrShare(boolean share) {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingShareAfterPermission = share;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERMISSION);
            return;
        }
        final Bitmap flat = flatten(true);
        setBusy(true);
        worker.execute(() -> {
            Uri uri = ImageIO.saveToGallery(this, flat, false, 95);
            main.post(() -> {
                setBusy(false);
                if (uri == null) { Ui.toast(this, R.string.export_failed); return; }
                if (!share) { Ui.toast(this, R.string.saved_gallery); return; }
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("image/jpeg");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(Intent.createChooser(send, getString(R.string.share)));
                } catch (Exception e) {
                    Ui.toast(this, R.string.export_failed);
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) saveOrShare(pendingShareAfterPermission);
            else Ui.toast(this, R.string.permission_needed);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null || base == null) return;
        if (req == REQ_EXPORT) writeTo(data.getData());
        else if (req == REQ_STICKER) loadStickerImage(data.getData());
    }
}
