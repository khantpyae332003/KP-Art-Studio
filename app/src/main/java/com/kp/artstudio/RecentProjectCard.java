package com.kp.artstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A dashboard shortcut to an existing editable local project. */
final class RecentProjectCard extends LinearLayout {
    private final ImageView thumbnail;

    RecentProjectCard(Context context) {
        this(context, "", "", () -> {});
    }

    RecentProjectCard(Context context, AttributeSet attrs) {
        this(context, "", "", () -> {});
    }

    RecentProjectCard(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, "", "", () -> {});
    }

    RecentProjectCard(Context context, String title, String detail, Runnable open) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xff20232e);
        background.setCornerRadius(dp(14));
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x33b6a1ff), background, null));
        setFocusable(true);
        setClickable(true);
        setContentDescription(title + ", " + detail);
        setOnClickListener(view -> open.run());
        thumbnail = new ImageView(context);
        thumbnail.setScaleType(ImageView.ScaleType.FIT_CENTER);
        thumbnail.setBackgroundColor(0xff141620);
        thumbnail.setImageDrawable(getResources().getDrawable(android.R.drawable.ic_menu_gallery, context.getTheme()));
        thumbnail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(thumbnail, new LayoutParams(-1, dp(104)));
        TextView name = new TextView(context);
        name.setText(title);
        name.setTextColor(0xffeef0f8);
        name.setTextSize(14);
        name.setTypeface(null, Typeface.BOLD);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(name, new LayoutParams(-1, -2));
        TextView metadata = new TextView(context);
        metadata.setText(detail);
        metadata.setTextColor(0xffa7aabb);
        metadata.setTextSize(12);
        metadata.setMaxLines(2);
        metadata.setEllipsize(TextUtils.TruncateAt.END);
        metadata.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(metadata, new LayoutParams(-1, -2));
    }

    void setThumbnail(Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) thumbnail.setImageBitmap(bitmap);
    }

    @Override public CharSequence getAccessibilityClassName() {
        return android.widget.Button.class.getName();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
