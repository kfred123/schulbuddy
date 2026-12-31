package de.schulbuddy;

import android.util.Log;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;

final class WorksheetAnalyses {
    static final String MODEL_DOWNLOAD_NEEDED = "Das lokale KI-Modell muss noch geladen werden.";
    private final AnalysisQueue queue;
    private final NoteRepository notes;
    private final SecureStorage storage;
    private final File images;
    private final AppDiagnostics diagnostics;

    WorksheetAnalyses(AnalysisQueue queue, NoteRepository notes, SecureStorage storage,
                      File images, AppDiagnostics diagnostics) {
        this.queue = queue;
        this.notes = notes;
        this.storage = storage;
        this.images = images;
        this.diagnostics = diagnostics;
    }

    void submitPhoto(QueuedPhoto photo, String subject, String grade, String targetId, String apiKey) {
        String id = UUID.randomUUID().toString();
        String noteId = targetId == null ? UUID.randomUUID().toString() : targetId;
        queue.submit(id, noteId, targetId == null ? AnalysisQueue.Kind.IMPORT : AnalysisQueue.Kind.APPEND,
                new AnalysisQueue.Work() {
                    @Override
                    public void start(Executor callbacks, AnalysisQueue.Completion done) {
                        byte[] image;
                        try (QueuedPhoto input = photo) {
                            image = input.read();
                        } catch (Exception failure) {
                            done.finish(message(failure));
                            return;
                        }
                        try {
                            if (targetId == null) {
                                importPhoto(id, noteId, image, subject, grade, apiKey, callbacks, done);
                            } else {
                                appendPhoto(id, image, targetId, apiKey, callbacks, done);
                            }
                        } catch (Exception failure) {
                            photoFailure(apiKey, "Fotoanalyse fehlgeschlagen", failure, done);
                        }
                    }

                    @Override
                    public void discard() throws IOException {
                        photo.close();
                    }
                });
    }

    private void importPhoto(String job, String id, byte[] image, String subject, String grade,
                             String key, Executor callbacks, AnalysisQueue.Completion done)
            throws Exception {
        String text;
        String summary = "";
        String keywords = "";
        String caption = "";
        List<QuizQuestion> quiz = new ArrayList<>();
        if (key == null) {
            text = requireText(LocalOcr.recognize(image));
        } else {
            diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (neues Foto)");
            JSONObject analysis = GeminiClient.analyze(image, key, subject, grade);
            text = requireText(analysis.optString("recognizedText", ""));
            summary = requireText(analysis.optString("summary", ""));
            keywords = requireText(analysis.optString("keywords", ""));
            quiz = GeminiClient.parseQuizQuestions(analysis);
            caption = Note.shortenCaption(GeminiClient.analysisCaption(analysis));
        }
        long created = System.currentTimeMillis();
        File path = imagePath(id + ".enc");
        Note note = new Note(id, subject, grade, created, Collections.singletonList(path.getName()),
                text, summary, keywords, new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_NOT_RUN, "", quiz,
                caption.isEmpty() ? Note.defaultCaption(subject, created, summary) : caption, false);
        boolean localModel = QuestionExtraction.supportsLocalModel();
        new EncryptedFile(path, storage).write(image);
        try {
            note = notes.add(note, localModel ? null : job);
        } catch (Exception failure) {
            cleanup(path, failure);
            throw failure;
        }
        afterPhoto(job, note, key == null, callbacks, done);
    }

    private void appendPhoto(String job, byte[] image, String noteId, String key, Executor callbacks,
                             AnalysisQueue.Completion done) throws Exception {
        Note input = notes.requireNote(noteId);
        NoteRepository.Revision revision = new NoteRepository.Revision(input);
        if (key != null) {
            diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (Foto hinzufügen)");
        }
        String text = requireText(key == null ? LocalOcr.recognize(image)
                : GeminiClient.recognizePhotoText(image, key, input.subject, input.grade));
        boolean localModel = QuestionExtraction.supportsLocalModel();
        File path = imagePath(appendImageFile(job));
        new EncryptedFile(path, storage).write(image);
        Note saved;
        try {
            saved = commitAppend(notes, noteId, revision, job, text, !localModel);
        } catch (Exception failure) {
            cleanup(path, failure);
            throw failure;
        }
        afterPhoto(job, saved, true, callbacks, done);
    }

    static Note commitAppend(NoteRepository notes, String noteId, NoteRepository.Revision revision,
                             String job, String text, boolean analysisComplete) throws Exception {
        return notes.update(noteId, revision, analysisComplete ? job : null,
                target -> target.appendPhotoAndSave(appendImageFile(job), text, () -> {}));
    }

