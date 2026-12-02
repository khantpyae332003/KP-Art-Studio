package com.kp.artstudio;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.Assert.*;

public class VideoAiSafetyTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private static final String ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test public void movesClipsInBothDirectionsAndPreservesDuplicates() {
        ArrayList<String> clips = new ArrayList<>(Arrays.asList("a", "b", "a", "c"));
        ClipOrder.move(clips, 0, 3);
        assertEquals(Arrays.asList("b", "a", "c", "a"), clips);
        ClipOrder.move(clips, 3, 0);
        assertEquals(Arrays.asList("a", "b", "a", "c"), clips);
        ClipOrder.move(clips, 1, 1);
        assertEquals(Arrays.asList("a", "b", "a", "c"), clips);
    }

    @Test public void rejectsInvalidPositionBeforeMutation() {
        ArrayList<String> clips = new ArrayList<>(Arrays.asList("a", "b"));
        assertThrows(IndexOutOfBoundsException.class, () -> ClipOrder.move(clips, 0, 2));
        assertEquals(Arrays.asList("a", "b"), clips);
    }

    @Test public void verifiesBytesAndRejectsSameSizeTampering() throws Exception {
        File model = folder.newFile("synthetic.onnx");
        Files.write(model.toPath(), new byte[]{97,98,99});
        ModelIntegrity.verify(model, 3, ABC);
        Files.write(model.toPath(), new byte[]{97,98,100});
        assertThrows(IOException.class, () -> ModelIntegrity.verify(model, 3, ABC));
        assertThrows(IOException.class, () -> ModelIntegrity.verify(model, 4, ABC));
        assertThrows(IOException.class, () -> ModelIntegrity.verify(model, 3, "bad"));
    }
}
