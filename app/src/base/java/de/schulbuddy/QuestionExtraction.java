package de.schulbuddy;

import java.util.concurrent.Executor;

final class QuestionExtraction {
    private QuestionExtraction() {
    }

    static boolean supportsLocalModel() {
        return false;
    }

    static void checkStatus(Executor executor, QuestionExtractionCallbacks.Status callback) {
        executor.execute(() -> callback.onResult(QuestionModelStatus.UNAVAILABLE, null));
    }

    static void download(Executor executor, QuestionExtractionCallbacks.Download callback) {
        executor.execute(() -> callback.onComplete(
                new IllegalStateException("Diese App-Variante enthält keine lokale KI.")));
    }

    static void extract(String text, Executor executor,
                        QuestionExtractionCallbacks.Result callback) {
        executor.execute(() -> callback.onComplete(null,
                new IllegalStateException("Diese App-Variante enthält keine lokale KI.")));
    }

    static void generateExercises(Note note, ExerciseGeneration.Settings settings, Executor executor,
                                  ExerciseGeneration.Result callback) {
        executor.execute(() -> callback.onComplete(null,
                new IllegalStateException("Diese App-Variante enthält keine lokale KI.")));
    }

    static void suggestCaption(String text, Executor executor,
                               QuestionExtractionCallbacks.Caption callback) {
        executor.execute(() -> callback.onComplete(null,
                new IllegalStateException("Diese App-Variante enthält keine lokale KI.")));
    }
}
