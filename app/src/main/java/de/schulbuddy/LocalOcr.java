package de.schulbuddy;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

final class LocalOcr {
    private LocalOcr() {
    }

    static String recognize(byte[] jpeg) throws Exception {
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (bitmap == null) {
            throw new IllegalArgumentException("Dieses Fotoformat kann nicht gelesen werden.");
        }
        TextRecognizer recognizer = TextRecognition.getClient(
                TextRecognizerOptions.DEFAULT_OPTIONS);
        try {
            return Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
                    .getText().trim();
        } finally {
            recognizer.close();
            bitmap.recycle();
        }
    }
}
