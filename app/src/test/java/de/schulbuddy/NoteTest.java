package de.schulbuddy;

import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

public class NoteTest {
    @Test
    public void exerciseFormatsSurviveRoundTripTogether() throws Exception {
        QuizQuestion choice = new QuizQuestion(QuizQuestion.Type.MULTIPLE_CHOICE, "Frage?",
                Arrays.asList("Ja", "Nein"), "Ja", "Erklärung");
        QuizQuestion free = new QuizQuestion(QuizQuestion.Type.FREE_TEXT, "Warum?",
                Collections.emptyList(), "Darum", "Erklärung");
        Note note = new Note("id", "Mathe", "5", 1L, "image.enc", "Text", "", "",
                Arrays.asList(new Note.Exercise("Alt", "Alter langer Text", 2L),
                        new Note.Exercise("Neu", Arrays.asList(choice, free, choice), 3L)),
                Collections.emptyList(), Note.QUESTION_STATUS_NOT_RUN, "",
                Collections.emptyList());

        Note restored = Note.fromJson(note.toJson());

        assertFalse(restored.exercises.get(0).isInteractive());
        assertEquals("Alter langer Text", restored.exercises.get(0).text);
        assertTrue(restored.exercises.get(1).isInteractive());
        assertEquals("Neu", restored.exercises.get(1).prompt);
        assertEquals(3L, restored.exercises.get(1).createdAt);
        assertEquals("Darum", restored.exercises.get(1).quizQuestions.get(1).answer);
    }

    @Test
    public void invalidStructuredExerciseDoesNotFallBackToLegacyText() throws Exception {
        JSONObject exercise = new JSONObject().put("prompt", "Test").put("createdAt", 1L)
                .put("text", "Alter Text").put("quizQuestions", new JSONArray());
        assertThrows(JSONException.class, () -> Note.Exercise.fromJson(exercise));
        exercise.put("quizQuestions", "ungültig");
        assertThrows(JSONException.class, () -> Note.Exercise.fromJson(exercise));
    }

    @Test
    public void failedExerciseSaveLeavesPreviousRunsUntouched() throws Exception {
        Note.Exercise old = new Note.Exercise("Alt", "Text", 2L);
        Note note = new Note("id", "Mathe", "5", 1L, "image.enc", "Text", "", "",
                new ArrayList<>(Collections.singletonList(old)), Collections.emptyList(),
                Note.QUESTION_STATUS_NOT_RUN, "", Collections.emptyList());
        Note.Exercise added = new Note.Exercise("Neu", "Text", 3L);

        assertThrows(IOException.class, () -> note.addExerciseAndSave(added, () -> {
            throw new IOException("Speichern fehlgeschlagen");
        }));
        assertEquals(Collections.singletonList(old), note.exercises);

        note.addExerciseAndSave(added, () -> { });
        assertEquals(Arrays.asList(old, added), note.exercises);
    }

    @Test
    public void quizQuestionsSurviveSerializationRoundTrip() throws Exception {
        QuizQuestion question = new QuizQuestion(
                QuizQuestion.Type.MULTIPLE_CHOICE,
                "Welche Antwort ist richtig?",
                Arrays.asList("Richtig", "Falsch"),
                "Richtig",
                "Der Lernstoff erklärt dies.");
        Note note = new Note("id", "Mathe", "5", 1L, "image.enc",
                "Text", "Zusammenfassung", "Stichwort", Collections.emptyList(),
                Collections.emptyList(), Note.QUESTION_STATUS_NOT_RUN, "",
                Collections.singletonList(question));

        Note restored = Note.fromJson(note.toJson());

        assertEquals(1, restored.quizQuestions.size());
        assertEquals(question.type, restored.quizQuestions.get(0).type);
        assertEquals(question.prompt, restored.quizQuestions.get(0).prompt);
        assertEquals(question.options, restored.quizQuestions.get(0).options);
        assertEquals(question.answer, restored.quizQuestions.get(0).answer);
        assertEquals(question.explanation, restored.quizQuestions.get(0).explanation);
    }