    private static String appendImageFile(String taskId) {
        // The photo reference and OCR text are committed together in the note.
        return taskId + ".enc";
    }

    static boolean hasSavedAppend(AnalysisQueue.Task task, Note note) {
        return task.kind == AnalysisQueue.Kind.APPEND && note != null
                && note.id.equals(task.noteId) && note.imageFiles.contains(appendImageFile(task.id));
    }

    void reread(Note input, String key) {
        String job = UUID.randomUUID().toString();
        NoteRepository.Revision revision = new NoteRepository.Revision(input);
        queue.submit(job, input.id, AnalysisQueue.Kind.REREAD, (callbacks, done) -> {
            try {
                if (key != null) {
                    diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (gespeichertes Foto)");
                }
                StringBuilder recognized = new StringBuilder();
                for (String photo : input.imageFiles) {
                    notes.requireCurrent(input.id, revision);
                    byte[] image = new EncryptedFile(imagePath(photo), storage).read();
                    String page = requireText(key == null ? LocalOcr.recognize(image)
                            : GeminiClient.recognizePhotoText(image, key, input.subject, input.grade));
                    if (recognized.length() != 0) {
                        recognized.append("\n\n");
                    }
                    recognized.append(page);
                }
                notes.update(input.id, revision, job, target ->
                        target.replaceRecognizedTextAndSave(recognized.toString(), () -> {}));
                done.finish(null);
            } catch (Exception failure) {
                photoFailure(key, "Erneutes Auslesen fehlgeschlagen", failure, done);
            }
        });
    }

    void retryLocalAnalysis(String noteId, boolean regenerateCaption, boolean downloadApproved) {
        String job = UUID.randomUUID().toString();
        AnalysisQueue.Kind kind = regenerateCaption ? AnalysisQueue.Kind.EXTRACT_WITH_CAPTION
                : AnalysisQueue.Kind.EXTRACT;
        queue.submit(job, noteId, kind, (callbacks, done) -> {
            Note input = notes.requireNote(noteId);
            QuestionExtraction.checkStatus(callbacks, (status, error) -> {
                if (error != null) {
                    done.finish(message(error));
                } else if (status == QuestionModelStatus.AVAILABLE) {
                    extract(job, input, regenerateCaption, callbacks, done);
                } else if (status == QuestionModelStatus.DOWNLOADABLE) {
                    if (!downloadApproved) {
                        done.finish(MODEL_DOWNLOAD_NEEDED);
                        return;
                    }
                    QuestionExtraction.download(callbacks, failure -> {
                        if (failure != null) {
                            done.finish(message(failure));
                        } else {
                            extract(job, input, regenerateCaption, callbacks, done);
                        }
                    });
                } else {
                    done.finish("Das lokale KI-Modell ist derzeit nicht verfügbar.");
                }
            });
        });
    }

    void exercises(Note input, ExerciseGeneration.Settings settings, String key,
                   boolean downloadApproved) {
        String job = UUID.randomUUID().toString();
        NoteRepository.Revision revision = new NoteRepository.Revision(input);
        queue.submit(job, input.id, AnalysisQueue.Kind.EXERCISES, (callbacks, done) -> {
            try {
                notes.requireCurrent(input.id, revision);
                if (key != null) {
                    saveExercises(job, input, revision, settings,
                            GeminiClient.generateExercises(input, settings, key), null, done);
                    return;
                }
                Runnable generate = () -> QuestionExtraction.generateExercises(input, settings,
                        callbacks, (result, error) -> saveExercises(job, input, revision, settings,
                                result, error, done));
                QuestionExtraction.checkStatus(callbacks, (status, error) -> {
                    if (error != null) {
                        done.finish(message(error));
                    } else if (status == QuestionModelStatus.AVAILABLE) {
                        generate.run();
                    } else if (status == QuestionModelStatus.DOWNLOADABLE && downloadApproved) {
                        QuestionExtraction.download(callbacks, failure -> {
                            if (failure == null) {
                                generate.run();
                            } else {
                                done.finish(message(failure));
                            }
                        });
                    } else {
                        done.finish(status == QuestionModelStatus.DOWNLOADABLE
                                ? MODEL_DOWNLOAD_NEEDED : "Das lokale Modell ist nicht verfügbar.");
                    }
                });
            } catch (Exception failure) {
                done.finish(message(failure));
            }
        });
    }

