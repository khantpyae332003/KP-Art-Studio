package com.kp.artstudio;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import android.graphics.Bitmap;
import android.graphics.Color;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.security.MessageDigest;
import java.util.Collections;

final class PersonSegmentation {
    static final String SHA256 = "552d8a984054e59b5d773d24b9b12022b22046ceb2bbc4c9aaeaceb36a9ddf24";
    static final long MODEL_SIZE = 6_163_938;
    private static final int EDGE = 192;
    private static final String OUTPUT = "save_infer_model/scale_0.tmp_1";

    static synchronized void install(File target, InputStream input) throws Exception {
        if (input == null) throw new IOException("Missing model");
        File stage = File.createTempFile("model-", ".onnx", target.getParentFile());
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            long size = 0;
            try (FileOutputStream output = new FileOutputStream(stage)) {
                byte[] buffer = new byte[32768];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > MODEL_SIZE) throw new IOException("Model is too large");
                    sha.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                }
                output.getFD().sync();
            }
            StringBuilder actual = new StringBuilder();
            for (byte value : sha.digest()) actual.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
            if (size != MODEL_SIZE || !SHA256.contentEquals(actual)) throw new IOException("Unrecognized model checksum");
            java.nio.file.Files.move(stage.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            stage.delete();
        }
    }

    static synchronized Bitmap mask(File model, Bitmap bitmap) throws OrtException, IOException {
        ModelIntegrity.verify(model, MODEL_SIZE, SHA256);
        int area = EDGE * EDGE;
        int[] pixels = new int[area];
        Bitmap input = Bitmap.createScaledBitmap(bitmap, EDGE, EDGE, true);
        try {
            input.getPixels(pixels, 0, EDGE, 0, 0, EDGE, EDGE);
        } finally {
            if (input != bitmap) input.recycle();
        }
        float[] data = new float[3 * area];
        for (int i = 0; i < area; i++) {
            data[i] = Color.red(pixels[i]) / 127.5f - 1;
            data[area + i] = Color.green(pixels[i]) / 127.5f - 1;
            data[2 * area + i] = Color.blue(pixels[i]) / 127.5f - 1;
        }
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(2);
            try (OrtSession session = environment.createSession(model.getPath(), options)) {
                if (session.getInputNames().size() != 1 || !session.getOutputNames().contains(OUTPUT))
                    throw new IOException("Incompatible model signature");
                try (OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(data),
                         new long[]{1, 3, EDGE, EDGE});
                 OrtSession.Result result = session.run(Collections.singletonMap(
                         session.getInputNames().iterator().next(), tensor), Collections.singleton(OUTPUT))) {
                Object raw = result.get(0).getValue();
                if (!(raw instanceof float[][][][])) throw new IOException("Unexpected model output");
                float[][][][] scores = (float[][][][]) raw;
                if (scores.length != 1 || scores[0] == null || scores[0].length != 2)
                    throw new IOException("Unexpected mask shape");
                for (float[][] channel : scores[0]) {
                    if (channel == null || channel.length != EDGE) throw new IOException("Unexpected mask height");
                    for (float[] row : channel)
                        if (row == null || row.length != EDGE) throw new IOException("Unexpected mask width");
                }
                for (int y = 0; y < EDGE; y++) {
                    for (int x = 0; x < EDGE; x++) {
                        float background = scores[0][0][y][x], foreground = scores[0][1][y][x];
                        if (!Float.isFinite(foreground) || !Float.isFinite(background)) {
                            throw new IOException("Invalid mask intensity");
                        }
                        pixels[y * EDGE + x] = foreground >= background ? Color.WHITE : Color.TRANSPARENT;
                    }
                }
                return Bitmap.createBitmap(pixels, EDGE, EDGE, Bitmap.Config.ARGB_8888);
                }
            }
        }
    }

    private PersonSegmentation() {}
}
