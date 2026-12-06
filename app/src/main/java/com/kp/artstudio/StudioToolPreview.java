package com.kp.artstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;

/** Small, original UI previews using the production stroke renderer and system font families. */
final class StudioToolPreview {
    private StudioToolPreview() {}

    static Bitmap brush(String brush) {
        Bitmap image = Bitmap.createBitmap(96, 48, Bitmap.Config.ARGB_8888);
        Scene scene = Scene.create("", 96, 48);
        JSONObject layer = Scene.layer("stroke", "", 0, 0, 96, 48);
        Scene.put(layer, "brush", brush);
        Scene.put(layer, "strokeWidth", 7);
        Scene.put(layer, "color", 0xffb6a1ff);
        JSONArray points = new JSONArray();
        for (double p : new double[]{.12, .68, .25, .30, .38, .27, .52, .68, .68, .72, .84, .32}) {
            try { points.put(p); } catch (org.json.JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        Scene.put(layer, "points", points);
        scene.layers().put(layer);
        SceneRenderer.draw(new Canvas(image), scene, Collections.emptyMap());
        return image;
    }

    static LinearLayout fontRow(Context context, String name, String sample, String family, int style, boolean selected) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        float density = context.getResources().getDisplayMetrics().density;
        int padding = Math.round(12 * density);
        row.setPadding(padding, padding, padding, padding);
        row.setMinimumHeight(Math.round(72 * density));
        row.setSelected(selected);
        GradientDrawable background = new GradientDrawable();
        background.setColor(selected ? 0xff38304e : 0xff20232e);
        if (selected) background.setStroke(Math.max(1, Math.round(density)), 0xffb6a1ff);
        background.setCornerRadius(Math.round(8 * density));
        row.setBackground(background);
        TextView label = new TextView(context);
        label.setText(name);
        label.setTextSize(13);
        label.setTextColor(0xffe3dafa);
        row.addView(label, new LinearLayout.LayoutParams(-1, -2));
        TextView preview = new TextView(context);
        preview.setText(sample.isEmpty() ? name : sample);
        preview.setTypeface(Typeface.create(family, style));
        preview.setTextSize(21);
        preview.setTextColor(0xffeef0f8);
        preview.setMaxLines(2);
        preview.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(preview, new LinearLayout.LayoutParams(-1, -2));
        row.setContentDescription(name + ", " + preview.getText());
        return row;
    }
}