    private void saveExercises(String job, Note input, NoteRepository.Revision revision,
                               ExerciseGeneration.Settings settings, List<QuizQuestion> questions,
                               Exception error, AnalysisQueue.Completion done) {
        try {
            if (error != null) {
                throw error;
            }
            commitExercises(notes, job, input, revision, settings, questions);
            done.finish(null);
        } catch (Exception failure) {
            done.finish(message(failure));
        }
    }

    static void commitExercises(NoteRepository notes, String job, Note input,
                                NoteRepository.Revision revision,
                                ExerciseGeneration.Settings settings, List<QuizQuestion> questions)
            throws Exception {
        if (questions == null || questions.size() != settings.questionCount) {
            throw new AnalysisInputException("Es wurden nicht alle angeforderten Aufgaben erstellt.");
        }
        notes.update(input.id, revision, job, target -> target.exercises.add(
                new Note.Exercise(settings.label(), questions, System.currentTimeMillis())));
    }

    private void afterPhoto(String job, Note note, boolean caption, Executor callbacks,
                            AnalysisQueue.Completion done) {
        if (!QuestionExtraction.supportsLocalModel()) {
            done.finish(null);
            return;
        }
        QuestionExtraction.checkStatus(callbacks, (status, error) -> {
            if (error != null) {
                done.finish(message(error));
            } else if (status == QuestionModelStatus.AVAILABLE) {
                extract(job, note, caption, callbacks, done);
            } else {
                done.finish(status == QuestionModelStatus.DOWNLOADABLE
                        ? MODEL_DOWNLOAD_NEEDED
                        : "Das lokale KI-Modell ist derzeit nicht verfügbar.");
            }
        });
    }

    private void extract(String job, Note input, boolean caption, Executor callbacks,
                         AnalysisQueue.Completion done) {
        NoteRepository.Revision revision = new NoteRepository.Revision(input);
        QuestionExtraction.extract(input.recognizedText, callbacks, (questions, error) -> {
            try {
                notes.update(input.id, revision, error == null && !caption ? job : null, target -> {
                    if (error == null) {
                        target.questions.clear();
                        target.questions.addAll(questions);
                        target.questionExtractionStatus = Note.QUESTION_STATUS_COMPLETE;
                        target.questionExtractionSource = "local";
                    } else if (!target.hasCompletedQuestionExtraction()) {
                        target.questionExtractionStatus = Note.QUESTION_STATUS_ERROR;
                    }
                });
                if (caption && !input.captionEdited) {
                    QuestionExtraction.suggestCaption(input.recognizedText, callbacks,
                            (suggestion, captionError) -> {
                                try {
                                    if (captionError != null) {
                                        throw captionError;
                                    }
                                    notes.update(input.id, revision, error == null ? job : null,
                                            target -> target.applySuggestedCaptionAndSave(
                                                    suggestion, () -> {}));
                                    done.finish(error == null ? null : message(error));
                                } catch (Exception failure) {
                                    done.finish(message(failure));
                                }
                            });
                } else {
                    if (caption && error == null) {
                        notes.update(input.id, revision, job, target -> {});
                    }
                    done.finish(error == null ? null : message(error));
                }
            } catch (Exception failure) {
                done.finish(message(failure));
            }
        });
    }

    private File imagePath(String name) throws IOException {
        if (!images.isDirectory() && !images.mkdirs() && !images.isDirectory()) {
            throw new IOException("Der geschützte Fotospeicher konnte nicht angelegt werden.");
        }
        return new File(images, name);
    }

    private static void cleanup(File path, Exception failure) {
        if (!path.delete()) {
            failure.addSuppressed(new IOException("Das verschlüsselte Foto konnte nicht "
                    + "entfernt werden."));
        }
    }

    private void photoFailure(String key, String operation, Exception failure,
                              AnalysisQueue.Completion done) {
        if (key != null) {
            diagnostics.recordFailure(operation, failure);
        }
        done.finish(message(failure));
    }

    private static String requireText(String text) throws IOException {
        if (text == null || text.trim().isEmpty()) {
            throw new AnalysisInputException("Auf dem Foto wurde kein Text erkannt.");
        }
        return text.trim();
    }

    static String message(Exception exception) {
        if (exception instanceof GeminiClient.RequestTimeout) {
            return exception.getMessage();
        }
        if (exception instanceof AnalysisInputException
                || exception instanceof NoteRepository.StaleNote) {
            return exception.getMessage();
        }
        Log.w("Schulbuddy", "Analyse fehlgeschlagen: " + exception.getClass().getSimpleName());
        return "Die Analyse konnte nicht abgeschlossen werden.";
    }

    private static final class AnalysisInputException extends IOException {
        AnalysisInputException(String message) {
            super(message);
        }
    }
}
