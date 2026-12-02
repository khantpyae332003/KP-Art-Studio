package com.kp.artstudio;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntConsumer;

final class FilterPicker {
    private static final String FAVORITES = "favorite_filters";

    static void show(Context context, SharedPreferences preferences, Bitmap thumbnail, String[] keys,
                     String[] labels, IntConsumer selected) {
        Set<String> saved = new HashSet<>(preferences.getStringSet(FAVORITES, java.util.Collections.emptySet()));
        ScrollView scroll = new ScrollView(context);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        int density = Math.max(1, Math.round(context.getResources().getDisplayMetrics().density));
        list.setPadding(12 * density, 4 * density, 12 * density, 4 * density);
        scroll.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle(R.string.filters).setView(scroll)
                .setNegativeButton(R.string.cancel, null).create();
        java.util.List<Integer> ordered = new java.util.ArrayList<>();
        for (int i = 0; i < keys.length; i++) ordered.add(i);
        ordered.sort(java.util.Comparator.comparing(index -> !saved.contains(keys[index])));
        for (int index : ordered) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, 4 * density, 0, 4 * density);
            ImageView image = new ImageView(context);
            if (thumbnail != null && !thumbnail.isRecycled()) {
                image.setImageBitmap(thumbnail);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setColorFilter(new ColorMatrixColorFilter(SceneRenderer.preset(keys[index])));
            }
            row.addView(image, new LinearLayout.LayoutParams(72 * density, 52 * density));
            TextView label = new TextView(context);
            label.setText(labels[index]);
            label.setTypeface(null, Typeface.BOLD);
            label.setPadding(12 * density, 8 * density, 0, 8 * density);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(view -> {
                dialog.dismiss();
                selected.accept(index);
            });
            Button favorite = new Button(context);
            updateFavorite(context, favorite, saved.contains(keys[index]), labels[index]);
            favorite.setOnClickListener(view -> {
                boolean added = saved.add(keys[index]);
                if (!added) saved.remove(keys[index]);
                preferences.edit().putStringSet(FAVORITES, new HashSet<>(saved)).apply();
                updateFavorite(context, favorite, added, labels[index]);
            });
            row.addView(favorite, new LinearLayout.LayoutParams(52 * density, 48 * density));
            list.addView(row);
        }
        dialog.show();
    }

    private static void updateFavorite(Context context, Button button, boolean selected, String label) {
        button.setText(selected ? R.string.filter_star_on : R.string.filter_star_off);
        button.setContentDescription(context.getString(selected ? R.string.filter_unfavorite
                : R.string.filter_favorite, label));
    }

    private FilterPicker() {}
}
