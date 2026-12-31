package de.schulbuddy;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.UriPermission;
import android.net.Uri;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class QueuedPhoto implements AutoCloseable {
    static final class Sources {
        private final ContentResolver resolver;
        private final Set<File> cameraFiles = new HashSet<>();
        private final Map<Uri, Integer> galleryReads = new HashMap<>();

        Sources(ContentResolver resolver) {
            this.resolver = resolver;
        }

        synchronized void releasePreviousProcessGrants() {
            // Only the photo queue takes persistent grants; its work is not resumed on restart.
            for (UriPermission grant : resolver.getPersistedUriPermissions()) {
                if (grant.isReadPermission() && !galleryReads.containsKey(grant.getUri())) {
                    try {
                        resolver.releasePersistableUriPermission(grant.getUri(),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (SecurityException failure) {
                        Log.w("Schulbuddy", "Eine alte Fotofreigabe konnte nicht aufgehoben werden.");
                    }
                }
            }
        }

        synchronized QueuedPhoto retain(Uri uri, File cameraFile) {
            if (cameraFile != null) {
                cameraFiles.add(cameraFile);
            } else {
                Integer reads = galleryReads.get(uri);
                if (reads == null) {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    galleryReads.put(uri, 1);
                } else {
                    galleryReads.put(uri, reads + 1);
                }
            }
            return new QueuedPhoto(this, uri, cameraFile);
        }

        synchronized boolean ownsCameraFile(File file) {
            return cameraFiles.contains(file);
        }

        synchronized void release(Uri uri, File cameraFile) throws IOException {
            if (cameraFile != null) {
                cameraFiles.remove(cameraFile);
                if (!CameraPhotoFile.delete(cameraFile)) {
                    throw new IOException("Die temporäre Kameraaufnahme konnte nicht gelöscht werden.");
                }
            } else {
                int reads = galleryReads.get(uri);
                if (reads == 1) {
                    galleryReads.remove(uri);
                    resolver.releasePersistableUriPermission(uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } else {
                    galleryReads.put(uri, reads - 1);
                }
            }
        }
    }

    private final Sources sources;
    private final Uri uri;
    private final File cameraFile;

    private QueuedPhoto(Sources sources, Uri uri, File cameraFile) {
        this.sources = sources;
        this.uri = uri;
        this.cameraFile = cameraFile;
    }

    byte[] read() throws Exception {
        try (PhotoInput input = PhotoInput.open(sources.resolver, uri)) {
            return input.read();
        }
    }

    @Override
    public void close() throws IOException {
        sources.release(uri, cameraFile);
    }
}
