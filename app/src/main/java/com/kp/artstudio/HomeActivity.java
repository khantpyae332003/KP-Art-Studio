package com.kp.artstudio;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;

/** Start screen: edit a photo, start from a blank canvas, or make a collage. */
public class HomeActivity extends Activity {
    private static final int REQ_OPEN = 11, REQ_COLLAGE = 12;
    static final int COLLAGE_MIN = 2, COLLAGE_MAX = 6;

    private int blankRatio = 0;
    private int blankColor = Color.WHITE;

    private int dp(float v) { return Ui.dp(this, v); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFillViewport(true);
        LinearLayout root = Ui.column(this);
        root.setPadding(dp(22), dp(28), dp(22), dp(22));
        scroll.addView(root);
        setContentView(scroll);
        Ui.setupWindow(this, scroll);

        LinearLayout brand = Ui.row(this);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_studio);
        logo.setBackground(Ui.round(0xff151326, dp(16)));
        logo.setClipToOutline(true);
        logo.setContentDescription(getString(R.string.app_name));
        brand.addView(logo, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout names = Ui.column(this);
        names.setPadding(dp(14), 0, 0, 0);
        names.addView(Ui.bold(this, getString(R.string.app_name), 26, Ui.TEXT));
        names.addView(Ui.text(this, getString(R.string.home_tagline), 13, Ui.MUTED));
        brand.addView(names);
        root.addView(brand);

        TextView hello = Ui.bold(this, getString(R.string.home_question), 20, Ui.TEXT);
        hello.setPadding(0, dp(34), 0, dp(14));
        root.addView(hello);

        root.addView(card(Icons.OPEN, getString(R.string.home_edit_photo), getString(R.string.home_edit_photo_sub), Ui.ACCENT, v -> openPhoto()));
        root.addView(card(Icons.NEW, getString(R.string.home_blank), getString(R.string.home_blank_sub), Ui.ACCENT2, v -> blankDialog()));
        root.addView(card(Icons.COLLAGE, getString(R.string.home_collage), getString(R.string.home_collage_sub), 0xffff8a5c, v -> pickCollage()));

        View grow = new View(this);
        root.addView(grow, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView foot = Ui.text(this, getString(R.string.home_footer), 11, Ui.MUTED);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(30), 0, 0);
        root.addView(foot, new LinearLayout.LayoutParams(-1, -2));
    }

    private View card(int icon, String title, String sub, int tint, View.OnClickListener l) {
        LinearLayout c = Ui.row(this);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.setBackground(Ui.outline(Ui.SURFACE, Ui.STROKE, 1, dp(20)));
        c.setClickable(true);
        c.setFocusable(true);
        c.setOnClickListener(l);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Icons(icon, 0xff0e0f15));
        iv.setBackground(Ui.round(tint, dp(14)));
        iv.setPadding(dp(11), dp(11), dp(11), dp(11));
        c.addView(iv, new LinearLayout.LayoutParams(dp(50), dp(50)));
        LinearLayout t = Ui.column(this);
        t.setPadding(dp(14), 0, 0, 0);
        t.addView(Ui.bold(this, title, 16, Ui.TEXT));
        t.addView(Ui.text(this, sub, 13, Ui.MUTED));
        c.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        c.setLayoutParams(p);
        return c;
    }

    private void openPhoto() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_OPEN);
    }

    private void pickCollage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_COLLAGE);
        Ui.toast(this, getString(R.string.collage_pick_hint, COLLAGE_MIN, COLLAGE_MAX));
    }

    private void blankDialog() {
        final int[][] sizes = {{1080, 1080}, {1080, 1350}, {1080, 1920}, {1920, 1080}};
        LinearLayout box = Ui.column(this);
        box.setPadding(dp(8), dp(8), dp(8), 0);
        LinearLayout ratios = Ui.row(this);
        String[] names = {"1:1", "4:5", "9:16", "16:9"};
        TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            chips[i] = Ui.chip(this, names[i], i == blankRatio, v -> {
                blankRatio = idx;
                for (int j = 0; j < chips.length; j++) Ui.setChipSelected(this, chips[j], j == idx);
            });
            Ui.add(ratios, chips[i], 3);
        }
        box.addView(Ui.hscroll(this, ratios));
        TextView colourLabel = Ui.text(this, getString(R.string.colour), 13, Ui.MUTED);
        colourLabel.setPadding(dp(8), dp(10), 0, 0);
        box.addView(colourLabel);
        LinearLayout palHolder = Ui.column(this);
        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            palHolder.removeAllViews();
            HorizontalScrollView p = Ui.palette(this, blankColor, col -> { blankColor = col; build[0].run(); });
            palHolder.addView(p);
        };
        build[0].run();
        box.addView(palHolder);
        Ui.dialog(this).setTitle(R.string.home_blank).setView(box).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.create, (d, w) -> {
                    Intent i = new Intent(this, EditorActivity.class);
                    i.putExtra(EditorActivity.EXTRA_BLANK_W, sizes[blankRatio][0]);
                    i.putExtra(EditorActivity.EXTRA_BLANK_H, sizes[blankRatio][1]);
                    i.putExtra(EditorActivity.EXTRA_BLANK_COLOR, blankColor);
                    startActivity(i);
                }).show();
    }

    private void keep(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // not every provider offers persistable grants; the temporary grant is enough for this session
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null) return;
        if (req == REQ_OPEN && data.getData() != null) {
            Uri uri = data.getData();
            keep(uri);
            Intent i = new Intent(this, EditorActivity.class);
            i.setData(uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } else if (req == REQ_COLLAGE) {
            ArrayList<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) if (clip.getItemAt(i).getUri() != null) uris.add(clip.getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (uris.size() < COLLAGE_MIN) {
                Ui.toast(this, getString(R.string.collage_pick_hint, COLLAGE_MIN, COLLAGE_MAX));
                return;
            }
            if (uris.size() > COLLAGE_MAX) {
                Ui.toast(this, getString(R.string.collage_too_many, COLLAGE_MAX));
                while (uris.size() > COLLAGE_MAX) uris.remove(uris.size() - 1);
            }
            for (Uri u : uris) keep(u);
            Intent i = new Intent(this, CollageActivity.class);
            i.putParcelableArrayListExtra(CollageActivity.EXTRA_URIS, uris);
            ClipData grant = ClipData.newRawUri("photos", uris.get(0));
            for (int k = 1; k < uris.size(); k++) grant.addItem(new ClipData.Item(uris.get(k)));
            i.setClipData(grant);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        }
    }
}
