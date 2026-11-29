package com.kp.artstudio;

import android.graphics.BlendMode;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.os.Build;

final class LayerBlend {
    static final String[] MODES = {"normal", "screen", "multiply", "overlay", "darken", "lighten",
            "difference", "add", "exclusion", "soft_light", "hard_light", "color_dodge", "color_burn",
            "hue", "saturation", "color", "luminosity"};

    static int supportedCount() { return Build.VERSION.SDK_INT >= 29 ? MODES.length : 2; }

    static boolean supports(String key) {
        for (int i = 0; i < supportedCount(); i++) if (MODES[i].equals(key)) return true;
        return false;
    }

    static void apply(Paint paint, String mode) {
        if ("screen".equals(mode)) {
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        } else if (Build.VERSION.SDK_INT >= 29) {
            switch (mode) {
                case "multiply": paint.setBlendMode(BlendMode.MULTIPLY); break;
                case "overlay": paint.setBlendMode(BlendMode.OVERLAY); break;
                case "darken": paint.setBlendMode(BlendMode.DARKEN); break;
                case "lighten": paint.setBlendMode(BlendMode.LIGHTEN); break;
                case "difference": paint.setBlendMode(BlendMode.DIFFERENCE); break;
                case "add": paint.setBlendMode(BlendMode.PLUS); break;
                case "exclusion": paint.setBlendMode(BlendMode.EXCLUSION); break;
                case "soft_light": paint.setBlendMode(BlendMode.SOFT_LIGHT); break;
                case "hard_light": paint.setBlendMode(BlendMode.HARD_LIGHT); break;
                case "color_dodge": paint.setBlendMode(BlendMode.COLOR_DODGE); break;
                case "color_burn": paint.setBlendMode(BlendMode.COLOR_BURN); break;
                case "hue": paint.setBlendMode(BlendMode.HUE); break;
                case "saturation": paint.setBlendMode(BlendMode.SATURATION); break;
                case "color": paint.setBlendMode(BlendMode.COLOR); break;
                case "luminosity": paint.setBlendMode(BlendMode.LUMINOSITY); break;
                default: break;
            }
        }
    }

    private LayerBlend() {}
}
