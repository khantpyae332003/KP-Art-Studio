package com.kp.artstudio;

import java.text.Normalizer;
import java.util.Locale;

/** Canonical Unicode matching without stripping Burmese or Thai combining marks. */
final class GallerySearch {
    private GallerySearch() {}
    static boolean matches(String label, String query) {
        return normalize(label).contains(normalize(query));
    }
    private static String normalize(String value) {
        return Normalizer.normalize(value == null ? "" : value.trim(), Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
    }
}
