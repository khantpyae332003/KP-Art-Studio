package com.kp.artstudio;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class FilterFavoritesTest {
    @Test public void favoritesPersistAcrossInstancesAndCanBeRemoved() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences("filter-favorites-regression", Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        try {
            FilterFavorites favorites = new FilterFavorites(prefs);
            assertFalse(favorites.contains("mono"));
            favorites.toggle("mono");
            favorites.toggle("vivid");
            favorites.toggle("");
            FilterFavorites restored = new FilterFavorites(prefs);
            assertTrue(restored.contains("mono"));
            assertTrue(restored.contains("vivid"));
            assertTrue(restored.contains(""));
            restored.toggle("mono");
            assertFalse(new FilterFavorites(prefs).contains("mono"));
            assertTrue(restored.contains("vivid"));
        } finally {
            prefs.edit().clear().commit();
        }
    }
}
