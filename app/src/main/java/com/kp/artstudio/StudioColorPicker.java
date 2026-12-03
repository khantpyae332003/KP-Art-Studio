package com.kp.artstudio;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.Consumer;

/** Offline RGB color picker with a live swatch and editable hex input. */
final class StudioColorPicker extends LinearLayout {
    private final EditText hex;
    private final View sample;
    private final SeekBar[] channels = new SeekBar[3];
    private final TextView[] values = new TextView[3];
    private boolean syncing;
    private Integer color;

    StudioColorPicker(Context context) {
        this(context, 0);
    }

    StudioColorPicker(Context context, AttributeSet attrs) {
        this(context, 0);
    }

    StudioColorPicker(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, 0);
    }

    StudioColorPicker(Context context, int initial) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(20), dp(8), dp(20), dp(8));
        sample = new View(context);
        sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(sample, new LayoutParams(-1, dp(64)));
        hex = new EditText(context);
        hex.setSingleLine(true);
        hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hex.setHint(R.string.color);
        hex.setContentDescription(context.getText(R.string.color));
        hex.setTypeface(Typeface.MONOSPACE);
        addView(hex, new LayoutParams(-1, -2));
        String[] names = {"R", "G", "B"};
        int[] tints = {0xffef7777, 0xff7ed99a, 0xff83b4ff};
        for (int i = 0; i < channels.length; i++) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView label = new TextView(context);
            label.setText(names[i]);
            label.setTextColor(0xffeef0f8);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            row.addView(label, new LayoutParams(dp(24), -2));
            SeekBar slider = new SeekBar(context);
            slider.setMax(255);
            slider.setContentDescription(names[i]);
            slider.setProgressTintList(ColorStateList.valueOf(tints[i]));
            slider.setThumbTintList(ColorStateList.valueOf(tints[i]));
            row.addView(slider, new LayoutParams(0, dp(48), 1));
            TextView value = new TextView(context);
            value.setTextColor(0xffeef0f8);
            value.setGravity(android.view.Gravity.END);
            row.addView(value, new LayoutParams(dp(40), -2));
            addView(row, new LayoutParams(-1, -2));
            channels[i] = slider;
            values[i] = value;
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                    if (!syncing) setColor(Color.rgb(channels[0].getProgress(),
                            channels[1].getProgress(), channels[2].getProgress()), true);
                }
            });
        }
        hex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (syncing) return;
                Integer parsed = parse(s.toString());
                if (parsed == null) {
                    color = null;
                } else {
                    hex.setError(null);
                    setColor(parsed, false);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        setColor(initial, true);
        setFocusableInTouchMode(true);
        requestFocus();
    }

    static Integer parse(String value) {
        if (value == null || !value.matches("#[0-9a-fA-F]{6}")) return null;
        return Color.parseColor(value);
    }

    Integer selectedColor() { return color; }

    private void setColor(int value, boolean updateHex) {
        syncing = true;
        color = value | 0xff000000;
        int[] rgb = {Color.red(value), Color.green(value), Color.blue(value)};
        for (int i = 0; i < channels.length; i++) {
            channels[i].setProgress(rgb[i]);
            values[i].setText(getContext().getString(R.string.numeric_value, rgb[i]));
        }
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0xff8a8799);
        sample.setBackground(background);
        if (updateHex) {
            hex.setText(String.format(Locale.ROOT, "#%06X", color & 0xffffff));
            hex.setSelection(hex.length());
            hex.setError(null);
        }
        syncing = false;
    }

    static void show(Context context, int initial, Consumer<Integer> apply) {
        show(context, initial, apply, null);
    }

    static void show(Context context, int initial, Consumer<Integer> apply, Runnable eyedropper) {
        StudioColorPicker picker = new StudioColorPicker(context, initial);
        ScrollView scroll = new ScrollView(context);
        scroll.addView(picker);
        AlertDialog.Builder builder = new AlertDialog.Builder(context).setTitle(R.string.color)
                .setView(scroll).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, null);
        if (eyedropper != null) builder.setNeutralButton(R.string.ui_eyedropper, (dialog, which) -> eyedropper.run());
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(unused -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                Integer selected = picker.selectedColor();
                if (selected == null) {
                    picker.hex.setError(context.getText(R.string.invalid_color));
                    picker.hex.requestFocus();
                    return;
                }
                dialog.dismiss();
                apply.accept(selected);
            });
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        dialog.show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