    @Test
    public void legacyNoteWithoutQuizQuestionsLoadsWithEmptyQuiz() throws Exception {
        JSONObject legacyNote = new JSONObject()
                .put("id", "id")
                .put("subject", "Mathe")
                .put("grade", "5")
                .put("createdAt", 1L)
                .put("imageFile", "image.enc")
                .put("recognizedText", "Text")
                .put("summary", "Zusammenfassung")
                .put("keywords", "Stichwort");

        Note restored = Note.fromJson(legacyNote);

        assertTrue(restored.quizQuestions.isEmpty());
        assertTrue(restored.questions.isEmpty());
        assertEquals(Note.QUESTION_STATUS_NOT_RUN, restored.questionExtractionStatus);
    }

    @Test
    public void questionResultsAndStatusRoundTrip() throws Exception {
        Note note = new Note("id", "Biologie", "7", 1L, "photo.enc",
                "Warum regnet es?", "", "", new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_NOT_RUN, "", new ArrayList<>());
        note.questions.add(new Note.Question("Warum regnet es?", "Warum regnet es?"));
        note.questionExtractionStatus = Note.QUESTION_STATUS_COMPLETE;
        note.questionExtractionSource = "local";

        Note restored = Note.fromJson(note.toJson());

        assertEquals(Note.QUESTION_STATUS_COMPLETE, restored.questionExtractionStatus);
        assertEquals("local", restored.questionExtractionSource);
        assertEquals("Warum regnet es?", restored.questions.get(0).sourceText);
    }

    @Test
    public void photoRereadInvalidatesAnalysisOnlyAfterChangedTextIsSaved() throws Exception {
        String question = "Warum regnet es?";
        Note note = new Note("id", "Biologie", "7", 1L, "photo.enc",
                question, "Zusammenfassung", "Stichwort", new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_COMPLETE, "cloud", new ArrayList<>());
        Note.Exercise previous = new Note.Exercise("Wunsch", "Bisherige Übung", 2L);
        note.exercises.add(previous);
        note.questions.add(new Note.Question(question, question));
        note.quizQuestions.add(new QuizQuestion(
                QuizQuestion.Type.FREE_TEXT, question, Collections.emptyList(), "Antwort",
                "Diese Antwort steht im Lernstoff."));

        assertFalse(note.replaceRecognizedTextAndSave(question, () -> {
            throw new AssertionError("Unchanged text should not be saved");
        }));
        assertThrows(IllegalArgumentException.class,
                () -> note.replaceRecognizedTextAndSave("  ", () -> { }));
        assertThrows(IOException.class,
                () -> note.replaceRecognizedTextAndSave("Wie entsteht Schnee?", () -> {
                    throw new IOException("Speichern fehlgeschlagen");
                }));

        assertEquals(question, note.recognizedText);
        assertEquals("Zusammenfassung", note.summary);
        assertEquals("Stichwort", note.keywords);
        assertEquals(Note.QUESTION_STATUS_COMPLETE, note.questionExtractionStatus);
        assertEquals("cloud", note.questionExtractionSource);
        assertEquals(question, note.questions.get(0).sourceText);
        assertEquals(1, note.quizQuestions.size());

        assertTrue(note.replaceRecognizedTextAndSave("Wie entsteht Schnee?", () -> {
            Note saved = Note.fromJson(note.toJson());
            assertEquals("Wie entsteht Schnee?", saved.recognizedText);
            assertEquals(1, saved.exercises.size());
        }));

        assertEquals("Wie entsteht Schnee?", note.recognizedText);
        assertEquals(Note.QUESTION_STATUS_NOT_RUN, note.questionExtractionStatus);
        assertEquals("", note.questionExtractionSource);
        assertEquals(0, note.questions.size());
        assertEquals(0, note.quizQuestions.size());
        assertEquals("", note.summary);
        assertEquals("", note.keywords);
        assertEquals(Collections.singletonList(previous), note.exercises);
    }
}
