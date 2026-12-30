package de.schulbuddy;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class NoteRepositoryTest {
    @Test
    public void completedResultPreservesManualCaptionAndRejectsChangedOrDeletedTarget()
            throws Exception {
        NoteRepository repository = new NoteRepository(new MemoryStorage());
        Note initial = repository.add(note(), null);
        NoteRepository.Revision input = new NoteRepository.Revision(initial);
        repository.update(initial.id, null, null, note -> {
            note.caption = "Eigener Titel";
            note.captionEdited = true;
        });
        repository.update(initial.id, input, "completed", note -> {
            note.applySuggestedCaptionAndSave("KI-Titel", () -> {});
            note.recognizedText = "Neue Fassung";
        });
        assertEquals("Eigener Titel", repository.snapshot().get(0).caption);
        assertEquals("completed", repository.completedResults().get(initial.id));
        assertThrows(IllegalStateException.class, () -> repository.update(initial.id, input,
                "stale", note -> note.recognizedText = "Veraltete Fassung"));
        assertEquals("Neue Fassung", repository.snapshot().get(0).recognizedText);
        repository.remove(initial.id);
        assertThrows(IllegalStateException.class, () -> repository.update(initial.id, input,
                "stale", note -> note.recognizedText = "Veraltete Fassung"));
        assertTrue(repository.snapshot().isEmpty());
    }

    @Test
    public void failedCommitDoesNotPublishResultOrCompletionMarker() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        NoteRepository repository = new NoteRepository(storage);
        Note initial = repository.add(note(), "previous");
        storage.rejectWrites = true;
        assertThrows(IOException.class, () -> repository.update(initial.id,
                new NoteRepository.Revision(initial), "failed",
                note -> note.recognizedText = "Darf nicht gespeichert werden"));
        assertEquals("Ursprünglicher Text", repository.snapshot().get(0).recognizedText);
        assertEquals("previous", new NoteRepository(storage).completedResults().get(initial.id));
    }

    @Test
    public void exerciseResultCreatesOneGroupOnlyAfterValidation() throws Exception {
        MemoryStorage storage = new MemoryStorage();
        NoteRepository repository = new NoteRepository(storage);
        Note note = repository.add(note(), null);
        NoteRepository.Revision revision = new NoteRepository.Revision(note);
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(1, 2);
        QuizQuestion question = new QuizQuestion(QuizQuestion.Type.MULTIPLE_CHOICE, "Was entsteht?",
                Arrays.asList("Wolken", "Sand"), "Wolken", "Wasser verdunstet.");
        assertThrows(IOException.class, () -> WorksheetAnalyses.commitExercises(repository,
                "failed", note, revision, settings, Collections.emptyList()));
        assertTrue(repository.snapshot().get(0).exercises.isEmpty());
        WorksheetAnalyses.commitExercises(repository, "valid", note, revision, settings,
                Collections.singletonList(question));
        WorksheetAnalyses.commitExercises(repository, "valid", note, revision, settings,
                Collections.singletonList(question));
        Note saved = new NoteRepository(storage).load().get(0);
        assertEquals(1, saved.exercises.size());
        assertEquals("valid", saved.completedAnalysisId);
    }

    private static Note note() {
        return new Note("note", "Deutsch", "5", 1, "photo.enc", "Ursprünglicher Text", "", "",
                new ArrayList<>(), new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                new ArrayList<>());
    }

    private static final class MemoryStorage implements NoteRepository.Storage {
        private byte[] content;
        private boolean rejectWrites;

        @Override
        public boolean exists() {
            return content != null;
        }

        @Override
        public byte[] read() {
            return content;
        }

        @Override
        public void write(byte[] plaintext) throws IOException {
            if (rejectWrites) {
                throw new IOException("Speicherung fehlgeschlagen");
            }
            content = plaintext;
        }
    }
}
