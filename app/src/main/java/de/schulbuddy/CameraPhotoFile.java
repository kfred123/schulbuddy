package de.schulbuddy;

import java.io.File;

final class CameraPhotoFile {
    private CameraPhotoFile() { }

    static boolean hasUsableOutput(boolean resultOk, File imageFile) {
        return resultOk && imageFile != null && imageFile.isFile() && imageFile.length() > 0;
    }

    static boolean delete(File imageFile) {
        return imageFile == null || !imageFile.exists() || imageFile.delete();
    }
}
