package com.kp.artstudio;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Revalidate an explicitly installed, pinned model before opening an inference session. */
final class ModelIntegrity {
    static void verify(File file, long expectedSize, String expectedSha256) throws IOException {
        if (file == null || !file.isFile() || expectedSize <= 0 || file.length() != expectedSize
                || expectedSha256 == null || !expectedSha256.matches("[0-9a-f]{64}"))
            throw new IOException("Missing or incompatible model");
        final MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException failure) { throw new IOException("SHA-256 unavailable", failure); }
        long size = 0;
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) {
                size += count;
                if (size > expectedSize) throw new IOException("Model size changed");
                digest.update(buffer, 0, count);
            }
        }
        StringBuilder actual = new StringBuilder(64);
        for (byte value : digest.digest()) {
            actual.append(Character.forDigit((value & 255) >>> 4, 16));
            actual.append(Character.forDigit(value & 15, 16));
        }
        if (size != expectedSize || !expectedSha256.contentEquals(actual))
            throw new IOException("Unrecognized model checksum");
    }
    private ModelIntegrity() {}
}
