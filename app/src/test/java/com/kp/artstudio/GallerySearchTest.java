package com.kp.artstudio;

import org.junit.Test;
import static org.junit.Assert.*;

public final class GallerySearchTest {
    @Test public void findsCaseInsensitiveAndCanonicalNames() {
        assertTrue(GallerySearch.matches("Café Poster", "  CAFE\u0301 "));
        assertTrue(GallerySearch.matches("မြန်မာ ပိုစတာ", "မြန်မာ"));
        assertTrue(GallerySearch.matches("โปสเตอร์ ภาษาไทย", "ภาษาไทย"));
        assertFalse(GallerySearch.matches("Poster", "missing"));
        assertTrue(GallerySearch.matches("Poster", ""));
    }
}
