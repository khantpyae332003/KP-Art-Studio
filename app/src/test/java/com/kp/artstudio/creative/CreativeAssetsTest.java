package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.assets.ShapeAndStickerCatalog;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CreativeAssetsTest {
    @Test public void catalogHasUniqueIdsAndSearchWorksOffline() {
        Set<String> ids = new HashSet<>();
        for (ShapeAndStickerCatalog.AssetSpec spec : ShapeAndStickerCatalog.all()) {
            assertTrue("Duplicate shape id: " + spec.id, ids.add(spec.id));
            assertTrue(spec.license.contains("GPL-3.0"));
        }
        assertTrue(ShapeAndStickerCatalog.all().size() >= 25);
        assertFalse(ShapeAndStickerCatalog.search("speech", null).isEmpty());
        assertFalse(ShapeAndStickerCatalog.search("", ShapeAndStickerCatalog.CAT_BADGES).isEmpty());
        assertTrue(ShapeAndStickerCatalog.supports("crescent"));
    }
}
