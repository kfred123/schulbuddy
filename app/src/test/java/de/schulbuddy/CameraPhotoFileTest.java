package de.schulbuddy;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CameraPhotoFileTest {
    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void cameraOutputRequiresSuccessfulResultAndNonemptyFile() throws Exception {
        File imageFile = temporaryFolder.newFile("capture.jpg");
        try (FileOutputStream output = new FileOutputStream(imageFile)) {
            output.write(1);
        }

        assertTrue(CameraPhotoFile.hasUsableOutput(true, imageFile));
        assertFalse(CameraPhotoFile.hasUsableOutput(false, imageFile));
        assertFalse(CameraPhotoFile.hasUsableOutput(true, null));
    }

    @Test
    public void emptyCameraOutputIsNotUsable() throws Exception {
        File imageFile = temporaryFolder.newFile("empty.jpg");

        assertFalse(CameraPhotoFile.hasUsableOutput(true, imageFile));
    }

    @Test
    public void cleanupDeletesCaptureAndAcceptsMissingFile() throws Exception {
        File imageFile = temporaryFolder.newFile("capture.jpg");

        assertTrue(CameraPhotoFile.delete(imageFile));
        assertFalse(imageFile.exists());
        assertTrue(CameraPhotoFile.delete(imageFile));
    }
}
