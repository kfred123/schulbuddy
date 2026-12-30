package de.schulbuddy;

import android.util.AtomicFile;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class EncryptedFile implements NoteRepository.Storage {
    private final File base;
    private final AtomicFile file;
    private final SecureStorage storage;

    EncryptedFile(File file, SecureStorage storage) {
        this.base = file;
        this.file = new AtomicFile(file);
        this.storage = storage;
    }

    @Override
    public boolean exists() {
        return base.exists() || new File(base.getPath() + ".bak").exists();
    }

    @Override
    public byte[] read() throws Exception {
        try (InputStream input = file.openRead();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 8_000_000) {
                    throw new IOException("Die lokal gespeicherte Datei ist zu groß.");
                }
                output.write(buffer, 0, count);
            }
            if (output.size() == 0) {
                throw new IOException("Die lokal gespeicherte Datei ist beschädigt.");
            }
            return storage.decryptContent(output.toByteArray());
        }
    }

    @Override
    public void write(byte[] plaintext) throws Exception {
        byte[] ciphertext = storage.encryptContent(plaintext);
        FileOutputStream output = file.startWrite();
        try {
            output.write(ciphertext);
            file.finishWrite(output);
        } catch (Exception failure) {
            file.failWrite(output);
            throw failure;
        }
    }
}
