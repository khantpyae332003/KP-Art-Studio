package com.kp.artstudio.creative;

import static org.junit.Assert.*;

import com.kp.artstudio.creative.text.FontValidator;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class TypographyAndBrushUnitTest {
    @Test public void fontValidatorAcceptsValidHeadersAndRejectsCorruptedFiles() throws Exception {
        assertTrue(FontValidator.isValidFontHeader(new byte[]{0x00, 0x01, 0x00, 0x00}));
        assertTrue(FontValidator.isValidFontHeader(new byte[]{'O', 'T', 'T', 'O'}));
        assertTrue(FontValidator.isValidFontHeader(new byte[]{'t', 'r', 'u', 'e'}));
        assertFalse(FontValidator.isValidFontHeader(new byte[]{'P', 'K', 0x03, 0x04}));
        assertFalse(FontValidator.isValidFontHeader(new byte[]{1, 2}));

        File temp = File.createTempFile("bad-font", ".ttf");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(new byte[64]);
            }
            try {
                FontValidator.validateFontFile(temp);
                fail("Expected IOException for invalid font header");
            } catch (IOException expected) {
                // Expected
            }
        } finally {
            temp.delete();
        }
    }
}
