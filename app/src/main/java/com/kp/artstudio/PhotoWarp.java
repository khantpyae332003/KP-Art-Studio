package com.kp.artstudio;

import android.graphics.Matrix;
import android.graphics.RectF;

import org.json.JSONObject;

final class PhotoWarp {
    static Matrix matrix(RectF bounds, JSONObject layer) {
        float skew = Scene.value(layer, "skewX", 0);
        float perspective = Scene.value(layer, "perspective", 0);
        if (skew == 0 && perspective == 0) return null;
        float width = bounds.width();
        float insetTop = Math.max(0, perspective) * width;
        float insetBottom = Math.max(0, -perspective) * width;
        float topShift = Math.max(0, skew) * width;
        float bottomShift = Math.max(0, -skew) * width;
        float source[] = {bounds.left, bounds.top, bounds.right, bounds.top,
                bounds.right, bounds.bottom, bounds.left, bounds.bottom};
        float destination[] = {bounds.left + Math.max(insetTop, topShift), bounds.top,
                bounds.right - Math.max(insetTop, bottomShift), bounds.top,
                bounds.right - Math.max(insetBottom, topShift), bounds.bottom,
                bounds.left + Math.max(insetBottom, bottomShift), bounds.bottom};
        Matrix warp = new Matrix();
        return warp.setPolyToPoly(source, 0, destination, 0, 4) ? warp : null;
    }

    private PhotoWarp() {}
}
