package com.kp.artstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.util.LruCache;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

public final class MainActivity extends Activity implements EditorCanvas.Listener {
    private static final int OPEN = 10, ADD_IMAGE = 11, EXPORT = 12, IMPORT_PROJECT = 13,
            BACKUP_PROJECT = 14, COLLAGE_GRID = 15, COLLAGE_STRIP = 16, INSTALL_MODEL = 17, REPAIR_ASSET = 18;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final ExecutorService THUMBNAILS = Executors.newSingleThreadExecutor();

    private final SceneHistory undo = new SceneHistory();
    private final SceneHistory redo = new SceneHistory();
    private final LruCache<String, Bitmap> previews = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getAllocationByteCount();
        }
    };
    private ProjectStore store;
    private File project;
    private Scene scene;
    private EditorCanvas canvas;
    private LinearLayout root, tools, panel, editorTools, editorHeader;
    private View editorStage, homePage;
    private Button resumeButton;
    private TextView homeStatus;
    private LinearLayout recentRail;
    private TextView recentState;
    private volatile int recentGeneration;
    static final int RECENT_LIMIT = 6;
    private boolean homeShowing;
    private final Button[] categories = new Button[3];
    private TextView title, status, empty;
    private Button undoButton, redoButton, expandButton;
    private boolean canvasExpanded;
    private int selected = -1;
    private int revision;
    private boolean busy, drawing, comparing, saveFailed, masking, restoringMask;
    private Runnable afterRestore;
    private String repairProjectId, repairAssetId;
    private boolean maskLasso, maskOutside;
    private int maskWidth = 45;
    private boolean restoring;
    private int brushColor = android.graphics.Color.WHITE;
    private int brushSize = 8;
    private String brush = "pen";
    private String exportMime = "image/png";
    private int outputWidth, outputHeight, outputQuality = 100;
    private Uri exportedUri;
    private String exportedMime;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new ProjectStore(getFilesDir());
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff101218);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets edges = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(dp(12) + edges.left, dp(8) + edges.top,
                        dp(12) + edges.right, dp(8) + edges.bottom);
                return insets;
            });
            root.requestApplyInsets();
        }
        LinearLayout header = new LinearLayout(this);
        editorHeader = header;
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        root.addView(header);
        Button home = add(header, R.string.app_name, this::goHome);
        home.setText("");
        home.setContentDescription(getString(R.string.app_name));
        home.setCompoundDrawables(null, null, null, null);
        home.setCompoundDrawablesWithIntrinsicBounds(new StudioIcon("back", dp(24)), null, null, null);
        home.setMinWidth(dp(48));
        home.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout projectLabel = new LinearLayout(this);
        projectLabel.setOrientation(LinearLayout.VERTICAL);
        projectLabel.setPadding(dp(4), 0, dp(8), 0);
        header.addView(projectLabel, new LinearLayout.LayoutParams(0, -2, 1));
        title = new TextView(this);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextColor(0xfff3f6ff);
        projectLabel.addView(title);
        status = new TextView(this);
        status.setTextColor(0xffa7c6ce);
        projectLabel.addView(status);
        expandButton = add(header, R.string.ui_expand_canvas, this::toggleExpandedCanvas);
        expandButton.setMinWidth(dp(48));
        expandButton.setMinimumWidth(dp(48));
        expandButton.setPadding(dp(12), 0, dp(12), 0);
        updateExpandButton();
        Button export = add(header, R.string.export, this::exportMenu);
        export.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff64e6ca));
        export.setTextColor(0xff102b29);
        export.setCompoundDrawablesWithIntrinsicBounds(null, new StudioIcon("export", dp(22), 0xff102b29), null, null);

        android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        editorStage = stage;
        LinearLayout.LayoutParams canvasSpace = new LinearLayout.LayoutParams(-1, 0, 1);
        canvasSpace.setMargins(0, dp(6), 0, dp(6));
        root.addView(stage, canvasSpace);
        canvas = new EditorCanvas(this, this);
        canvas.setContentDescription(getText(R.string.canvas));
        stage.addView(canvas, new android.widget.FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(this);
        empty.setText(R.string.empty);
        empty.setTextSize(18);
        empty.setGravity(android.view.Gravity.CENTER);
        empty.setTextColor(0xffcad8e7);
        stage.addView(empty, new android.widget.FrameLayout.LayoutParams(-1, -1));
        empty.setOnClickListener(view -> pick(OPEN));

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        root.addView(panel);
        editorTools = new LinearLayout(this);
        editorTools.setOrientation(LinearLayout.VERTICAL);
        root.addView(editorTools);
        LinearLayout navigationTools = new LinearLayout(this);
        editorTools.addView(navigationTools, new LinearLayout.LayoutParams(-1, -2));
        undoButton = add(navigationTools, R.string.undo, () -> history(undo, redo));
        redoButton = add(navigationTools, R.string.redo, () -> history(redo, undo));
        add(navigationTools, R.string.layers, this::layers);

        for (int i = 0; i < navigationTools.getChildCount(); i++) {
            equalWidth((Button) navigationTools.getChildAt(i));
        }
        LinearLayout groupBar = new LinearLayout(this);
        editorTools.addView(groupBar, new LinearLayout.LayoutParams(-1, -2));
        categories[0] = add(groupBar, R.string.canvas_tools, () -> showTools(0));
        categories[1] = add(groupBar, R.string.photo_tools, () -> showTools(1));
        categories[2] = add(groupBar, R.string.design_tools, () -> showTools(2));
        for (Button category : categories) equalWidth(category);
        tools = rail(editorTools);
        homePage = createHome();
        root.addView(homePage, new LinearLayout.LayoutParams(-1, 0, 1));
        homeShowing = state != null && state.getBoolean("homeShowing");
        canvasExpanded = state != null && state.getBoolean("canvasExpanded");
        canvasGrid = state != null && state.getBoolean("canvasGrid");
        canvas.setGrid(canvasGrid);
        showTools(state == null ? 0 : state.getInt("toolGroup", 0));
        applyScene();
        if (state != null) {
            repairProjectId = state.getString("repairProjectId");
            repairAssetId = state.getString("repairAssetId");
            exportMime = state.getString("mime", "image/png");
            outputWidth = state.getInt("outputWidth");
            outputHeight = state.getInt("outputHeight");
            outputQuality = state.getInt("outputQuality", 100);
        }
        File recent = store.find(getPreferences(MODE_PRIVATE).getString("project", null));
        if (recent != null) {
            restoring = true;
            open(recent);
        }
    }

    private View createHome() {
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(8), dp(16), dp(8), dp(24));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        TextView brand = new TextView(this);
        brand.setText(R.string.app_name);
        brand.setTextColor(0xfff7f7fc);
        brand.setTextSize(30);
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(brand);
        homeStatus = new TextView(this);
        homeStatus.setText(R.string.local);
        homeStatus.setTextColor(0xffa7aabb);
        homeStatus.setTextSize(14);
        content.addView(homeStatus);
        Button hero = add(content, R.string.open_photo, () -> pick(OPEN));
        hero.setTextSize(20);
        hero.setTypeface(null, android.graphics.Typeface.BOLD);
        hero.setTextColor(0xff161321);
        hero.setBackground(cardBackground(0xffb6a1ff));
        hero.setCompoundDrawablesWithIntrinsicBounds(null, new StudioIcon("photo", dp(36), 0xff161321), null, null);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, dp(138));
        heroParams.setMargins(0, dp(24), 0, dp(12));
        hero.setLayoutParams(heroParams);
        resumeButton = add(content, R.string.canvas, () -> {
            if (scene != null) { homeShowing = false; updatePage(); }
        });
        resumeButton.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        homeRow(content, R.string.blank, this::blank, R.string.custom_canvas, this::customBlank);
        homeRow(content, R.string.collage, this::collage, R.string.templates, this::templates);
        homeRow(content, R.string.video_studio, () -> startActivity(new Intent(this, VideoActivity.class)),
                R.string.quick_tools, () -> startActivity(new Intent(this, QuickActivity.class)));
        addRecentSection(content);
        homeRow(content, R.string.projects, this::projects, R.string.backup, this::bundleMenu);
        Button about = add(content, R.string.about, this::about);
        about.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return scroll;
    }

    private void addRecentSection(LinearLayout content) {
        TextView heading = new TextView(this);
        heading.setText(R.string.sort_recent);
        heading.setTextColor(0xfff7f7fc);
        heading.setTextSize(18);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        heading.setPadding(dp(4), dp(20), dp(4), dp(8));
        content.addView(heading);
        recentState = new TextView(this);
        recentState.setTextColor(0xffa7aabb);
        recentState.setPadding(dp(4), dp(4), dp(4), dp(8));
        content.addView(recentState);
        recentRail = rail(content);
    }

    private static final class RecentItem {
        final File folder;
        final Scene saved;

        RecentItem(File folder, Scene saved) {
            this.folder = folder;
            this.saved = saved;
        }
    }

    // Read manifests on the same executor as autosave, then render small previews
    // on the thumbnail executor so expensive composition never blocks the editor.
    private void refreshRecentProjects() {
        if (recentRail == null || homePage.getVisibility() != View.VISIBLE) return;
        final int generation = ++recentGeneration;
        recentRail.removeAllViews();
        recentState.setVisibility(View.VISIBLE);
        recentState.setText(R.string.working);
        IO.execute(() -> {
            java.util.ArrayList<RecentItem> items = new java.util.ArrayList<>();
            boolean hadError = false;
            try {
                for (File folder : store.list(false)) {
                    if (generation != recentGeneration || items.size() == RECENT_LIMIT) break;
                    try {
                        items.add(new RecentItem(folder, store.load(folder)));
                    } catch (Exception | OutOfMemoryError error) {
                        hadError = true;
                    }
                }
            } catch (RuntimeException error) {
                hadError = true;
            }
            final boolean error = hadError;
            runOnUiThread(() -> {
                if (!recentVisible(generation)) return;
                recentState.setText(error ? R.string.failed : R.string.projects_empty);
                recentState.setVisibility(items.isEmpty() || error ? View.VISIBLE : View.GONE);
                java.util.ArrayList<RecentProjectCard> cards = new java.util.ArrayList<>();
                for (RecentItem item : items) {
                    String name = item.saved.data.optString("title");
                    if (name.trim().isEmpty()) name = getString(R.string.canvas);
                    String detail = getString(R.string.dimensions, item.saved.width(), item.saved.height());
                    RecentProjectCard card = new RecentProjectCard(this, name, detail, () -> {
                        if (busy) { toast(R.string.working); return; }
                        open(item.folder);
                    });
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(144), -1);
                    params.setMargins(dp(4), dp(4), dp(4), dp(8));
                    recentRail.addView(card, params);
                    cards.add(card);
                }
                if (items.isEmpty()) return;
                THUMBNAILS.execute(() -> {
                    for (int i = 0; i < items.size(); i++) {
                        if (generation != recentGeneration) break;
                        RecentItem item = items.get(i);
                        Bitmap preview;
                        try {
                            preview = projectThumbnail(item.folder, item.saved);
                        } catch (Exception | OutOfMemoryError ignored) {
                            continue; // Keep the accessible project shortcut with its placeholder.
                        }
                        RecentProjectCard card = cards.get(i);
                        runOnUiThread(() -> {
                            if (recentVisible(generation)) card.setThumbnail(preview);
                            else preview.recycle();
                        });
                    }
                });
            });
        });
    }

    private boolean recentVisible(int generation) {
        return generation == recentGeneration && !isFinishing() && !isDestroyed()
                && homePage.getVisibility() == View.VISIBLE;
    }

    private void homeRow(LinearLayout parent, int left, Runnable leftAction, int right, Runnable rightAction) {
        LinearLayout row = new LinearLayout(this);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        for (Button button : new Button[]{add(row, left, leftAction), add(row, right, rightAction)}) {
            equalWidth(button);
            button.setMinHeight(dp(96));
            button.setPadding(dp(8), dp(12), dp(8), dp(12));
            button.setTextSize(14);
            button.setGravity(android.view.Gravity.CENTER);
        }
    }

    private void equalWidth(Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        button.setLayoutParams(params);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(4), dp(7), dp(4), dp(7));
        button.setMaxLines(2);
    }

    private android.graphics.drawable.Drawable cardBackground(int color) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(18));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33ffffff), bg, null);
    }

    private void goHome() {
        if (busy) { toast(R.string.working); return; }
        closePanel();
        canvasExpanded = false;
        homeShowing = true;
        updatePage();
    }

    private void updatePage() {
        boolean editing = scene != null && !homeShowing;
        editorHeader.setVisibility(editing ? View.VISIBLE : View.GONE);
        editorStage.setVisibility(editing ? View.VISIBLE : View.GONE);
        panel.setVisibility(editing && !canvasExpanded ? View.VISIBLE : View.GONE);
        editorTools.setVisibility(editing && !canvasExpanded ? View.VISIBLE : View.GONE);
        updateExpandButton();
        homePage.setVisibility(editing ? View.GONE : View.VISIBLE);
        resumeButton.setVisibility(scene == null ? View.GONE : View.VISIBLE);
        if (editing) {
            ++recentGeneration;
            recentRail.removeAllViews();
        } else {
            refreshRecentProjects();
        }
    }

    private void updateExpandButton() {
        if (expandButton == null) return;
        expandButton.setText("");
        expandButton.setContentDescription(getText(canvasExpanded
                ? R.string.ui_exit_expanded_canvas : R.string.ui_expand_canvas));
        expandButton.setSelected(canvasExpanded);
        expandButton.setCompoundDrawablesWithIntrinsicBounds(
                new StudioIcon(canvasExpanded ? "collapse" : "expand", dp(24)), null, null, null);
    }

    private void toggleExpandedCanvas() {
        if (!ready()) return;
        closePanel();
        canvasExpanded = !canvasExpanded;
        updatePage();
        canvas.reset();
    }

    private int toolGroup;
    private boolean canvasGrid;

    private void showTools(int group) {
        toolGroup = Math.max(0, Math.min(categories.length - 1, group));
        for (int i = 0; i < categories.length; i++) {
            boolean current = toolGroup == i;
            categories[i].setSelected(current);
        }
        tools.removeAllViews();
        ((HorizontalScrollView) tools.getParent()).scrollTo(0, 0);
        switch (toolGroup) {
            case 0:
                add(tools, R.string.crop, this::crop);
                add(tools, R.string.rotate, () -> transform(true));
                add(tools, R.string.flip, () -> transform(false));
                add(tools, R.string.flip_vertical, () -> {
                    if (!active(null)) return;
                    closePanel();
                    change(layer -> Scene.put(layer, "flipY", !layer.optBoolean("flipY")));
                });
                add(tools, R.string.fit, canvas::reset);
                add(tools, R.string.straighten, this::straighten);
                add(tools, R.string.perspective, () -> {
                    if (active("image")) slider(R.string.perspective, "perspective", -40, 40, 0, 100);
                });
                add(tools, R.string.skew, () -> {
                    if (active("image")) slider(R.string.skew, "skewX", -40, 40, 0, 100);
                });
                add(tools, R.string.align_layer, this::alignLayer);
                Button grid = add(tools, R.string.grid_snap, () -> {
                    canvasGrid = !canvasGrid;
                    canvas.setGrid(canvasGrid);
                    tools.getChildAt(tools.getChildCount() - 1).setSelected(canvasGrid);
                });
                grid.setSelected(canvasGrid);
                break;
            case 1:
                add(tools, R.string.add_photo, () -> { if (ready()) pick(ADD_IMAGE); });
                add(tools, R.string.adjust, this::adjust);
                add(tools, R.string.filters, this::filters);
                add(tools, R.string.cutout, this::maskPanel);
                add(tools, R.string.color_key, this::colorKey);
                add(tools, R.string.person_cutout, this::modelMenu);
                add(tools, R.string.compare, this::compare);
                break;
            case 2:
                add(tools, R.string.text, this::addText);
                add(tools, R.string.typography, this::typography);
                add(tools, R.string.draw, this::drawMode);
                add(tools, R.string.shapes, this::shapes);
                add(tools, R.string.stickers, this::stickers);
                add(tools, R.string.canvas_background, this::canvasBackground);
                add(tools, R.string.flatten, this::confirmFlatten);
                break;
            default:
                break;
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("repairProjectId", repairProjectId);
        state.putString("repairAssetId", repairAssetId);
        state.putString("mime", exportMime);
        state.putInt("toolGroup", toolGroup);
        state.putBoolean("homeShowing", homeShowing);
        state.putBoolean("canvasGrid", canvasGrid);
        state.putBoolean("canvasExpanded", canvasExpanded);
        state.putInt("outputWidth", outputWidth);
        state.putInt("outputHeight", outputHeight);
        state.putInt("outputQuality", outputQuality);
    }

    @Override public void onBackPressed() {
        if (busy) { toast(R.string.working); return; }
        if (!homeShowing && scene != null) {
            if (canvasExpanded) toggleExpandedCanvas();
            else if (panel.getChildCount() > 0 || drawing || comparing) closePanel();
            else goHome();
        } else super.onBackPressed();
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private LinearLayout rail(LinearLayout parent) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(true);
        scroll.setFillViewport(false);
        LinearLayout row = new LinearLayout(this);
        scroll.addView(row);
        parent.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    private Button add(LinearLayout row, int label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setMinWidth(dp(60));
        button.setTextSize(12);
        button.setGravity(android.view.Gravity.CENTER);
        button.setPadding(dp(10), dp(7), dp(10), dp(7));
        String icon = iconFor(label);
        if (icon != null) {
            button.setCompoundDrawablesWithIntrinsicBounds(null, new StudioIcon(icon, dp(24)), null, null);
            button.setCompoundDrawablePadding(dp(4));
        }
        int[][] states = {{-android.R.attr.state_enabled}, {android.R.attr.state_selected}, {}};
        int[] colors = {0xff657083, 0xffc5b4ff, 0xffeef0f8};
        button.setTextColor(new android.content.res.ColorStateList(states, colors));
        android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{-android.R.attr.state_enabled}, toolBackground(0xff171922, 0xff242632));
        background.addState(new int[]{android.R.attr.state_selected}, toolBackground(0xff38304e, 0xffb6a1ff));
        background.addState(new int[]{}, toolBackground(0xff20232e, 0xff20232e));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33b6a1ff), background, null));
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMargins(dp(2), dp(2), dp(2), dp(2));
        row.addView(button, params);
        return button;
    }


    private android.graphics.drawable.GradientDrawable toolBackground(int fill, int stroke) {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setCornerRadius(dp(12));
        background.setColor(fill);
        background.setStroke(dp(1), stroke);
        return background;
    }

    private String iconFor(int label) {
        if (label == R.string.open_photo || label == R.string.add_photo || label == R.string.photo_tools) return "photo";
        if (label == R.string.blank || label == R.string.custom_canvas || label == R.string.canvas || label == R.string.canvas_tools || label == R.string.fit) return "frame";
        if (label == R.string.collage || label == R.string.templates || label == R.string.grid_snap) return "grid";
        if (label == R.string.video_studio) return "video";
        if (label == R.string.quick_tools || label == R.string.design_tools || label == R.string.filters) return "spark";
        if (label == R.string.projects || label == R.string.backup) return "folder";
        if (label == R.string.about) return "info";
        if (label == R.string.undo) return "undo";
        if (label == R.string.redo) return "redo";
        if (label == R.string.layers) return "layers";
        if (label == R.string.export) return "export";
        if (label == R.string.lock || label == R.string.unlock) return label == R.string.lock ? "lock" : "unlock";
        if (label == R.string.hide || label == R.string.show) return label == R.string.hide ? "hide" : "show";
        if (label == R.string.up || label == R.string.down) return label == R.string.up ? "up" : "down";
        if (label == R.string.delete) return "trash";
        if (label == R.string.crop) return "crop";
        if (label == R.string.rotate || label == R.string.straighten) return "rotate";
        if (label == R.string.flip || label == R.string.flip_vertical || label == R.string.compare) return "flip";
        if (label == R.string.adjust || label == R.string.perspective || label == R.string.skew || label == R.string.align_layer) return "sliders";
        if (label == R.string.text || label == R.string.typography) return "text";
        if (label == R.string.draw) return "pen";
        if (label == R.string.cutout || label == R.string.person_cutout || label == R.string.color_key) return "cut";
        if (label == R.string.shapes || label == R.string.stickers || label == R.string.canvas_background || label == R.string.flatten) return "shapes";
        return null;
    }

    private static final class StudioIcon extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final String type;
        private final int size;
        StudioIcon(String type, int size) { this(type, size, 0xffe3dafa); }
        StudioIcon(String type, int size, int color) {
            this.type = type; this.size = size;
            paint.setColor(color);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(1.7f);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        private void path(android.graphics.Canvas c, float... xy) {
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
            c.drawPath(p, paint);
        }
        @Override public void draw(android.graphics.Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width()/24f, getBounds().height()/24f);
            switch (type) {
                case "back": path(c, 14,5,7,12,14,19); path(c,7,12,21,12); break;
                case "photo":
                    c.drawRoundRect(3,4,21,20,2,2,paint); c.drawCircle(8,9,1.7f,paint);
                    path(c,4,18,10,12,14,16,17,13,21,17); break;
                case "frame": c.drawRoundRect(4,4,20,20,2,2,paint); path(c,8,12,16,12);path(c,12,8,12,16);break;
                case "grid": c.drawRoundRect(3,3,21,21,2,2,paint);path(c,12,3,12,21);path(c,3,12,21,12);break;
                case "video": c.drawRoundRect(3,5,21,19,2,2,paint);path(c,10,9,16,12,10,15,10,9);break;
                case "spark": path(c,12,2,14,9,21,12,14,15,12,22,10,15,3,12,10,9,12,2);break;
                case "folder": path(c,3,7,3,19,21,19,21,8,12,8,9,5,3,5,3,7);break;
                case "undo": case "redo":
                    if ("redo".equals(type)) { c.translate(24,0); c.scale(-1,1); }
                    path(c,8,5,3,10,8,15);c.drawArc(3,10,21,22,-90,150,false,paint);break;
                case "layers":
                    path(c,12,3,22,9,12,15,2,9,12,3);path(c,2,13,12,19,22,13);path(c,2,17,12,23,22,17);break;
                case "expand":
                    path(c,3,9,3,3,9,3);path(c,15,3,21,3,21,9);
                    path(c,21,15,21,21,15,21);path(c,9,21,3,21,3,15);break;
                case "collapse":
                    path(c,3,9,9,9,9,3);path(c,15,3,15,9,21,9);
                    path(c,21,15,15,15,15,21);path(c,9,21,9,15,3,15);break;
                case "export":path(c,12,3,12,15);path(c,7,8,12,3,17,8);path(c,4,14,4,21,20,21,20,14);break;
                case "lock": case "unlock":
                    c.drawRoundRect(5,10,19,21,2,2,paint);
                    c.drawArc(8,3,16,15,180,180,false,paint);
                    if ("lock".equals(type)) path(c,8,9,8,11);
                    path(c,16,9,16,11);c.drawCircle(12,15,1,paint);break;
                case "hide": case "show":
                    c.drawOval(2,6,22,18,paint);c.drawCircle(12,12,3,paint);
                    if ("hide".equals(type)) path(c,3,3,21,21);break;
                case "up": path(c,12,20,12,4);path(c,5,11,12,4,19,11);break;
                case "down": path(c,12,4,12,20);path(c,5,13,12,20,19,13);break;
                case "trash":path(c,4,6,20,6);path(c,6,6,7,21,17,21,18,6);path(c,9,6,9,3,15,3,15,6);break;
                case "crop":path(c,6,2,6,18,22,18);path(c,2,6,18,6,18,22);break;
                case "rotate":c.drawArc(4,4,20,20,-80,285,false,paint);path(c,17,3,21,4,20,9);break;
                case "flip":path(c,12,3,12,21);path(c,9,5,3,18,9,18,9,5);path(c,15,5,21,18,15,18,15,5);break;
                case "sliders":
                    path(c,3,6,21,6);path(c,3,12,21,12);path(c,3,18,21,18);
                    c.drawCircle(8,6,2,paint);c.drawCircle(16,12,2,paint);c.drawCircle(10,18,2,paint);break;
                case "text":path(c,4,5,20,5);path(c,12,5,12,20);path(c,8,20,16,20);break;
                case "pen":path(c,4,20,5,14,16,3,21,8,10,19,4,20);path(c,13,6,18,11);break;
                case "cut": c.drawCircle(6,6,3,paint);c.drawCircle(6,18,3,paint);path(c,8,8,21,21);path(c,8,16,21,3);break;
                case "shapes":c.drawRect(3,3,11,11,paint);c.drawCircle(16,16,5,paint);break;
                default: c.drawCircle(12,12,9,paint);path(c,12,10,12,17);c.drawCircle(12,7,.5f,paint);break;
            }
            c.restore();
        }
    }

    private void toast(int label) {
        Toast.makeText(this, label, Toast.LENGTH_SHORT).show();
    }

    private boolean ready() {
        if (busy) {
            toast(R.string.working);
            return false;
        }
        if (scene == null) {
            toast(R.string.empty);
            return false;
        }
        return true;
    }

    private boolean active(String type) {
        if (!ready()) return false;
        JSONObject layer = scene.layer(selected);
        if (layer == null || layer.optBoolean("locked")
                || (type != null && !type.equals(layer.optString("type")))) {
            toast(R.string.select_layer);
            return false;
        }
        return true;
    }

    private void pick(int request) {
        if (busy) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, request);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) {
            if (request == REPAIR_ASSET) { repairProjectId = null; repairAssetId = null; }
            return;
        }
        if (request == COLLAGE_GRID || request == COLLAGE_STRIP) {
            java.util.ArrayList<Uri> images = new java.util.ArrayList<>();
            android.content.ClipData clips = data.getClipData();
            if (clips != null) {
                if (clips.getItemCount() > StudioLayout.MAX_PHOTOS) {
                    toast(R.string.collage_count);
                    return;
                }
                for (int i = 0; i < clips.getItemCount(); i++) {
                    Uri uri = clips.getItemAt(i).getUri();
                    if (uri != null && !images.contains(uri)) images.add(uri);
                }
            } else if (data.getData() != null) {
                images.add(data.getData());
            }
            if (restoring) afterRestore = () -> createCollage(images, request == COLLAGE_STRIP);
            else createCollage(images, request == COLLAGE_STRIP);
            return;
        }
        Uri uri = data.getData();
        if (uri == null) return;
        if (restoring) afterRestore = () -> handlePicker(request, uri);
        else handlePicker(request, uri);
    }

    private void handlePicker(int request, Uri uri) {
        if (request == REPAIR_ASSET) {
            File folder = store.find(repairProjectId);
            String name = repairAssetId;
            repairProjectId = null;
            repairAssetId = null;
            if (folder == null || name == null) { toast(R.string.failed); return; }
            runJob(() -> {
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    store.repairAsset(folder, name, input);
                }
                return folder;
            }, this::open);
        } else if (request == INSTALL_MODEL) {
            runJob(() -> {
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    PersonSegmentation.install(modelFile(), input);
                }
                return null;
            }, unused -> toast(R.string.model_installed));
        } else if (request == IMPORT_PROJECT) {
            runJob(() -> {
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException("Missing project bundle");
                    return loadProject(ProjectBundle.read(store, input));
                }
            }, this::install);
        } else if (request == BACKUP_PROJECT && scene != null) {
            exportBundle(uri);
        } else if (request == EXPORT && scene != null) {
            exportImage(uri);
        } else if (request == OPEN || request == ADD_IMAGE) {
            importPhoto(uri, request == ADD_IMAGE);
        }
    }

    private void finishRestore() {
        if (!restoring) return;
        restoring = false;
        Runnable deferred = afterRestore;
        afterRestore = null;
        if (deferred != null) deferred.run();
    }

    private interface Job<T> { T run() throws Exception; }

    private <T> void runJob(Job<T> job, Consumer<T> complete) {
        busy = true;
        refreshStatus();
        IO.execute(() -> {
            try {
                T result = job.run();
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) {
                        Loaded abandoned = result instanceof Loaded ? (Loaded) result
                                : result instanceof OpenResult ? ((OpenResult) result).loaded : null;
                        if (abandoned != null) for (Bitmap bitmap : abandoned.assets.values()) bitmap.recycle();
                        return;
                    }
                    busy = false;
                    complete.accept(result);
                    finishRestore();
                    refreshStatus();
                });
            } catch (Exception | OutOfMemoryError error) {
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    busy = false;
                    finishRestore();
                    refreshStatus();
                    toast(error instanceof StorageBudget.InsufficientSpaceException ? R.string.qa_storage_full
                            : error instanceof ProjectStore.UnsupportedSchemaException ? R.string.qa_schema_newer
                            : R.string.failed);
                });
            }
        });
    }

    private static final class Loaded {
        final File project;
        final Scene scene;
        final Map<String, Bitmap> assets;

        Loaded(File project, Scene scene, Map<String, Bitmap> assets) {
            this.project = project;
            this.scene = scene;
            this.assets = assets;
        }
    }

    private void collage() {
        if (busy) return;
        new AlertDialog.Builder(this).setTitle(R.string.collage)
                .setItems(labels(R.string.collage_grid, R.string.collage_strip), (dialog, index) -> {
                    Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    picker.setType("image/*");
                    picker.addCategory(Intent.CATEGORY_OPENABLE);
                    picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    startActivityForResult(picker, index == 0 ? COLLAGE_GRID : COLLAGE_STRIP);
                }).show();
    }

    private void createCollage(java.util.List<Uri> images, boolean strip) {
        if (busy) return;
        if (images.size() < StudioLayout.MIN_PHOTOS || images.size() > StudioLayout.MAX_PHOTOS) {
            toast(R.string.collage_count);
            return;
        }
        String title = getString(strip ? R.string.collage_strip : R.string.collage_grid);
        String photo = getString(R.string.photo);
        int size = StudioLayout.COLLAGE_SIZE;
        runJob(() -> {
            File stage = store.stage();
            try {
                Scene next = Scene.create(title, size, size);
                JSONObject background = StudioLayout.shape(title, "rectangle", 0, 0, size, size, 0xff121a26);
                Scene.put(background, "locked", true);
                next.layers().put(background);
                Map<String, Bitmap> assets = new java.util.HashMap<>();
                for (int i = 0; i < images.size(); i++) {
                    File asset;
                    try (InputStream input = getContentResolver().openInputStream(images.get(i))) {
                        asset = store.importAsset(stage, input);
                    }
                    assets.put(asset.getName(), ProjectStore.preview(asset, null));
                    RectF bounds = StudioLayout.cell(i, images.size(), strip);
                    JSONObject layer = Scene.layer("image", photo + " " + (i + 1), bounds.left,
                            bounds.top, bounds.width(), bounds.height());
                    Scene.put(layer, "asset", asset.getName());
                    Scene.put(layer, "cover", true);
                    next.layers().put(layer);
                }
                store.save(stage, next);
                return new Loaded(store.publish(stage), next, assets);
            } finally {
                store.discardStage(stage);
            }
        }, this::install);
    }

    private void templates() {
        if (busy) return;
        int[] names = {R.string.template_post, R.string.template_story};
        java.util.List<com.kp.artstudio.creative.templates.TemplateCatalog.TemplateSpec> catalog =
                com.kp.artstudio.creative.templates.TemplateCatalog.all();
        java.util.ArrayList<Scene> designs = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            designs.add(StudioLayout.template(getString(names[i]), getString(R.string.template_heading),
                    getString(R.string.template_caption), i == 1));
        }
        for (com.kp.artstudio.creative.templates.TemplateCatalog.TemplateSpec spec : catalog) {
            designs.add(new Scene(com.kp.artstudio.creative.templates.TemplateCatalog.buildSceneJson(spec)));
        }
        String[] choices = new String[designs.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = designs.get(i).data.optString("title");
        visualGallery(R.string.templates, choices, index -> sceneCardPreview(designs.get(index)), index -> {
            Scene next = designs.get(index);
            runJob(() -> {
                File stage = store.stage();
                try {
                    store.save(stage, next);
                    return new Loaded(store.publish(stage), next, java.util.Collections.emptyMap());
                } finally {
                    store.discardStage(stage);
                }
            }, this::install);
        });
    }

    // True editable scene preview; same renderer as the canvas and final export.
    static Bitmap sceneCardPreview(Scene design) {
        int side = 160;
        Bitmap bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        try {
            android.graphics.Canvas drawing = new android.graphics.Canvas(bitmap);
            float fit = Math.min(side / (float) design.width(), side / (float) design.height());
            drawing.translate((side - design.width() * fit) / 2, (side - design.height() * fit) / 2);
            drawing.scale(fit, fit);
            SceneRenderer.draw(drawing, design, java.util.Collections.emptyMap());
            return bitmap;
        } catch (RuntimeException | OutOfMemoryError error) {
            bitmap.recycle();
            throw error;
        }
    }

    private void visualGallery(int titleId, String[] names, java.util.function.IntFunction<Bitmap> preview,
                               java.util.function.IntConsumer choose) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(6), dp(12), dp(10));
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(grid);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint(android.R.string.search_go);
        content.addView(search);
        int height = Math.max(180, Math.min(480, getResources().getConfiguration().screenHeightDp / 2));
        content.addView(scroll, new LinearLayout.LayoutParams(-1, dp(height)));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(titleId).setView(content)
                .setNegativeButton(R.string.cancel, null).create();
        java.util.ArrayList<View> cards = new java.util.ArrayList<>();
        java.util.ArrayList<android.widget.ImageView> images = new java.util.ArrayList<>();
        java.util.ArrayList<Bitmap> ownedPreviews = new java.util.ArrayList<>();
        java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();
        int columns = getResources().getConfiguration().screenWidthDp >= 600 ? 4 : 2;
        Runnable arrange = () -> {
            grid.removeAllViews();
            LinearLayout row = null;
            int shown = 0;
            String query = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            for (int i = 0; i < names.length; i++) {
                if (!GallerySearch.matches(names[i], query)) continue;
                if (shown % columns == 0) {
                    row = new LinearLayout(this);
                    grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
                }
                View card = cards.get(i);
                if (card.getParent() instanceof android.view.ViewGroup) {
                    ((android.view.ViewGroup) card.getParent()).removeView(card);
                }
                row.addView(card);
                shown++;
            }
            if (shown == 0) {
                TextView emptyResults = new TextView(this);
                emptyResults.setText(R.string.ui_no_gallery_results);
                emptyResults.setGravity(android.view.Gravity.CENTER);
                emptyResults.setPadding(dp(12), dp(24), dp(12), dp(24));
                grid.addView(emptyResults, new LinearLayout.LayoutParams(-1, -2));
            }
            if (row != null && shown % columns != 0) {
                for (int i = shown % columns; i < columns; i++) {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
                }
            }
        };
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(8), dp(8), dp(8));
            card.setBackground(cardBackground(0xff20232e));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
            cp.setMargins(dp(4), dp(4), dp(4), dp(4));
            card.setLayoutParams(cp);
            android.widget.ImageView image = new android.widget.ImageView(this);
            image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            image.setImageDrawable(new StudioIcon("photo", dp(32)));
            images.add(image);
            card.addView(image, new LinearLayout.LayoutParams(-1, dp(112)));
            TextView label = new TextView(this);
            label.setText(names[i]);
            label.setTextSize(13);
            label.setTextColor(0xffeef0f8);
            label.setGravity(android.view.Gravity.CENTER);
            label.setMaxLines(3);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            label.setMinHeight(dp(40));
            card.addView(label, new LinearLayout.LayoutParams(-1, -2));
            card.setContentDescription(names[i]);
            card.setFocusable(true);
            card.setClickable(true);
            card.setOnClickListener(view -> { dialog.dismiss(); choose.accept(index); });
            cards.add(card);
        }
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { arrange.run(); }
            @Override public void afterTextChanged(android.text.Editable value) {}
        });
        arrange.run();
        dialog.setOnDismissListener(unused -> {
            closed.set(true);
            for (android.widget.ImageView image : images) image.setImageDrawable(null);
            for (Bitmap bitmap : ownedPreviews) bitmap.recycle();
            ownedPreviews.clear();
        });
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                        | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        THUMBNAILS.execute(() -> {
            for (int i = 0; i < names.length && !closed.get(); i++) {
                final int index = i;
                Bitmap bitmap;
                try {
                    bitmap = preview.apply(index);
                } catch (RuntimeException | OutOfMemoryError error) {
                    continue;
                }
                if (bitmap == null) continue;
                runOnUiThread(() -> {
                    if (closed.get() || isDestroyed() || isFinishing()) {
                        bitmap.recycle();
                        return;
                    }
                    ownedPreviews.add(bitmap);
                    images.get(index).setImageBitmap(bitmap);
                });
            }
        });
    }

    private void importPhoto(Uri uri, boolean addLayer) {
        if (addLayer && (scene == null || scene.layers().length() >= ProjectStore.MAX_LAYERS)) {
            toast(R.string.layer_limit);
            return;
        }
        if (busy) return;
        closePanel();
        File target = project;
        Scene base = scene;
        String photo = getString(R.string.photo);
        String name = getString(R.string.untitled);
        runJob(() -> {
            File folder = addLayer ? target : store.create();
            File asset;
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                asset = store.importAsset(folder, input);
            }
            try {
                int[] dimensions = new int[2];
                Bitmap preview = ProjectStore.preview(asset, dimensions);
                float reduction = Math.min(1, ProjectStore.MAX_EDGE / (float) Math.max(dimensions[0], dimensions[1]));
                int width = Math.max(1, Math.round(dimensions[0] * reduction));
                int height = Math.max(1, Math.round(dimensions[1] * reduction));
                Scene next = addLayer ? base.copy() : Scene.create(name, width, height);
                float fit = Math.min(1, Math.min(next.width() / (float) width,
                        next.height() / (float) height));
                float w = width * fit, h = height * fit;
                JSONObject layer = Scene.layer("image", photo, (next.width() - w) / 2,
                        (next.height() - h) / 2, w, h);
                Scene.put(layer, "asset", asset.getName());
                next.layers().put(layer);
                store.save(folder, next);
                return new Loaded(folder, next, java.util.Collections.singletonMap(asset.getName(), preview));
            } catch (Exception | OutOfMemoryError error) {
                asset.delete();
                throw error;
            }
        }, loaded -> {
            if (addLayer) {
                cache(loaded.assets);
                commit(loaded.scene, loaded.scene.layers().length() - 1);
                refreshAssets();
            } else {
                install(loaded);
            }
        });
    }

    private void blank() {
        blank(1080, 1080);
    }

    private void blank(int width, int height) {
        if (busy) return;
        String name = getString(R.string.untitled);
        runJob(() -> {
            File folder = store.create();
            Scene next = Scene.create(name, width, height);
            store.save(folder, next);
            return new Loaded(folder, next, java.util.Collections.emptyMap());
        }, this::install);
    }

    private void customBlank() {
        if (busy) return;
        LinearLayout dimensions = new LinearLayout(this);
        dimensions.setOrientation(LinearLayout.VERTICAL);
        dimensions.setPadding(dp(20), dp(8), dp(20), dp(8));
        EditText width = exportNumber(dimensions, R.string.output_width, 1080);
        EditText height = exportNumber(dimensions, R.string.output_height, 1080);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.custom_canvas).setView(dimensions)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.apply, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int w = Integer.parseInt(width.getText().toString());
                int h = Integer.parseInt(height.getText().toString());
                if (w < 1 || h < 1 || w > ProjectStore.MAX_EDGE || h > ProjectStore.MAX_EDGE) {
                    throw new NumberFormatException();
                }
                dialog.dismiss();
                blank(w, h);
            } catch (NumberFormatException exception) {
                toast(R.string.invalid_canvas);
            }
        }));
        dialog.show();
    }

    private void projects() {
        projectList(false);
    }

    private void projectList(boolean trash) {
        if (busy) return;
        runJob(() -> {
            File[] files = store.list(trash);
            String[] names = new String[files.length];
            for (int i = 0; i < files.length; i++) {
                try {
                    names[i] = store.inspect(files[i]).data.optString("title") + "  ·  "
                            + java.text.DateFormat.getDateTimeInstance().format(
                                    new java.util.Date(new File(files[i], "scene.json").lastModified()));
                } catch (Exception error) {
                    names[i] = getString(R.string.failed);
                }
            }
            return new ProjectList(files, names);
        }, list -> showProjects(list, trash));
    }

    private void showProjects(ProjectList projects, boolean trash) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(trash ? R.string.trash : R.string.projects)
                .setNegativeButton(R.string.cancel, null);
        if (!trash) builder.setNeutralButton(R.string.project_options, (menu, index) -> projectOptions());
        if (projects.names.length == 0) {
            builder.setMessage(trash ? R.string.trash_empty : R.string.projects_empty).show();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(4), dp(16), 0);
        EditText search = new EditText(this);
        search.setHint(R.string.project_search);
        search.setSingleLine();
        root.addView(search);
        android.widget.Spinner sort = new android.widget.Spinner(this);
        sort.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                labels(R.string.sort_recent, R.string.sort_title)));
        root.addView(sort);
        android.widget.ListView list = new android.widget.ListView(this);
        int listHeight = Math.max(180, Math.min(420, getResources().getConfiguration().screenHeightDp / 2));
        root.addView(list, new LinearLayout.LayoutParams(-1, dp(listHeight)));
        list.setDivider(null);
        list.setDividerHeight(0);
        ProjectRows rows = new ProjectRows(projects);
        list.setAdapter(rows);
        java.util.ArrayList<Integer> shown = new java.util.ArrayList<>();
        Runnable refresh = () -> {
            shown.clear();
            shown.addAll(ProjectCatalog.matches(projects.names, search.getText().toString(),
                    sort.getSelectedItemPosition() == 1));
            rows.clear();
            rows.addAll(shown);
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(android.text.Editable text) {}
        });
        sort.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                refresh.run();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        AlertDialog dialog = builder.setView(root).create();
        list.setOnItemClickListener((parent, view, position, id) -> {
            dialog.dismiss();
            File file = projects.files[shown.get(position)];
            if (trash) manageTrashed(file);
            else open(file);
        });
        dialog.setOnDismissListener(unused -> { rows.closed = true; rows.thumbnails.evictAll(); });
        dialog.show();
        refresh.run();
    }

    // Generate only visible previews, off the UI thread, with a bounded cache and queue.
    // Use the same compositing renderer as export, not an unedited source photo.
    static Bitmap projectThumbnail(File folder, Scene saved) throws IOException {
        float scale = Math.min(1f, 192f / Math.max(saved.width(), saved.height()));
        return SceneRenderer.render(folder, saved, false,
                Math.max(1, Math.round(saved.width() * scale)),
                Math.max(1, Math.round(saved.height() * scale)));
    }

    private final class ProjectRows extends android.widget.ArrayAdapter<Integer> {
        private final ProjectList projects;
        private final LruCache<Integer, Bitmap> thumbnails = new LruCache<>(24);
        private final java.util.Set<Integer> pending = new java.util.HashSet<>();
        private final java.util.Set<Integer> failed = new java.util.HashSet<>();
        private boolean closed;

        ProjectRows(ProjectList projects) {
            super(MainActivity.this, android.R.layout.simple_list_item_1, new java.util.ArrayList<Integer>());
            this.projects = projects;
        }

        @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
            int index = getItem(position);
            LinearLayout row;
            android.widget.ImageView image;
            TextView name;
            if (recycled instanceof LinearLayout && recycled.getTag() instanceof android.widget.ImageView) {
                row = (LinearLayout) recycled;
                image = (android.widget.ImageView) row.getTag();
                name = (TextView) row.getChildAt(1);
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(dp(6), dp(6), dp(6), dp(6));
                image = new android.widget.ImageView(MainActivity.this);
                image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                image.setBackgroundColor(0xff141620);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(image, new LinearLayout.LayoutParams(dp(76), dp(76)));
                name = new TextView(MainActivity.this);
                name.setTextColor(0xffeef0f8);
                name.setTextSize(14);
                name.setPadding(dp(12), 0, dp(4), 0);
                name.setMaxLines(3);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                row.setTag(image);
            }
            name.setText(projects.names[index]);
            Bitmap preview = thumbnails.get(index);
            if (preview != null) image.setImageBitmap(preview);
            else {
                image.setImageDrawable(new StudioIcon("photo", dp(36)));
                if (!closed && !failed.contains(index) && pending.size() < 8 && pending.add(index)) {
                    THUMBNAILS.execute(() -> {
                        Bitmap result = null;
                        try {
                            File folder = projects.files[index];
                            result = projectThumbnail(folder, store.inspect(folder));
                        } catch (Exception | OutOfMemoryError ignored) {
                            // A missing or corrupt project remains selectable with a placeholder.
                        }
                        Bitmap completed = result;
                        runOnUiThread(() -> {
                            pending.remove(index);
                            if (closed || isDestroyed() || isFinishing()) {
                                if (completed != null) completed.recycle();
                                return;
                            }
                            if (completed != null) thumbnails.put(index, completed);
                            else failed.add(index);
                            notifyDataSetChanged();
                        });
                    });
                }
            }
            return row;
        }
    }

    private void projectOptions() {
        boolean hasProject = project != null;
        int[] actions = hasProject
                ? new int[]{R.string.rename, R.string.duplicate_project, R.string.move_trash, R.string.trash}
                : new int[]{R.string.trash};
        new AlertDialog.Builder(this).setTitle(R.string.project_options)
                .setItems(labels(actions), (dialog, index) -> {
                    int action = actions[index];
                    if (action == R.string.rename) rename();
                    else if (action == R.string.duplicate_project) duplicateProject();
                    else if (action == R.string.move_trash) trashProject();
                    else projectList(true);
                }).show();
    }

    private void duplicateProject() {
        File folder = project;
        Scene copy = scene.copy();
        String original = scene.data.optString("title");
        String title = original.substring(0, original.offsetByCodePoints(0, Math.min(225,
                original.codePointCount(0, original.length()))));
        Scene.put(copy.data, "title", getString(R.string.project_copy, title));
        runJob(() -> loadProject(store.duplicate(folder, copy)), this::install);
    }

    private void trashProject() {
        File folder = project;
        runJob(() -> {
            store.trash(folder);
            return null;
        }, unused -> {
            closePanel();
            project = null;
            scene = null;
            selected = -1;
            revision++;
            saveFailed = false;
            undo.clear();
            redo.clear();
            previews.evictAll();
            getPreferences(MODE_PRIVATE).edit().remove("project").apply();
            applyScene();
        });
    }

    private void manageTrashed(File folder) {
        new AlertDialog.Builder(this).setTitle(R.string.trash)
                .setItems(labels(R.string.restore_project, R.string.delete_project), (dialog, index) -> {
                    if (index == 0) runJob(() -> loadProject(store.restore(folder)), this::install);
                    else new AlertDialog.Builder(this).setTitle(R.string.delete_project)
                            .setMessage(R.string.confirm_delete)
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.delete_project, (confirm, button) -> runJob(() -> {
                                store.deleteTrashed(folder);
                                return null;
                            }, unused -> projectList(true))).show();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private static final class ProjectList {
        final File[] files;
        final String[] names;

        ProjectList(File[] files, String[] names) {
            this.files = files;
            this.names = names;
        }
    }

    private void open(File folder) {
        runJob(() -> {
            try {
                return new OpenResult(loadProject(folder), null);
            } catch (IOException | IllegalArgumentException failure) {
                if (failure instanceof ProjectStore.UnsupportedSchemaException
                        || failure instanceof StorageBudget.InsufficientSpaceException) throw failure;
                java.util.List<String> repairable = store.missingAssets(folder);
                if (repairable.isEmpty()) throw failure;
                return new OpenResult(null, repairable);
            }
        }, result -> {
            if (result.loaded != null) install(result.loaded);
            else if (!folder.getName().equals(repairProjectId)) chooseRepair(folder, result.missing);
        });
    }

    private static final class OpenResult {
        final Loaded loaded;
        final java.util.List<String> missing;
        OpenResult(Loaded loaded, java.util.List<String> missing) {
            this.loaded = loaded;
            this.missing = missing;
        }
    }

    private void chooseRepair(File folder, java.util.List<String> missing) {
        if (missing.isEmpty()) { toast(R.string.failed); return; }
        new AlertDialog.Builder(this).setTitle(R.string.qa_repair_title)
                .setItems(missing.toArray(new String[0]), (dialog, index) -> {
                    repairProjectId = folder.getName();
                    repairAssetId = missing.get(index);
                    pick(REPAIR_ASSET);
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private Loaded loadProject(File folder) throws Exception {
        Scene loaded = store.load(folder);
        return new Loaded(folder, loaded, loadAssets(folder, loaded, java.util.Collections.emptyMap()));
    }

    private Map<String, Bitmap> loadAssets(File folder, Scene target, Map<String, Bitmap> existing)
            throws IOException {
        Map<String, Bitmap> images = new HashMap<>();
        try {
        for (int i = 0; i < target.layers().length(); i++) {
            JSONObject layer = target.layer(i);
            if (!"image".equals(layer.optString("type"))) continue;
            for (String key : new String[]{"asset", "personMask"}) {
                String asset = layer.optString(key);
                if (asset.isEmpty() || images.containsKey(asset)) continue;
                Bitmap image = existing.get(asset);
                if (image == null) {
                    File file = ProjectStore.asset(folder, asset);
                    image = "asset".equals(key) ? ProjectStore.preview(file, null) : ProjectStore.decode(file, 192);
                }
                images.put(asset, image);
            }
        }
        return images;
        } catch (IOException | RuntimeException | OutOfMemoryError failure) {
            // Only newly decoded bitmaps are owned by this failed load.
            for (Map.Entry<String, Bitmap> entry : images.entrySet()) {
                if (!existing.containsKey(entry.getKey())) entry.getValue().recycle();
            }
            throw failure;
        }
    }

    private void cache(Map<String, Bitmap> assets) {
        for (Map.Entry<String, Bitmap> asset : assets.entrySet()) {
            previews.put(asset.getKey(), asset.getValue());
        }
    }

    private void install(Loaded loaded) {
        closePanel();
        if (!restoring) {
            homeShowing = false;
            canvasExpanded = false;
        }
        project = loaded.project;
        scene = loaded.scene;
        previews.evictAll();
        cache(loaded.assets);
        selected = scene.layers().length() - 1;
        undo.clear();
        redo.clear();
        revision++;
        saveFailed = false;
        canvas.reset();
        applyScene();
        getPreferences(MODE_PRIVATE).edit().putString("project", project.getName()).apply();

    }

    private void applyScene() {
        updatePage();
        title.setText(scene == null ? getString(R.string.app_name) : scene.data.optString("title"));
        empty.setVisibility(scene == null ? View.VISIBLE : View.GONE);
        undoButton.setEnabled(!undo.isEmpty());
        redoButton.setEnabled(!redo.isEmpty());
        canvas.show(scene, previews.snapshot(), selected);
        refreshStatus();
    }

    private void refreshStatus() {
        if (homeStatus != null) homeStatus.setText(busy ? R.string.working : R.string.local);
        if (busy) status.setText(R.string.working);
        else if (saveFailed) status.setText(R.string.save_failed);
        else if (scene == null) status.setText(R.string.local);
        else status.setText(getString(R.string.dimensions, scene.width(), scene.height()));
    }

    private void refreshAssets() {
        Map<String, Bitmap> available = previews.snapshot();
        for (int i = 0; i < scene.layers().length(); i++) {
            JSONObject layer = scene.layer(i);
            if ("image".equals(layer.optString("type")) && (!available.containsKey(layer.optString("asset"))
                    || (layer.has("personMask") && !available.containsKey(layer.optString("personMask"))))) {
                File folder = project;
                Scene snapshot = scene;
                runJob(() -> loadAssets(folder, snapshot, available), assets -> {
                    cache(assets);
                    applyScene();
                });
                return;
            }
        }
    }

    private void commit(Scene next, int selection) {
        String current = scene.data.toString();
        String updated = next.data.toString();
        if (current.equals(updated)) return;
        if (updated.length() > ProjectStore.MAX_MANIFEST_BYTES / 3) {
            toast(R.string.scene_limit);
            return;
        }
        undo.push(current);
        redo.clear();
        scene = next;
        selected = selection;
        applyScene();
        autosave();
    }

    private void autosave() {
        File folder = project;
        Scene snapshot = scene.copy();
        int current = ++revision;
        IO.execute(() -> {
            boolean failed = false;
            try {
                store.save(folder, snapshot);
            } catch (IOException | RuntimeException error) {
                failed = true;
            }
            boolean result = failed;
            runOnUiThread(() -> {
                if (current != revision || isDestroyed()) return;
                saveFailed = result;
                refreshStatus();
                if (!result && homePage.getVisibility() == View.VISIBLE) refreshRecentProjects();
            });
        });
    }

    private void history(SceneHistory source, SceneHistory destination) {
        if (!ready() || source.isEmpty()) return;
        closePanel();
        String id = scene.layer(selected) == null ? "" : scene.layer(selected).optString("id");
        destination.push(scene.data.toString());
        scene = source.pop();
        selected = -1;
        for (int i = 0; i < scene.layers().length(); i++) {
            if (scene.layer(i).optString("id").equals(id)) selected = i;
        }
        applyScene();
        autosave();
        refreshAssets();
    }

    private void change(Consumer<JSONObject> update) {
        Scene next = scene.copy();
        update.accept(next.layer(selected));
        commit(next, selected);
    }

    private void closePanel() {
        ++filterGeneration;
        panel.removeAllViews();
        drawing = comparing = masking = false;
        canvas.setDrawing(false);
        canvas.setCompare(false);
        canvas.setCrop(null);
        canvas.show(scene, previews.snapshot(), selected);
    }

    private void rename() {
        if (!ready()) return;
        edit(R.string.rename, scene.data.optString("title"), value -> {
            Scene next = scene.copy();
            Scene.put(next.data, "title", value);
            commit(next, selected);
        });
    }

    private void edit(int label, String current, Consumer<String> complete) {
        EditText field = new EditText(this);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | (label == R.string.text
                ? android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        field.setSingleLine(label != R.string.text);
        if (label == R.string.text) field.setMaxLines(6);
        field.setText(current);
        field.setSelection(field.length());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(label).setView(field)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (unused, which) -> {
                    String value = field.getText().toString().trim();
                    if (!value.isEmpty()) complete.accept(value);
                }).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        field.requestFocus();
        dialog.show();
    }

    private void addText() {
        if (!ready()) return;
        closePanel();
        if (scene.layers().length() >= ProjectStore.MAX_LAYERS) {
            toast(R.string.layer_limit);
            return;
        }
        edit(R.string.text, "", value -> {
            Scene next = scene.copy();
            JSONObject layer = Scene.layer("text", getString(R.string.text), next.width() * .07f,
                    next.height() * .65f, next.width() * .86f, next.height() * .3f);
            Scene.put(layer, "text", value);
            Scene.put(layer, "fontSize", Math.max(10, next.width() * .065f));
            next.layers().put(layer);
            commit(next, next.layers().length() - 1);
        });
    }

    private void typography() {
        if (!active("text")) return;
        closePanel();
        int[] entries = {R.string.text, R.string.font, R.string.font_style, R.string.font_size,
                R.string.text_align, R.string.line_spacing, R.string.text_color, R.string.underline, R.string.strike,
                R.string.g2_letter_spacing, R.string.g2_text_outline, R.string.g2_text_outline_color,
                R.string.g2_text_bg, R.string.g2_text_bg_clear, R.string.ui_text_presets,
                R.string.ui_text_gradient, R.string.ui_text_shadow};
        panelHeading(R.string.typography);
        LinearLayout row = rail(panel);
        java.util.function.IntConsumer selectOption = item -> {
            switch (item) {
                case 0:
                    edit(R.string.text, scene.layer(selected).optString("text"),
                            value -> change(layer -> Scene.put(layer, "text", value)));
                    break;
                case 1:
                    fontOptions(false);
                    break;
                case 2:
                    fontOptions(true);
                    break;
                case 3:
                    slider(R.string.font_size, "fontSize", 1,
                            Math.max(256, Math.round(Scene.value(scene.layer(selected), "fontSize", 32))), 32, 1);
                    break;
                case 4:
                    textOption(R.string.text_align, "alignment", new String[]{"start", "center", "end"},
                            R.string.align_start, R.string.align_center, R.string.align_end);
                    break;
                case 5:
                    slider(R.string.line_spacing, "lineSpacing", 75, 200, 100, 100);
                    break;
                case 6:
                    pickColor(scene.layer(selected).optInt("color", -1),
                            color -> change(layer -> {
                                Scene.put(layer, "color", color);
                                layer.remove("textGradientStart");
                                layer.remove("textGradientEnd");
                            }));
                    break;
                case 7:
                    change(layer -> Scene.put(layer, "underline", !layer.optBoolean("underline")));
                    break;
                case 8:
                    change(layer -> Scene.put(layer, "strike", !layer.optBoolean("strike")));
                    break;
                case 9:
                    slider(R.string.g2_letter_spacing, "letterSpacing", -10, 50, 0, 100);
                    break;
                case 10:
                    slider(R.string.g2_text_outline, "textStrokeWidth", 0, 48, 0, 1);
                    break;
                case 11:
                    pickColor(scene.layer(selected).optInt("textStrokeColor", 0xff000000),
                            color -> change(layer -> Scene.put(layer, "textStrokeColor", color)));
                    break;
                case 12:
                    pickColor(scene.layer(selected).optInt("textBgColor", 0xff222222),
                            color -> change(layer -> Scene.put(layer, "textBgColor", color)));
                    break;
                case 13:
                    change(layer -> layer.remove("textBgColor"));
                    break;
                case 14:
                    typographyPresets();
                    break;
                case 15:
                    textGradient();
                    break;
                case 16:
                    textShadow();
                    break;
                default:
                    break;
            }
        };
        for (int i = 0; i < entries.length; i++) {
            final int item = i;
            Button tool = add(row, entries[i], () -> {
                if (active("text")) selectOption.accept(item);
            });
            tool.setCompoundDrawablesWithIntrinsicBounds(null, new StudioIcon("text", dp(22)), null, null);
        }
    }

    private void textGradient() {
        if (!active("text")) return;
        JSONObject source = scene.layer(selected);
        final String id = source.optString("id");
        int[] colors = {source.optInt("textGradientStart", source.optInt("color", -1)),
                source.optInt("textGradientEnd", 0xffb6a1ff)};
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(12), dp(8), dp(12), dp(8));
        View swatch = new View(this);
        options.addView(swatch, new LinearLayout.LayoutParams(-1, dp(56)));
        Runnable update = () -> {
            android.graphics.drawable.GradientDrawable gradient = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, colors.clone());
            gradient.setCornerRadius(dp(8));
            swatch.setBackground(gradient);
        };
        update.run();
        add(options, R.string.ui_gradient_start, () -> StudioColorPicker.show(this, colors[0], color -> {
            colors[0] = color;
            update.run();
        }));
        add(options, R.string.ui_gradient_end, () -> StudioColorPicker.show(this, colors[1], color -> {
            colors[1] = color;
            update.run();
        }));
        new AlertDialog.Builder(this).setTitle(R.string.ui_text_gradient).setView(options)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.reset, (dialog, which) -> {
                    if (active("text") && id.equals(scene.layer(selected).optString("id"))) {
                        change(layer -> {
                            layer.remove("textGradientStart");
                            layer.remove("textGradientEnd");
                        });
                    }
                })
                .setPositiveButton(R.string.apply, (dialog, which) -> {
                    if (active("text") && id.equals(scene.layer(selected).optString("id"))) {
                        change(layer -> {
                            Scene.put(layer, "textGradientStart", colors[0]);
                            Scene.put(layer, "textGradientEnd", colors[1]);
                        });
                    }
                }).show();
    }

    private void textShadow() {
        if (!active("text")) return;
        JSONObject layer = scene.layer(selected);
        final String id = layer.optString("id");
        new AlertDialog.Builder(this).setTitle(R.string.ui_text_shadow)
                .setItems(labels(R.string.ui_shadow_radius, R.string.ui_shadow_x,
                        R.string.ui_shadow_y, R.string.ui_shadow_color, R.string.reset), (dialog, which) -> {
                    if (!active("text") || !id.equals(scene.layer(selected).optString("id"))) return;
                    switch (which) {
                        case 0: slider(R.string.ui_shadow_radius, "shadowRadius", 0, 25, 3, 1); break;
                        case 1: slider(R.string.ui_shadow_x, "shadowDx", -32, 32, 1, 1); break;
                        case 2: slider(R.string.ui_shadow_y, "shadowDy", -32, 32, 2, 1); break;
                        case 3: pickColor(layer.optInt("shadowColor", 0xff000000),
                                color -> change(item -> Scene.put(item, "shadowColor", color))); break;
                        case 4: change(item -> {
                            item.remove("shadowRadius");
                            item.remove("shadowDx");
                            item.remove("shadowDy");
                            item.remove("shadowColor");
                        }); break;
                        default: break;
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void typographyPresets() {
        if (!active("text")) return;
        JSONObject source = scene.layer(selected);
        String id = source.optString("id");
        String sample = source.optString("text");
        int[] names = {R.string.ui_preset_clean, R.string.ui_preset_editorial,
                R.string.ui_preset_outline, R.string.ui_preset_caption};
        String[] choices = labels(names);
        visualGallery(R.string.ui_text_presets, choices,
                index -> TypographyPresets.preview(index, sample.isEmpty() ? choices[index] : sample),
                index -> {
                    if (!active("text") || !id.equals(scene.layer(selected).optString("id"))) return;
                    change(layer -> TypographyPresets.apply(layer, index));
                });
    }

    private void fontOptions(boolean styles) {
        if (!active("text")) return;
        JSONObject layer = scene.layer(selected);
        String id = layer.optString("id");
        String family = layer.optString("fontFamily", "sans-serif");
        int style = layer.optInt("fontStyle", 0);
        String sample = layer.optString("text");
        String[] families = {"sans-serif", "serif", "monospace"};
        int[] labels = styles
                ? new int[]{R.string.normal, R.string.font_bold, R.string.font_italic, R.string.font_bold_italic}
                : new int[]{R.string.font_sans, R.string.font_serif, R.string.font_mono};
        android.widget.ArrayAdapter<Integer> adapter = new android.widget.ArrayAdapter<Integer>(
                this, android.R.layout.simple_list_item_1) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                return StudioToolPreview.fontRow(MainActivity.this, getString(labels[position]), sample,
                        styles ? family : families[position], styles ? position : style,
                        styles ? position == style : families[position].equals(family));
            }
        };
        for (int i = 0; i < labels.length; i++) adapter.add(i);
        new AlertDialog.Builder(this).setTitle(styles ? R.string.font_style : R.string.font)
                .setAdapter(adapter, (dialog, index) -> {
                    if (!active("text") || !id.equals(scene.layer(selected).optString("id"))) return;
                    if (styles) change(item -> Scene.put(item, "fontStyle", index));
                    else change(item -> Scene.put(item, "fontFamily", families[index]));
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void textOption(int title, String key, Object[] values, int... names) {
        new AlertDialog.Builder(this).setTitle(title).setItems(labels(names),
                (dialog, index) -> change(layer -> Scene.put(layer, key, values[index]))).show();
    }

    private int brushOpacity = 100;
    private int brushHardness = 100;
    private String brushSymmetry = "none";

    private void brushSettings() {
        if (!drawing || !ready()) return;
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(16), dp(8), dp(16), dp(8));
        SeekBar opacity = brushSettingSlider(options, R.string.ui_brush_opacity, brushOpacity, 100, 0);
        SeekBar hardness = brushSettingSlider(options, R.string.ui_brush_hardness, brushHardness, 95, 5);
        hardness.setEnabled("airbrush".equals(brush));
        TextView caption = new TextView(this);
        caption.setText(R.string.ui_brush_symmetry);
        options.addView(caption);
        android.widget.RadioGroup choices = new android.widget.RadioGroup(this);
        String[] ids = {"none", "horizontal", "vertical", "quad"};
        int[] labels = {R.string.normal, R.string.ui_symmetry_horizontal, R.string.ui_symmetry_vertical,
                R.string.ui_symmetry_quad};
        for (int i = 0; i < ids.length; i++) {
            android.widget.RadioButton option = new android.widget.RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(labels[i]);
            option.setTag(ids[i]);
            option.setMinHeight(dp(48));
            choices.addView(option);
            if (ids[i].equals(brushSymmetry)) choices.check(option.getId());
        }
        options.addView(choices);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(options);
        new AlertDialog.Builder(this).setTitle(R.string.ui_brush_settings).setView(scroll)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (dialog, which) -> {
                    if (!drawing || !ready()) return;
                    brushOpacity = opacity.getProgress();
                    brushHardness = hardness.getProgress() + 5;
                    View selected = choices.findViewById(choices.getCheckedRadioButtonId());
                    brushSymmetry = selected == null ? "none" : (String) selected.getTag();
                    canvas.setBrushOptions(brushOpacity, brushHardness, brushSymmetry);
                }).show();
    }

    private SeekBar brushSettingSlider(LinearLayout parent, int title, int initial, int max, int offset) {
        TextView label = new TextView(this);
        label.setText(getString(R.string.parameter, getString(title), initial));
        parent.addView(label);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(initial - offset);
        bar.setContentDescription(getText(title));
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) {}
            @Override public void onProgressChanged(SeekBar view, int value, boolean user) {
                label.setText(getString(R.string.parameter, getString(title), value + offset));
            }
        });
        return bar;
    }

    private void drawMode() {
        if (!ready()) return;
        if (drawing) { closePanel(); return; }
        closePanel();
        drawing = true;
        canvas.setDrawing(true);
        canvas.setBrush(brush, brushColor, brushSize);
        canvas.setBrushOptions(brushOpacity, brushHardness, brushSymmetry);
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView caption = new TextView(this);
        caption.setText(R.string.draw);
        caption.setTextColor(0xfff4f0ff);
        caption.setTextSize(16);
        caption.setPadding(dp(12), 0, 0, 0);
        heading.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
        add(heading, R.string.done_drawing, this::closePanel);
        panel.addView(heading);
        LinearLayout brushes = rail(panel);
        add(brushes, R.string.ui_brush_settings, this::brushSettings);
        String[] ids = {"pen", "marker", "pencil", "ink", "airbrush", "neon", "eraser"};
        int[] names = {R.string.pen, R.string.marker, R.string.g2_pencil,
                R.string.g2_ink, R.string.g2_airbrush, R.string.g2_neon_brush, R.string.eraser};
        Button[] buttons = new Button[ids.length];
        for (int i = 0; i < ids.length; i++) {
            final int index = i;
            Button button = add(brushes, names[i], () -> {
                brush = ids[index];
                canvas.setBrush(brush, brushColor, brushSize);
                for (int j = 0; j < buttons.length; j++) buttons[j].setSelected(j == index);
            });
            button.setSelected(ids[i].equals(brush));
            android.graphics.drawable.BitmapDrawable preview = new android.graphics.drawable.BitmapDrawable(
                    getResources(), StudioToolPreview.brush(ids[i]));
            preview.setBounds(0, 0, dp(64), dp(32));
            button.setCompoundDrawables(null, preview, null, null);
            buttons[i] = button;
        }
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView sizeLabel = new TextView(this);
        sizeLabel.setTextColor(0xfff4f0ff);
        sizeLabel.setText(getString(R.string.parameter, getString(R.string.stroke_width), brushSize));
        controls.addView(sizeLabel);
        SeekBar width = new SeekBar(this);
        width.setContentDescription(getText(R.string.stroke_width));
        width.setMax(127);
        width.setProgress(brushSize - 1);
        width.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffb6a1ff));
        controls.addView(width, new LinearLayout.LayoutParams(0, -2, 1));
        width.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                brushSize = value + 1;
                sizeLabel.setText(getString(R.string.parameter, getString(R.string.stroke_width), brushSize));
                canvas.setBrush(brush, brushColor, brushSize);
            }
        });
        panel.addView(controls);
        LinearLayout colors = rail(panel);
        int[] palette = {0xffffffff, 0xff000000, 0xffef4444, 0xfff59e0b, 0xff22c55e,
                0xff22d3ee, 0xff3b82f6, 0xffa855f7, 0xffec4899};
        for (int value : palette) {
            View swatch = new View(this);
            android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(value);
            circle.setStroke(dp(1), 0xff8a8799);
            android.graphics.drawable.GradientDrawable chosen = new android.graphics.drawable.GradientDrawable();
            chosen.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            chosen.setColor(value);
            chosen.setStroke(dp(3), 0xffb6a1ff);
            android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
            states.addState(new int[]{android.R.attr.state_selected}, chosen);
            states.addState(new int[]{}, circle);
            swatch.setBackground(states);
            swatch.setContentDescription(String.format(java.util.Locale.ROOT, "#%06X", value & 0xffffff));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            colors.addView(swatch, lp);
            swatch.setFocusable(true);
            swatch.setSelected(brushColor == value);
            swatch.setOnClickListener(view -> {
                for (int i = 0; i < colors.getChildCount(); i++) colors.getChildAt(i).setSelected(false);
                view.setSelected(true);
                brushColor = value;
                canvas.setBrush(brush, brushColor, brushSize);
            });
        }
        add(colors, R.string.color, () -> pickColor(brushColor, color -> {
            brushColor = color;
            for (int i = 0; i < palette.length; i++) colors.getChildAt(i).setSelected(palette[i] == color);
            canvas.setBrush(brush, brushColor, brushSize);
        }));
    }

    private void shapes() {
        creativeVectors(true);
    }

    private void stickers() {
        creativeVectors(false);
    }

    private void creativeVectors(boolean basic) {
        if (!ready()) return;
        if (scene.layers().length() >= ProjectStore.MAX_LAYERS) {
            toast(R.string.layer_limit);
            return;
        }
        closePanel();
        java.util.ArrayList<com.kp.artstudio.creative.assets.ShapeAndStickerCatalog.AssetSpec> assets =
                new java.util.ArrayList<>();
        for (com.kp.artstudio.creative.assets.ShapeAndStickerCatalog.AssetSpec asset :
                com.kp.artstudio.creative.assets.ShapeAndStickerCatalog.all()) {
            if ("basic".equals(asset.category) == basic) assets.add(asset);
        }
        String[] choices = new String[assets.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = assets.get(i).label;
        visualGallery(basic ? R.string.shapes : R.string.stickers, choices,
                index -> vectorCardPreview(assets.get(index).id), index -> {
                    Scene next = scene.copy();
                    float size = Math.min(next.width(), next.height()) * .4f;
                    JSONObject layer = Scene.layer("shape", choices[index], (next.width() - size) / 2,
                            (next.height() - size) / 2, size, size);
                    Scene.put(layer, "shape", assets.get(index).id);
                    next.layers().put(layer);
                    commit(next, next.layers().length() - 1);
                });
    }

    static Bitmap vectorCardPreview(String id) {
        Scene sample = Scene.create("", 160, 160);
        JSONObject layer = Scene.layer("shape", id, 20, 20, 120, 120);
        Scene.put(layer, "shape", id);
        Scene.put(layer, "color", 0xffb6a1ff);
        sample.layers().put(layer);
        return sceneCardPreview(sample);
    }

    private void addVector(int title, String[] kinds, int... entries) {
        if (!ready()) return;
        if (scene.layers().length() >= ProjectStore.MAX_LAYERS) {
            toast(R.string.layer_limit);
            return;
        }
        closePanel();
        new AlertDialog.Builder(this).setTitle(title).setItems(labels(entries), (dialog, index) -> {
            Scene next = scene.copy();
            float size = Math.min(next.width(), next.height()) * .4f;
            JSONObject layer = Scene.layer("shape", getString(entries[index]), (next.width() - size) / 2,
                    (next.height() - size) / 2, size, size);
            Scene.put(layer, "shape", kinds[index]);
            next.layers().put(layer);
            commit(next, next.layers().length() - 1);
        }).show();
    }

    private void pickColor(int initial, Consumer<Integer> apply) {
        StudioColorPicker.show(this, initial, apply, () -> pickCanvasColor(apply));
    }

    private void pickCanvasColor(Consumer<Integer> apply) {
        if (!ready()) return;
        Scene snapshot = scene.copy();
        File folder = project;
        CanvasColorSampler sampler = new CanvasColorSampler(this);
        android.widget.ScrollView samplerScroll = new android.widget.ScrollView(this);
        samplerScroll.addView(sampler);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.ui_eyedropper)
                .setView(samplerScroll).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, null).create();
        java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();
        sampler.setColorListener(color -> {
            if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(color != null);
        });
        dialog.setOnShowListener(unused -> {
            Button confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            confirm.setEnabled(false);
            confirm.setOnClickListener(view -> {
                Integer color = sampler.selectedColor();
                if (color == null) return;
                dialog.dismiss();
                apply.accept(color);
            });
        });
        dialog.setOnDismissListener(unused -> {
            closed.set(true);
            sampler.release();
        });
        dialog.show();
        THUMBNAILS.execute(() -> {
            Bitmap preview;
            try {
                preview = ExportPreview.render(folder, snapshot, false, snapshot.width(), snapshot.height());
            } catch (IOException | RuntimeException | OutOfMemoryError error) {
                runOnUiThread(() -> {
                    if (!closed.get() && !isDestroyed()) sampler.failed();
                });
                return;
            }
            runOnUiThread(() -> {
                if (closed.get() || isDestroyed() || isFinishing()) {
                    preview.recycle();
                    return;
                }
                sampler.setBitmap(preview);
            });
        });
    }

    private void compare() {
        if (!ready()) return;
        if (comparing) {
            closePanel();
            return;
        }
        closePanel();
        comparing = true;
        canvas.setCompare(true);
        add(rail(panel), R.string.done_compare, this::closePanel);
    }

    @Override public void select(int index) {
        if (!busy && panel.getChildCount() == 0) {
            selected = index;
            canvas.show(scene, previews.snapshot(), selected);
        }
    }

    @Override public void move(float x, float y) {
        if (panel.getChildCount() > 0 || !active(null)) return;
        change(layer -> {
            Scene.put(layer, "x", Math.max(-30000, Math.min(30000, Scene.value(layer, "x", 0) + x)));
            Scene.put(layer, "y", Math.max(-30000, Math.min(30000, Scene.value(layer, "y", 0) + y)));
        });
    }

    @Override public void resize(RectF bounds) {
        if (panel.getChildCount() > 0 || !active(null)) return;
        change(layer -> EditorCanvas.resizeLayer(layer, bounds));
    }

    private File modelFile() {
        return new File(getFilesDir(), "pphumanseg.onnx");
    }

    private void modelMenu() {
        if (busy) return;
        File model = modelFile();
        boolean installed = model.isFile();
        int[] actions = installed
                ? new int[]{R.string.apply, R.string.clear_person_cutout, R.string.remove_model, R.string.model_source}
                : new int[]{R.string.apply, R.string.install_model, R.string.model_source, R.string.clear_person_cutout};
        new AlertDialog.Builder(this).setTitle(R.string.person_cutout)
                .setItems(labels(actions), (dialog, index) -> {
                    int action = actions[index];
                    if (action == R.string.apply) {
                        if (model.exists()) applyPersonCutout(model);
                        else applyOfflineCutout();
                    }
                    else if (action == R.string.clear_person_cutout) {
                        if (active("image")) change(layer -> layer.remove("personMask"));
                    } else if (action == R.string.remove_model) {
                        runJob(() -> {
                            if (model.exists() && !model.delete()) throw new IOException("Model removal failed");
                            return null;
                        }, unused -> toast(R.string.model_removed));
                    } else if (action == R.string.install_model) {
                        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                                .addCategory(Intent.CATEGORY_OPENABLE);
                        startActivityForResult(picker, INSTALL_MODEL);
                    } else {
                        TextView link = new TextView(this);
                        link.setPadding(dp(20), dp(8), dp(20), dp(8));
                        link.setTextIsSelectable(true);
                        link.setText(R.string.model_source_url);
                        new AlertDialog.Builder(this).setTitle(R.string.model_required).setView(link)
                                .setPositiveButton(R.string.done, null).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void applyPersonCutout(File model) {
        applyGeneratedMask(bitmap -> PersonSegmentation.mask(model, bitmap));
    }

    /** Deterministic offline fallback; no model download or network is required. */
    private void applyOfflineCutout() {
        applyGeneratedMask(source -> {
            int width = source.getWidth(), height = source.getHeight();
            int[] pixels = new int[width * height];
            source.getPixels(pixels, 0, width, 0, 0, width, height);
            int[] cutout = com.kp.artstudio.creative.ai.OfflineAiEngine.removeBackground(
                    pixels, width, height, 42, Math.max(1, Math.min(8, Math.min(width, height) / 64)));
            Bitmap mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            for (int i = 0; i < cutout.length; i++) {
                cutout[i] = ((cutout[i] >>> 24) << 24) | 0x00ffffff;
            }
            mask.setPixels(cutout, 0, width, 0, 0, width, height);
            return mask;
        });
    }

    private void colorKey() {
        if (!active("image")) return;
        edit(R.string.color_key_prompt, "#00FF00", value -> {
            if (!value.matches("#[0-9a-fA-F]{6}")) {
                toast(R.string.invalid_color);
                return;
            }
            int key = android.graphics.Color.parseColor(value);
            SeekBar threshold = new SeekBar(this);
            threshold.setContentDescription(getText(R.string.color_key_tolerance));
            threshold.setMax(200);
            threshold.setProgress(55);
            new AlertDialog.Builder(this).setTitle(R.string.color_key_tolerance).setView(threshold)
                    .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.apply, (dialog, index) -> {
                        int tolerance = threshold.getProgress();
                        applyGeneratedMask(bitmap -> ColorKey.mask(bitmap, key, tolerance));
                    }).show();
        });
    }

    private interface MaskGenerator {
        Bitmap mask(Bitmap source) throws Exception;
    }

    private void applyGeneratedMask(MaskGenerator generator) {
        if (!active("image")) return;
        if (scene.layer(selected).optBoolean("cover")) {
            toast(R.string.person_cutout_collage);
            return;
        }
        closePanel();
        File folder = project;
        Scene next = scene.copy();
        int index = selected;
        JSONObject layer = next.layer(index);
        runJob(() -> {
            Bitmap source = ProjectStore.decode(ProjectStore.asset(folder, layer.optString("asset")), 768);
            Bitmap mask;
            try {
                mask = generator.mask(source);
            } finally {
                source.recycle();
            }
            try {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                if (!mask.compress(Bitmap.CompressFormat.PNG, 100, bytes)) throw new IOException("Mask encoding failed");
                File asset = store.importAsset(folder, new java.io.ByteArrayInputStream(bytes.toByteArray()));
                Scene.put(layer, "personMask", asset.getName());
                Bitmap preview = ProjectStore.decode(asset, 192);
                return new Loaded(folder, next, java.util.Collections.singletonMap(asset.getName(), preview));
            } finally {
                mask.recycle();
            }
        }, result -> {
            cache(result.assets);
            commit(result.scene, index);
            refreshAssets();
        });
    }

    private void maskPanel() {
        if (!active("image") || scene.layer(selected).optBoolean("hidden")) return;
        closePanel();
        masking = true;
        LinearLayout row = rail(panel);
        add(row, R.string.erase_mask, () -> changeMaskMode(row, 0));
        add(row, R.string.restore_mask, () -> changeMaskMode(row, 1));
        add(row, R.string.lasso_erase, () -> changeMaskMode(row, 2));
        add(row, R.string.lasso_keep, () -> changeMaskMode(row, 3));
        add(row, R.string.stroke_width, () -> maskSize(row));
        add(row, R.string.clear_mask, () -> change(layer -> layer.remove("mask")));
        add(row, R.string.done, this::closePanel);
        changeMaskMode(row, 0);
    }

    private void changeMaskMode(LinearLayout row, int mode) {
        restoringMask = mode == 1;
        maskLasso = mode >= 2;
        maskOutside = mode == 3;
        canvas.setMasking(restoringMask, maskLasso, maskOutside, maskWidth / 1000f);
        for (int i = 0; i < 4; i++) row.getChildAt(i).setEnabled(i != mode);
        row.getChildAt(4).setEnabled(!maskLasso);
    }

    private void maskSize(LinearLayout row) {
        SeekBar width = new SeekBar(this);
        width.setContentDescription(getText(R.string.stroke_width));
        width.setMax(245);
        width.setProgress(maskWidth - 5);
        new AlertDialog.Builder(this).setTitle(R.string.stroke_width).setView(width)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (dialog, index) -> {
                    maskWidth = width.getProgress() + 5;
                    changeMaskMode(row, restoringMask ? 1 : 0);
                }).show();
    }

    @Override public void stroke(JSONArray points) {
        if (masking && active("image")) {
            JSONArray mask = scene.layer(selected).optJSONArray("mask");
            if (mask != null && mask.length() >= PhotoMask.MAX_STROKES) {
                toast(R.string.mask_limit);
                return;
            }
            Scene next = scene.copy();
            PhotoMask.add(next, selected, points, restoringMask, maskLasso, maskOutside, maskWidth / 1000f);
            commit(next, selected);
            return;
        }
        if (!drawing || !ready()) return;
        if (scene.layers().length() >= ProjectStore.MAX_LAYERS) {
            toast(R.string.layer_limit);
            return;
        }
        Scene next = scene.copy();
        next.layers().put(canvas.strokeLayer(getString(R.string.draw), next, points));
        commit(next, next.layers().length() - 1);
    }

    private void layers() {
        if (!ready()) return;
        closePanel();
        int count = scene.layers().length();
        if (count == 0) {
            toast(R.string.no_layers);
            return;
        }
        java.util.ArrayList<Integer> order = new java.util.ArrayList<>();
        for (int i = count - 1; i >= 0; i--) order.add(i);
        android.widget.ArrayAdapter<Integer> adapter = new android.widget.ArrayAdapter<Integer>(
                this, android.R.layout.simple_list_item_1, order) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                int index = getItem(position);
                return layerInspectorRow(MainActivity.this, scene.layer(index), index == selected);
            }
        };
        new AlertDialog.Builder(this).setTitle(R.string.layers)
                .setAdapter(adapter, (dialog, index) -> {
                    selected = order.get(index);
                    applyScene();
                    layerActions();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    static TextView layerInspectorRow(android.content.Context context, JSONObject layer, boolean current) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView row = new TextView(context);
        String type = layer.optString("type");
        int typeLabel;
        String icon;
        switch (type) {
            case "image": typeLabel = R.string.photo_tools; icon = "photo"; break;
            case "text": typeLabel = R.string.text; icon = "text"; break;
            case "stroke": typeLabel = R.string.draw; icon = "pen"; break;
            case "shape": typeLabel = R.string.shapes; icon = "shapes"; break;
            default: typeLabel = R.string.layers; icon = "layers"; break;
        }
        String name = layer.optString("title");
        if (name.trim().isEmpty()) name = context.getString(typeLabel);
        String label = name + "\n" + context.getString(typeLabel)
                + (layer.optBoolean("hidden") ? " · " + context.getString(R.string.hidden) : "")
                + (layer.optBoolean("locked") ? " · " + context.getString(R.string.locked) : "");
        row.setText(label);
        row.setContentDescription(label);
        row.setSelected(current);
        row.setTextSize(14);
        row.setTextColor(current ? 0xffe3dafa : 0xffeef0f8);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinHeight(Math.round(64 * density));
        row.setPadding(Math.round(16 * density), Math.round(8 * density),
                Math.round(16 * density), Math.round(8 * density));
        row.setCompoundDrawablesWithIntrinsicBounds(new StudioIcon(icon, Math.round(26 * density)), null, null, null);
        row.setCompoundDrawablePadding(Math.round(14 * density));
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(current ? 0xff38304e : 0xff20232e);
        background.setCornerRadius(Math.round(8 * density));
        if (current) background.setStroke(Math.max(1, Math.round(density)), 0xffb6a1ff);
        row.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33b6a1ff), background, null));
        return row;
    }

    private void layerActions() {
        JSONObject layer = scene.layer(selected);
        if (layer == null) return;
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView name = layerInspectorRow(this, layer, true);
        heading.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        add(heading, R.string.done, this::closePanel);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = rail(panel);
        add(row, layer.optBoolean("hidden") ? R.string.show : R.string.hide,
                () -> { change(item -> Scene.put(item, "hidden", !item.optBoolean("hidden"))); closePanel(); });
        add(row, layer.optBoolean("locked") ? R.string.unlock : R.string.lock,
                () -> { change(item -> Scene.put(item, "locked", !item.optBoolean("locked"))); closePanel(); });
        if (layer.optBoolean("locked")) return;
        add(row, R.string.up, () -> reorder(1)).setEnabled(selected < scene.layers().length() - 1);
        add(row, R.string.down, () -> reorder(-1)).setEnabled(selected > 0);
        add(row, R.string.opacity, () -> slider(R.string.opacity, "opacity", 0, 100, 100, 100));
        add(row, R.string.angle, () -> slider(R.string.angle, "angle", -180, 180, 0, 1));
        add(row, R.string.scale, this::scaleLayer);
        add(row, R.string.duplicate, this::duplicateLayer);
        if ("image".equals(layer.optString("type"))) add(row, R.string.blend, this::blend);
        if (layer.optBoolean("cover")) add(row, R.string.photo_frame, this::frameSettings);
        if ("shape".equals(layer.optString("type")) || "stroke".equals(layer.optString("type"))) {
            add(row, R.string.color, () -> pickColor(layer.optInt("color", 0xff64e6ca),
                    color -> change(item -> Scene.put(item, "color", color))));
        }
        if ("text".equals(layer.optString("type"))) add(row, R.string.text, () ->
                edit(R.string.text, layer.optString("text"), value -> change(item -> Scene.put(item, "text", value))));
        add(row, R.string.rename, () -> edit(R.string.rename, layer.optString("title"),
                value -> change(item -> Scene.put(item, "title", value))));
        add(row, R.string.delete, () -> {
            Scene next = scene.copy();
            next.layers().remove(selected);
            commit(next, Math.min(selected, next.layers().length() - 1));
            closePanel();
        });
    }

    private void frameSettings() {
        int[] names = {R.string.frame_zoom, R.string.frame_x, R.string.frame_y, R.string.frame_round};
        String[] keys = {"frameZoom", "frameX", "frameY", "frameRound"};
        int[][] ranges = {{100, 300, 100}, {-100, 100, 0}, {-100, 100, 0}, {0, 50, 0}};
        new AlertDialog.Builder(this).setTitle(R.string.photo_frame).setItems(labels(names), (dialog, index) -> {
            int[] range = ranges[index];
            slider(names[index], keys[index], range[0], range[1], range[2], 100);
        }).show();
    }

    private void duplicateLayer() {
        if (scene.layers().length() >= ProjectStore.MAX_LAYERS) {
            toast(R.string.layer_limit);
            return;
        }
        Scene next = scene.copy();
        try {
            JSONObject layer = new JSONObject(next.layer(selected).toString());
            Scene.put(layer, "id", java.util.UUID.randomUUID().toString());
            next.layers().put(layer);
        } catch (org.json.JSONException error) {
            throw new IllegalStateException(error);
        }
        commit(next, next.layers().length() - 1);
        closePanel();
    }

    private void scaleLayer() {
        String[] scales = {"50%", "75%", "125%", "150%", "200%"};
        float[] factors = {.5f, .75f, 1.25f, 1.5f, 2};
        new AlertDialog.Builder(this).setTitle(R.string.scale).setItems(scales, (dialog, index) ->
                change(layer -> {
                    RectF bounds = SceneRenderer.bounds(layer);
                    float factor = factors[index];
                    float width = Math.max(1, Math.min(8192, bounds.width() * factor));
                    float height = Math.max(1, Math.min(8192, bounds.height() * factor));
                    Scene.put(layer, "x", bounds.centerX() - width / 2);
                    Scene.put(layer, "y", bounds.centerY() - height / 2);
                    Scene.put(layer, "w", width);
                    Scene.put(layer, "h", height);
                    if ("text".equals(layer.optString("type"))) {
                        Scene.put(layer, "fontSize", Math.max(1, Math.min(8192, Scene.value(layer, "fontSize", 32) * width / bounds.width())));
                    }
                })).show();
    }

    private void reorder(int delta) {
        int destination = selected + delta;
        if (destination < 0 || destination >= scene.layers().length()) return;
        Scene next = scene.copy();
        JSONObject moving = next.layer(selected);
        try {
            next.layers().put(selected, next.layer(destination));
            next.layers().put(destination, moving);
        } catch (org.json.JSONException error) {
            throw new IllegalStateException(error);
        }
        commit(next, destination);
        closePanel();
        layerActions();
    }

    private void blend() {
        int[] entries = {R.string.normal, R.string.screen, R.string.multiply, R.string.overlay,
                R.string.darken, R.string.lighten, R.string.difference, R.string.add_blend, R.string.exclusion,
                R.string.soft_light, R.string.hard_light, R.string.color_dodge, R.string.color_burn,
                R.string.hue_blend, R.string.saturation, R.string.color_blend, R.string.luminosity};
        new AlertDialog.Builder(this).setTitle(R.string.blend)
                .setItems(labels(java.util.Arrays.copyOf(entries, LayerBlend.supportedCount())),
                        (dialog, index) -> change(layer -> Scene.put(layer, "blend", LayerBlend.MODES[index])))
                .show();
    }

    private String[] labels(int... ids) {
        String[] values = new String[ids.length];
        for (int i = 0; i < ids.length; i++) values[i] = getString(ids[i]);
        return values;
    }

    private void adjust() {
        if (!active("image")) return;
        int[] names = {R.string.brightness, R.string.contrast, R.string.saturation, R.string.exposure,
                R.string.temperature, R.string.tint, R.string.fade,
                R.string.g2_vibrance, R.string.g2_highlights, R.string.g2_shadows,
                R.string.g2_whites, R.string.g2_blacks, R.string.g2_gamma, R.string.g2_hue,
                R.string.g2_clarity, R.string.g2_sharpness, R.string.g2_dehaze,
                R.string.g2_vignette, R.string.g2_grain, R.string.g2_split_tone,
                R.string.g2_split_tone_hue};
        String[] keys = {"brightness", "contrast", "saturation", "exposure", "temperature", "tint", "fade",
                "vibrance", "highlights", "shadows", "whites", "blacks", "gamma", "hue",
                "clarity", "sharpness", "dehaze", "vignette", "grain", "splitToneAmount", "splitToneHue"};
        int[][] ranges = new int[keys.length][];
        for (int i = 0; i < keys.length; i++) {
            com.kp.artstudio.creative.color.ColorAdjustmentSpec spec =
                    com.kp.artstudio.creative.color.ColorAdjustmentSpec.find(keys[i]);
            ranges[i] = new int[]{spec.min, spec.max, spec.neutral, spec.divisor};
        }
        closePanel();
        panelHeading(R.string.adjust);
        LinearLayout row = rail(panel);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Button item = add(row, names[i], () -> {
                if (!active("image")) { closePanel(); return; }
                int[] range = ranges[index];
                slider(names[index], keys[index], range[0], range[1], range[2], range[3]);
            });
            item.setCompoundDrawablesWithIntrinsicBounds(null, new StudioIcon("sliders", dp(22)), null, null);
        }
    }

    private void slider(int label, String key, int min, int max, int neutral, int divisor) {
        closePanel();
        Scene preview = scene.copy();
        int layerIndex = selected;
        TextView caption = new TextView(this);
        caption.setTextColor(0xfff4f0ff);
        caption.setTextSize(16);
        caption.setPadding(dp(12), dp(10), dp(12), dp(4));
        SeekBar slider = new SeekBar(this);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffb6a1ff));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffd5c6ff));
        slider.setContentDescription(getText(label));
        slider.setMax(max - min);
        JSONObject sliderLayer = scene.layer(selected);
        double stored = Scene.value(sliderLayer, key, Float.NaN);
        if (Double.isNaN(stored) && "filterIntensity".equals(key)) {
            stored = Scene.value(sliderLayer, "effectIntensity", neutral / (float) divisor);
            if (stored > 1.0 && stored <= 100.0) stored /= 100.0;
        }
        if (Double.isNaN(stored)) stored = neutral / (float) divisor;
        slider.setProgress(Math.max(0, Math.min(max - min,
                (int) Math.round(stored * divisor) - min)));
        caption.setText(getString(R.string.parameter, getString(label), slider.getProgress() + min));
        panel.addView(caption);
        panel.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                int adjusted = value + min;
                caption.setText(getString(R.string.parameter, getString(label), adjusted));
                Scene.put(preview.layer(layerIndex), key, adjusted / (double) divisor);
                canvas.show(preview, previews.snapshot(), layerIndex);
            }
        });
        LinearLayout row = rail(panel);
        add(row, R.string.cancel, this::closePanel);
        add(row, R.string.reset, () -> slider.setProgress(neutral - min));
        add(row, R.string.apply, () -> {
            commit(preview, layerIndex);
            closePanel();
        });
    }

    private void panelHeading(int titleId) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView caption = new TextView(this);
        caption.setText(titleId);
        caption.setTextColor(0xfff4f0ff);
        caption.setTextSize(16);
        caption.setTypeface(null, android.graphics.Typeface.BOLD);
        caption.setPadding(dp(12), dp(4), 0, dp(4));
        header.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
        add(header, R.string.done, this::closePanel);
        panel.addView(header, new LinearLayout.LayoutParams(-1, -2));
    }

    // A bounded thumbnail of the selected photo, using the same filter renderer as export.
    static Bitmap presetPreview(Bitmap source, String preset) {
        final int side = 96;
        Bitmap output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        float scale = Math.min(side / (float) source.getWidth(), side / (float) source.getHeight());
        int w = Math.max(1, Math.round(source.getWidth() * scale));
        int h = Math.max(1, Math.round(source.getHeight() * scale));
        Bitmap small = Bitmap.createScaledBitmap(source, w, h, true);
        try {
            Scene sample = Scene.create("", side, side);
            JSONObject layer = Scene.layer("image", "", (side - w) / 2f, (side - h) / 2f, w, h);
            Scene.put(layer, "asset", "preview");
            Scene.put(layer, "filter", preset);
            sample.layers().put(layer);
            SceneRenderer.draw(new android.graphics.Canvas(output), sample,
                    java.util.Collections.singletonMap("preview", small));
            return output;
        } finally {
            if (small != source) small.recycle();
        }
    }

    private volatile int filterGeneration;
    private boolean favoritesOnly;

    private void filters() {
        if (!active("image")) return;
        closePanel();
        final int generation = filterGeneration;
        panelHeading(R.string.filters);
        FilterFavorites favorites = new FilterFavorites(getPreferences(MODE_PRIVATE));
        LinearLayout controls = new LinearLayout(this);
        panel.addView(controls);
        Button scope = add(controls, favoritesOnly ? R.string.ui_all_filters : R.string.ui_favorites, () -> {
            favoritesOnly = !favoritesOnly;
            filters();
        });
        scope.setSelected(favoritesOnly);
        equalWidth(scope);
        JSONObject photo = scene.layer(selected);
        String photoId = photo.optString("id");
        String initial = photo.optString("filter");
        Button favorite = add(controls, favorites.contains(initial) ? R.string.ui_remove_favorite : R.string.ui_add_favorite, () -> {
            if (!active("image") || !photoId.equals(scene.layer(selected).optString("id"))) {
                closePanel();
                return;
            }
            favorites.toggle(scene.layer(selected).optString("filter"));
            filters();
        });
        equalWidth(favorite);
        favorite.setSelected(favorites.contains(initial));

        java.util.List<com.kp.artstudio.creative.filters.FilterPreset> catalog =
                com.kp.artstudio.creative.filters.FilterCatalog.all();
        int[] names = {R.string.normal, R.string.mono, R.string.vivid, R.string.warm,
                R.string.invert, R.string.cool, R.string.film, R.string.sepia};
        Bitmap source = previews.get(photo.optString("asset"));
        LinearLayout row = rail(panel);
        java.util.ArrayList<String> presets = new java.util.ArrayList<>();
        java.util.ArrayList<Button> cards = new java.util.ArrayList<>();
        for (int i = 0; i < catalog.size(); i++) {
            final int catalogIndex = i;
            final String id = catalog.get(i).id;
            if (favoritesOnly && !favorites.contains(id)) continue;
            Button card = add(row, i < names.length ? names[i] : R.string.filters, () -> {
                if (!active("image") || !photoId.equals(scene.layer(selected).optString("id"))) {
                    closePanel();
                    return;
                }
                change(layer -> {
                    Scene.put(layer, "filter", id);
                    com.kp.artstudio.creative.filters.FilterPreset selectedPreset = catalog.get(catalogIndex);
                    String creativeEffect = creativeEffectFor(selectedPreset.effectType);
                    if (creativeEffect.isEmpty()) layer.remove("creativeEffect");
                    else {
                        Scene.put(layer, "creativeEffect", creativeEffect);
                        Scene.put(layer, "filterIntensity", 1.0);
                        layer.remove("effectIntensity");
                        Scene.put(layer, "effectPrimary", selectedPreset.primaryColor);
                        Scene.put(layer, "effectSecondary", selectedPreset.secondaryColor);
                    }
                    if (creativeEffect.isEmpty()) layer.remove("effectIntensity");
                });
                for (int k = 0; k < cards.size(); k++) cards.get(k).setSelected(presets.get(k).equals(id));
                favorite.setSelected(favorites.contains(id));
                favorite.setText(favorites.contains(id) ? R.string.ui_remove_favorite : R.string.ui_add_favorite);
            });
            if (i >= names.length) card.setText(catalog.get(i).label);
            card.setSelected(id.equals(initial));
            card.setMinWidth(dp(84));
            card.setPadding(dp(6), dp(6), dp(6), dp(6));
            // Keep the card visually complete while the real renderer preview is
            // produced off the UI thread.  The placeholder also prevents a
            // transient empty thumbnail during fast interaction or instrumentation.
            StudioIcon placeholder = new StudioIcon("photo", dp(66), 0xff6f6688);
            placeholder.setBounds(0, 0, dp(66), dp(66));
            card.setCompoundDrawables(null, placeholder, null, null);
            presets.add(id);
            cards.add(card);
        }
        if (cards.isEmpty()) {
            TextView emptyFavorites = new TextView(this);
            emptyFavorites.setText(R.string.ui_no_favorites);
            emptyFavorites.setPadding(dp(8), dp(8), dp(8), dp(8));
            panel.addView(emptyFavorites);
        }
        // Never render the entire catalog on the UI thread. Closing or rebuilding
        // the panel invalidates pending previews; the scene is not mutated here.
        if (source != null && !source.isRecycled() && !cards.isEmpty()) {
            THUMBNAILS.execute(() -> {
                for (int k = 0; k < presets.size(); k++) {
                    if (generation != filterGeneration) break;
                    final int index = k;
                    Bitmap rendered;
                    try {
                        rendered = presetPreview(source, presets.get(index));
                    } catch (RuntimeException | OutOfMemoryError unavailable) {
                        continue;
                    }
                    runOnUiThread(() -> {
                        if (generation != filterGeneration || isDestroyed() || isFinishing()) {
                            rendered.recycle();
                            return;
                        }
                        android.graphics.drawable.BitmapDrawable thumb =
                                new android.graphics.drawable.BitmapDrawable(getResources(), rendered);
                        thumb.setBounds(0, 0, dp(66), dp(66));
                        cards.get(index).setCompoundDrawablesWithIntrinsicBounds(null, thumb, null, null);
                    });
                }
            });
        }
        Button intensity = add(panel, R.string.filter_intensity, () -> {
            if (active("image") && photoId.equals(scene.layer(selected).optString("id"))) {
                slider(R.string.filter_intensity, "filterIntensity", 0, 100, 100, 100);
            } else closePanel();
        });
        intensity.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    }

    private static String creativeEffectFor(String effectType) {
        switch (effectType == null ? "" : effectType) {
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_DUOTONE:
                return com.kp.artstudio.creative.effects.EffectEngine.DUOTONE;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_NEON:
                return com.kp.artstudio.creative.effects.EffectEngine.NEON;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_CHROMATIC:
                return com.kp.artstudio.creative.effects.EffectEngine.CHROMATIC;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_PIXELATE:
                return com.kp.artstudio.creative.effects.EffectEngine.PIXEL_ART;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_HALFTONE:
                return com.kp.artstudio.creative.effects.EffectEngine.HALFTONE;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_BLUR:
                return com.kp.artstudio.creative.effects.EffectEngine.BLUR;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_LIGHT_LEAK:
                return com.kp.artstudio.creative.effects.EffectEngine.LIGHT_LEAK;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_GLITCH:
                return com.kp.artstudio.creative.effects.EffectEngine.GLITCH;
            case com.kp.artstudio.creative.filters.FilterPreset.EFFECT_SKETCH:
                return com.kp.artstudio.creative.effects.EffectEngine.SKETCH;
            default: return "";
        }
    }

    private void crop() {
        if (!ready()) return;
        closePanel();
        float[] ratios = {1, .8f, 16f / 9, 9f / 16};
        new AlertDialog.Builder(this).setTitle(R.string.crop)
                .setItems(labels(R.string.ratio_square, R.string.ratio_portrait,
                        R.string.ratio_wide, R.string.ratio_story, R.string.free_crop, R.string.custom_ratio,
                        R.string.ellipse_crop),
                        (dialog, index) -> {
                            if (index == 4) startCrop(new RectF(0, 0, scene.width(), scene.height()));
                            else if (index == 5) customRatio();
                            else if (index == 6) applyCrop(centeredCrop(1), "ellipse");
                            else cropTo(ratios[index]);
                        })
                .show();
    }

    private void cropTo(float ratio) {
        applyCrop(centeredCrop(ratio));
    }

    private RectF centeredCrop(float ratio) {
        int width = Math.min(scene.width(), Math.max(1, Math.round(scene.height() * ratio)));
        int height = Math.min(scene.height(), Math.max(1, Math.round(scene.width() / ratio)));
        int x = (scene.width() - width) / 2, y = (scene.height() - height) / 2;
        return new RectF(x, y, x + width, y + height);
    }

    private void customRatio() {
        edit(R.string.custom_ratio, "3:2", value -> {
            String[] parts = value.split(":", -1);
            try {
                if (parts.length != 2) throw new NumberFormatException();
                float ratio = Float.parseFloat(parts[0]) / Float.parseFloat(parts[1]);
                if (!Float.isFinite(ratio) || ratio <= 0 || Float.parseFloat(parts[0]) <= 0) {
                    throw new NumberFormatException();
                }
                applyCrop(centeredCrop(ratio));
            } catch (NumberFormatException error) {
                toast(R.string.invalid_ratio);
            }
        });
    }

    private void startCrop(RectF bounds) {
        canvas.reset();
        canvas.setCrop(bounds);
        LinearLayout row = rail(panel);
        add(row, R.string.cancel, this::closePanel);
        add(row, R.string.reset, () -> canvas.setCrop(new RectF(0, 0, scene.width(), scene.height())));
        add(row, R.string.apply, () -> applyCrop(canvas.cropBounds()));
    }

    private void applyCrop(RectF bounds) {
        applyCrop(bounds, "rectangle");
    }

    private void applyCrop(RectF bounds, String shape) {
        Scene next = scene.copy();
        if ("ellipse".equals(shape)) Scene.put(next.data, "canvasShape", shape);
        else next.data.remove("canvasShape");
        int dx = Math.round(bounds.left), dy = Math.round(bounds.top);
        int width = Math.max(1, Math.round(bounds.right) - dx);
        int height = Math.max(1, Math.round(bounds.bottom) - dy);
        closePanel();
        Scene.put(next.data, "width", width);
        Scene.put(next.data, "height", height);
        for (int i = 0; i < next.layers().length(); i++) {
            JSONObject layer = next.layer(i);
            Scene.put(layer, "x", Scene.value(layer, "x", 0) - dx);
            Scene.put(layer, "y", Scene.value(layer, "y", 0) - dy);
        }
        commit(next, selected);
        canvas.reset();
    }

    private void confirmFlatten() {
        if (!ready() || scene.layers().length() == 0) return;
        new AlertDialog.Builder(this).setTitle(R.string.flatten).setMessage(R.string.flatten_explanation)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (dialog, button) -> flatten()).show();
    }

    private void flatten() {
        if (!ready()) return;
        closePanel();
        File folder = project;
        Scene source = scene;
        String title = getString(R.string.flattened_layer);
        runJob(() -> {
            File encoded = File.createTempFile("flatten-", ".png", getCacheDir());
            try {
                Bitmap bitmap = SceneRenderer.render(folder, source, false);
                try (OutputStream stream = new java.io.FileOutputStream(encoded)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        throw new IOException("Flatten encoding failed");
                    }
                } finally {
                    bitmap.recycle();
                }
                try (InputStream input = new java.io.FileInputStream(encoded)) {
                    File asset = store.importAsset(folder, input);
                    return new Loaded(folder, source.withFlattenedImage(asset.getName(), title),
                            java.util.Collections.singletonMap(asset.getName(), ProjectStore.preview(asset, null)));
                }
            } finally {
                encoded.delete();
            }
        }, result -> {
            cache(result.assets);
            commit(result.scene, 0);
        });
    }

    private void canvasBackground() {
        if (!ready()) return;
        closePanel();
        JSONObject bottom = scene.layer(0);
        int initial = bottom != null && bottom.optBoolean("canvasBackground")
                ? bottom.optInt("color", -1) : -1;
        pickColor(initial, color -> {
            Scene next = scene.copy();
            JSONObject background = next.layer(0);
            if (background != null && background.optBoolean("canvasBackground")) {
                Scene.put(background, "color", color);
                commit(next, selected);
                return;
            }
            if (next.layers().length() >= ProjectStore.MAX_LAYERS) {
                toast(R.string.layer_limit);
                return;
            }
            JSONObject fill = StudioLayout.shape(getString(R.string.canvas_background), "rectangle",
                    0, 0, next.width(), next.height(), color);
            Scene.put(fill, "canvasBackground", true);
            try {
                for (int i = next.layers().length(); i > 0; i--) next.layers().put(i, next.layer(i - 1));
                next.layers().put(0, fill);
            } catch (org.json.JSONException error) {
                throw new IllegalStateException(error);
            }
            commit(next, selected < 0 ? 0 : selected + 1);
        });
    }

    private void straighten() {
        if (!active("image")) return;
        int angle = Math.round(Scene.value(scene.layer(selected), "angle", 0));
        int quarter = Math.round(angle / 90f) * 90;
        slider(R.string.straighten, "angle", quarter - 15, quarter + 15, quarter, 1);
    }

    private void alignLayer() {
        if (!active(null)) return;
        closePanel();
        new AlertDialog.Builder(this).setTitle(R.string.align_layer).setItems(
                labels(R.string.align_left, R.string.align_center, R.string.align_right,
                        R.string.align_top, R.string.align_middle, R.string.align_bottom), (dialog, index) -> {
                    change(layer -> {
                        RectF bounds = EditorCanvas.visualBounds(layer);
                        float[] delta = {-bounds.left, scene.width() / 2f - bounds.centerX(),
                                scene.width() - bounds.right, -bounds.top,
                                scene.height() / 2f - bounds.centerY(), scene.height() - bounds.bottom};
                        String key = index < 3 ? "x" : "y";
                        Scene.put(layer, key, Scene.value(layer, key, 0) + delta[index]);
                    });
                }).show();
    }

    private void transform(boolean rotate) {
        if (!active(null)) return;
        closePanel();
        Scene next = scene.copy();
        JSONObject layer = next.layer(selected);
        RectF rect = SceneRenderer.bounds(layer);
        if (rotate) {
            float angle = (Scene.value(layer, "angle", 0) + 90) % 360;
            Scene.put(layer, "angle", angle > 180 ? angle - 360 : angle);
            if (next.layers().length() == 1 && "image".equals(layer.optString("type"))
                    && Math.abs(rect.centerX() - next.width() / 2f) < 1
                    && Math.abs(rect.centerY() - next.height() / 2f) < 1) {
                int width = next.height(), height = next.width();
                Scene.put(next.data, "width", width);
                Scene.put(next.data, "height", height);
                Scene.put(layer, "x", (width - rect.width()) / 2f);
                Scene.put(layer, "y", (height - rect.height()) / 2f);
            }
        } else {
            Scene.put(layer, "flip", !layer.optBoolean("flip"));
        }
        commit(next, selected);
    }

    private void about() {
        new AlertDialog.Builder(this).setTitle(R.string.app_name).setMessage(R.string.about_editor)
                .setNeutralButton(R.string.licenses, (dialog, index) -> licenseMenu())
                .setPositiveButton(R.string.done, null).show();
    }

    private void licenseMenu() {
        String[] names = {"KP Art Studio · GPL-3.0", "ONNX Runtime · MIT", "ONNX Runtime · Notices"};
        String[] assets = {"KP-Art-Studio-LICENSE.txt", "onnxruntime-LICENSE.txt", "onnxruntime-ThirdPartyNotices.txt"};
        new AlertDialog.Builder(this).setTitle(R.string.licenses).setItems(names, (dialog, index) -> {
            runJob(() -> {
                try (InputStream input = getAssets().open("licenses/" + assets[index]);
                     java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream()) {
                    byte[] buffer = new byte[4096];
                    int count;
                    while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                    return new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                }
            }, license -> new AlertDialog.Builder(this).setTitle(names[index]).setMessage(license)
                    .setPositiveButton(R.string.done, null).show());
        }).show();
    }

    private void bundleMenu() {
        if (busy) return;
        new AlertDialog.Builder(this).setTitle(R.string.backup)
                .setItems(scene == null ? labels(R.string.import_project)
                                : labels(R.string.import_project, R.string.export_project),
                        (dialog, index) -> {
                            boolean export = index == 1;
                            Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
                            intent.addCategory(Intent.CATEGORY_OPENABLE);
                            intent.setType(export ? "application/zip" : "*/*");
                            if (export) intent.putExtra(Intent.EXTRA_TITLE, "KP-Project-" + System.currentTimeMillis() + ".zip");
                            startActivityForResult(intent, export ? BACKUP_PROJECT : IMPORT_PROJECT);
                        }).show();
    }

    private void exportBundle(Uri uri) {
        File folder = project;
        Scene snapshot = scene;
        runJob(() -> {
            try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) throw new IOException("Project export");
                ProjectBundle.write(folder, snapshot, output);
            }
            return null;
        }, unused -> toast(R.string.project_exported));
    }

    private void exportMenu() {
        if (!ready()) return;
        closePanel();
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(20), dp(8), dp(20), dp(8));
        android.widget.RadioGroup format = new android.widget.RadioGroup(this);
        format.setOrientation(LinearLayout.HORIZONTAL);
        int[] formats = {R.string.png, R.string.jpeg, R.string.webp};
        for (int i = 0; i < formats.length; i++) {
            android.widget.RadioButton option = new android.widget.RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(formats[i]);
            option.setTag(i);
            option.setButtonTintList(android.content.res.ColorStateList.valueOf(0xffb6a1ff));
            format.addView(option, new android.widget.RadioGroup.LayoutParams(0, -2, 1));
            if (i == 0 && !"image/jpeg".equals(exportMime) && !"image/webp".equals(exportMime)
                    || i == 1 && "image/jpeg".equals(exportMime)
                    || i == 2 && "image/webp".equals(exportMime)) format.check(option.getId());
        }
        options.addView(format);
        android.widget.ImageView exportPreview = new android.widget.ImageView(this);
        exportPreview.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        exportPreview.setBackground(new ExportPreview.Checkerboard(dp(8)));
        exportPreview.setContentDescription(getText(R.string.ui_export_preview));
        options.addView(exportPreview, new LinearLayout.LayoutParams(-1, dp(144)));
        TextView previewStatus = new TextView(this);
        previewStatus.setTextColor(0xffd8d4e5);
        previewStatus.setText(R.string.working);
        options.addView(previewStatus);
        EditText width = exportNumber(options, R.string.output_width, scene.width());
        EditText height = exportNumber(options, R.string.output_height, scene.height());
        LinearLayout sizes = new LinearLayout(this);
        options.addView(sizes);
        for (int percent : new int[]{50, 75, 100}) {
            Button size = add(sizes, R.string.reset, () -> {
                width.setText(getString(R.string.numeric_value,
                        Math.max(1, Math.round(scene.width() * percent / 100f))));
                height.setText(getString(R.string.numeric_value,
                        Math.max(1, Math.round(scene.height() * percent / 100f))));
            });
            size.setText(java.text.NumberFormat.getPercentInstance().format(percent / 100.0));
            equalWidth(size);
        }
        TextView qualityLabel = new TextView(this);
        qualityLabel.setTextColor(0xfff4f0ff);
        options.addView(qualityLabel);
        SeekBar quality = new SeekBar(this);
        quality.setContentDescription(getText(R.string.output_quality));
        quality.setMax(99);
        quality.setProgress(outputWidth > 0 ? Math.max(0, Math.min(99, outputQuality - 1)) : 94);
        quality.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffb6a1ff));
        quality.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffd5c6ff));
        options.addView(quality);
        Runnable qualityState = () -> {
            View choice = format.findViewById(format.getCheckedRadioButtonId());
            boolean lossy = choice != null && ((Integer) choice.getTag()) != 0;
            quality.setEnabled(lossy);
            qualityLabel.setText(lossy
                    ? getString(R.string.parameter, getString(R.string.output_quality), quality.getProgress() + 1)
                    : getString(R.string.png));
        };
        quality.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) { qualityState.run(); }
        });
        final Scene previewScene = scene.copy();
        final File previewFolder = project;
        final android.os.Handler previewHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        final java.util.concurrent.atomic.AtomicInteger previewGeneration = new java.util.concurrent.atomic.AtomicInteger();
        final Bitmap[] currentPreview = {null};
        final Runnable[] scheduled = {null};
        Runnable refreshPreview = () -> {
            int generation = previewGeneration.incrementAndGet();
            if (scheduled[0] != null) previewHandler.removeCallbacks(scheduled[0]);
            int w, h;
            try {
                w = Integer.parseInt(width.getText().toString());
                h = Integer.parseInt(height.getText().toString());
                ExportPreview.dimensions(w, h);
            } catch (IllegalArgumentException invalid) {
                previewStatus.setText(R.string.invalid_output);
                exportPreview.setImageDrawable(null);
                if (currentPreview[0] != null) currentPreview[0].recycle();
                currentPreview[0] = null;
                return;
            }
            View choice = format.findViewById(format.getCheckedRadioButtonId());
            boolean opaque = choice != null && ((Integer) choice.getTag()) == 1;
            previewStatus.setText(R.string.working);
            scheduled[0] = () -> THUMBNAILS.execute(() -> {
                if (previewGeneration.get() != generation) return;
                Bitmap rendered;
                try {
                    rendered = ExportPreview.render(previewFolder, previewScene, opaque, w, h);
                } catch (IOException | RuntimeException | OutOfMemoryError error) {
                    runOnUiThread(() -> {
                        if (previewGeneration.get() == generation && !isDestroyed() && !isFinishing()) {
                            exportPreview.setImageDrawable(null);
                            if (currentPreview[0] != null) currentPreview[0].recycle();
                            currentPreview[0] = null;
                            previewStatus.setText(R.string.failed);
                        }
                    });
                    return;
                }
                runOnUiThread(() -> {
                    if (previewGeneration.get() != generation || isDestroyed() || isFinishing()) {
                        rendered.recycle();
                        return;
                    }
                    Bitmap old = currentPreview[0];
                    currentPreview[0] = rendered;
                    exportPreview.setImageBitmap(rendered);
                    if (old != null) old.recycle();
                    previewStatus.setText(getString(R.string.dimensions, w, h));
                });
            });
            previewHandler.postDelayed(scheduled[0], 180);
        };
        android.text.TextWatcher dimensionWatcher = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { refreshPreview.run(); }
            @Override public void afterTextChanged(android.text.Editable text) {}
        };
        width.addTextChangedListener(dimensionWatcher);
        height.addTextChangedListener(dimensionWatcher);
        format.setOnCheckedChangeListener((group, id) -> {
            qualityState.run();
            refreshPreview.run();
        });
        qualityState.run();
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(options);
        AlertDialog.Builder exportDialog = new AlertDialog.Builder(this).setTitle(R.string.export).setView(scroll)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.export, null);
        if (exportedUri != null) {
            exportDialog.setNeutralButton(R.string.share_export, (dialog, index) -> {
                Intent share = new Intent(Intent.ACTION_SEND).setType(exportedMime)
                        .putExtra(Intent.EXTRA_STREAM, exportedUri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                share.setClipData(android.content.ClipData.newRawUri(getString(R.string.share_export), exportedUri));
                startActivity(Intent.createChooser(share, getText(R.string.share_export)));
            });
        }
        AlertDialog dialog = exportDialog.create();
        dialog.setOnDismissListener(unused -> {
            previewGeneration.incrementAndGet();
            if (scheduled[0] != null) previewHandler.removeCallbacks(scheduled[0]);
            exportPreview.setImageDrawable(null);
            if (currentPreview[0] != null) currentPreview[0].recycle();
            currentPreview[0] = null;
        });
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int w = Integer.parseInt(width.getText().toString());
                int h = Integer.parseInt(height.getText().toString());
                int q = quality.getProgress() + 1;
                if (w < 1 || h < 1 || w > ProjectStore.MAX_EDGE || h > ProjectStore.MAX_EDGE || q < 1 || q > 100) {
                    throw new NumberFormatException();
                }
                int index = (Integer) format.findViewById(format.getCheckedRadioButtonId()).getTag();
                outputWidth = w;
                outputHeight = h;
                outputQuality = q;
                exportMime = new String[]{"image/png", "image/jpeg", "image/webp"}[index];
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(exportMime)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE, "KP-Art-" + System.currentTimeMillis()
                                + new String[]{".png", ".jpg", ".webp"}[index]);
                dialog.dismiss();
                startActivityForResult(intent, EXPORT);
            } catch (NumberFormatException error) {
                toast(R.string.invalid_output);
            }
        }));
        dialog.show();
        refreshPreview.run();
    }

    private EditText exportNumber(LinearLayout options, int label, int initial) {
        TextView caption = new TextView(this);
        caption.setText(label);
        options.addView(caption);
        EditText field = new EditText(this);
        field.setContentDescription(getText(label));
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        field.setText(getString(R.string.numeric_value, initial));
        options.addView(field);
        return field;
    }

    private void exportImage(Uri uri) {
        if (!ready()) return;
        Scene snapshot = scene.copy();
        File folder = project;
        String mime = exportMime;
        int width = outputWidth > 0 ? outputWidth : snapshot.width();
        int height = outputHeight > 0 ? outputHeight : snapshot.height();
        int quality = outputQuality;
        ExportOperation operation = new ExportOperation();
        busy = true;
        refreshStatus();
        AlertDialog progress = new AlertDialog.Builder(this).setTitle(R.string.export)
                .setMessage(R.string.ui_export_rendering)
                .setNegativeButton(R.string.cancel, null).setCancelable(false).create();
        progress.setOnShowListener(unused -> progress.getButton(AlertDialog.BUTTON_NEGATIVE)
                .setOnClickListener(view -> {
                    if (operation.cancel()) {
                        progress.setMessage(getText(R.string.ui_export_cancelling));
                        view.setEnabled(false);
                    } else {
                        progress.setMessage(getText(R.string.ui_export_writing));
                        view.setEnabled(false);
                    }
                }));
        progress.show();
        IO.execute(() -> {
            File encoded = null;
            boolean success = false;
            boolean destinationStarted = false;
            try {
                operation.check();
                encoded = File.createTempFile("export-", ".image", getCacheDir());
                Bitmap bitmap = SceneRenderer.render(folder, snapshot, "image/jpeg".equals(mime), width, height);
                try {
                    operation.check();
                    runOnUiThread(() -> {
                        if (!operation.isCancelled() && progress.isShowing()) {
                            progress.setMessage(getText(R.string.ui_export_encoding));
                        }
                    });
                    try (OutputStream temp = new java.io.FileOutputStream(encoded)) {
                        Bitmap.CompressFormat format = Bitmap.CompressFormat.PNG;
                        if ("image/jpeg".equals(mime)) format = Bitmap.CompressFormat.JPEG;
                        if ("image/webp".equals(mime)) format = Build.VERSION.SDK_INT >= 30
                                ? (quality == 100 ? Bitmap.CompressFormat.WEBP_LOSSLESS : Bitmap.CompressFormat.WEBP_LOSSY)
                                : Bitmap.CompressFormat.WEBP;
                        if (!bitmap.compress(format, quality, temp)) throw new IOException("Export encoding failed");
                    }
                } finally {
                    bitmap.recycle();
                }
                operation.check();
                android.graphics.BitmapFactory.Options metadata = new android.graphics.BitmapFactory.Options();
                metadata.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(encoded.getPath(), metadata);
                if (metadata.outWidth != width || metadata.outHeight != height) throw new IOException("Invalid output");
                // Point of no return: do not interrupt a provider write and leave a partial file intentionally.
                operation.beginPublish();
                runOnUiThread(() -> {
                    if (progress.isShowing()) {
                        progress.setMessage(getText(R.string.ui_export_writing));
                        progress.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
                    }
                });
                destinationStarted = true;
                try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new IOException("Unable to open export destination");
                    java.nio.file.Files.copy(encoded.toPath(), output);
                    output.flush();
                }
                success = true;
            } catch (IOException | RuntimeException | OutOfMemoryError error) {
                // Cancellation and destination errors are reported separately below.
            } finally {
                if (encoded != null) encoded.delete();
            }
            final boolean published = success;
            final boolean partial = destinationStarted && !success;
            final boolean cancelled = operation.isCancelled();
            operation.finish();
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                progress.dismiss();
                busy = false;
                if (published) {
                    exportedUri = uri;
                    exportedMime = mime;
                    toast(R.string.exported);
                } else if (cancelled) {
                    toast(R.string.ui_export_cancelled);
                } else {
                    toast(partial ? R.string.ui_export_destination_failed : R.string.failed);
                }
                finishRestore();
                refreshStatus();
            });
        });
    }
}
