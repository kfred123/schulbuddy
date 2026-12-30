package de.schulbuddy;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

final class PhotoInput implements AutoCloseable {
    private final List<InputStream> streams = new ArrayList<>();

    static PhotoInput open(ContentResolver resolver, Uri uri) throws Exception {
        PhotoInput photo = new PhotoInput();
        try {
            // Hold the original streams so rebuilding the Activity cannot invalidate the source.
            for (int i = 0; i < 3; i++) {
                InputStream stream = resolver.openInputStream(uri);
                if (stream == null) {
                    throw new IOException("Das Foto kann nicht geöffnet werden.");
                }
                photo.streams.add(stream);
            }
            return photo;
        } catch (Exception failure) {
            try {
                photo.close();
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    byte[] read() throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(streams.get(0), null, bounds);
        if (bounds.outWidth < 1 || bounds.outHeight < 1
                || (long) bounds.outWidth * bounds.outHeight > 200_000_000L) {
            throw new IOException("Dieses Foto ist beschädigt oder zu groß.");
        }
        ExifInterface exif = new ExifInterface(streams.get(1));
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > 1440
                || bounds.outHeight / options.inSampleSize > 1440) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap = BitmapFactory.decodeStream(streams.get(2), null, options);
        if (bitmap == null) {
            throw new IOException("Dieses Fotoformat kann nicht gelesen werden.");
        }
        try {
            if (exif.isFlipped() || exif.getRotationDegrees() != 0) {
                Matrix orientation = new Matrix();
                if (exif.isFlipped()) {
                    orientation.setScale(-1, 1);
                }
                orientation.postRotate(exif.getRotationDegrees());
                Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(),
                        bitmap.getHeight(), orientation, true);
                if (rotated != bitmap) {
                    bitmap.recycle();
                    bitmap = rotated;
                }
            }
            int maxDimension = Math.max(bitmap.getWidth(), bitmap.getHeight());
            if (maxDimension > 1440) {
                float scale = 1440f / maxDimension;
                int width = Math.max(1, Math.round(bitmap.getWidth() * scale));
                int height = Math.max(1, Math.round(bitmap.getHeight() * scale));
                Bitmap resized = Bitmap.createScaledBitmap(bitmap, width, height, true);
                if (resized != bitmap) {
                    bitmap.recycle();
                    bitmap = resized;
                }
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                throw new IOException("Das Foto konnte nicht vorbereitet werden.");
            }
            if (output.size() > 4_000_000) {
                throw new IOException("Das verkleinerte Foto ist zu groß.");
            }
            return output.toByteArray();
        } finally {
            bitmap.recycle();
        }
    }

    @Override
    public void close() throws IOException {
        IOException failure = null;
        for (InputStream stream : streams) {
            try {
                stream.close();
            } catch (IOException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        streams.clear();
        if (failure != null) {
            throw failure;
        }
    }
}
