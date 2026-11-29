package com.kp.artstudio.creative.text;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * Validates local TTF/OTF font files before passing them to Android Typeface.
 */
public final class FontValidator {
    public static final long MAX_FONT_BYTES = 8L * 1024L * 1024L;

    private FontValidator() {}

    public static boolean isValidFontHeader(byte[] header) {
        if (header == null || header.length < 4) return false;
        int b0 = header[0] & 0xff;
        int b1 = header[1] & 0xff;
        int b2 = header[2] & 0xff;
        int b3 = header[3] & 0xff;
        if (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) return true;
        if (b0 == 'O' && b1 == 'T' && b2 == 'T' && b3 == 'O') return true;
        if (b0 == 't' && b1 == 'r' && b2 == 'u' && b3 == 'e') return true;
        return b0 == 't' && b1 == 't' && b2 == 'c' && b3 == 'f';
    }

    public static void validateFontFile(File file) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("Font file does not exist");
        }
        long len = file.length();
        if (len < 12 || len > MAX_FONT_BYTES) {
            throw new IOException("Invalid font file size: " + len);
        }
        byte[] header = new byte[4];
        try (FileInputStream in = new FileInputStream(file)) {
            int read = in.read(header);
            if (read < 4 || !isValidFontHeader(header)) {
                throw new IOException("Unsupported or corrupted font header");
            }
        }
    }
}
