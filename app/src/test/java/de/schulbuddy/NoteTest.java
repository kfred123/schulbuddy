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
        QuizQuestion choice = new QuizQuestion(QuizQuestion.Type.MULTIPLE_CHOICE, "Frage?",
                Arrays.asList("Ja", "Nein"), "Ja", "Erklärung");
        Note.Exercise added = new Note.Exercise(new ExerciseGeneration.Settings(3, 2).label(),
                Arrays.asList(choice, choice, choice), 3L);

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

    @Test
    public void legacyNoteGetsSinglePhotoListAndCaptionFromSummary() throws Exception {
        JSONObject legacyNote = new JSONObject()
                .put("id", "id").put("subject", "Mathe").put("grade", "5")
                .put("createdAt", 1L).put("imageFile", "image.enc")
                .put("recognizedText", "Text")
                .put("summary", "Brüche werden addiert. Danach wird gekürzt.")
                .put("keywords", "");

        Note restored = Note.fromJson(legacyNote);

        assertEquals(Collections.singletonList("image.enc"), restored.imageFiles);
        assertEquals("Brüche werden addiert", restored.caption);
        assertFalse(restored.captionEdited);
    }

    @Test
    public void legacyNoteWithoutSummaryUsesSubjectAndDateCaption() throws Exception {
        JSONObject legacyNote = new JSONObject()
                .put("id", "id").put("subject", "Mathe").put("grade", "5")
                .put("createdAt", 1L).put("imageFile", "image.enc")
                .put("recognizedText", "Text").put("summary", "").put("keywords", "");

        Note restored = Note.fromJson(legacyNote);

        assertEquals(Note.fallbackCaption("Mathe", 1L), restored.caption);
        assertTrue(restored.caption.startsWith("Mathe · "));
    }

    @Test
    public void multiplePhotosAndEditedCaptionSurviveRoundTrip() throws Exception {
        Note note = new Note("id", "Mathe", "5", 1L, Arrays.asList("a.enc", "b.enc"),
                "Text", "", "", new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_NOT_RUN, "", new ArrayList<>(), "Brüche", true);

        JSONObject json = note.toJson();
        Note restored = Note.fromJson(json);

        assertEquals("a.enc", json.getString("imageFile"));
        assertEquals(Arrays.asList("a.enc", "b.enc"), restored.imageFiles);
        assertEquals("Brüche", restored.caption);
        assertTrue(restored.captionEdited);
    }

    @Test
    public void shortenCaptionLimitsLengthAtWordBoundary() {
        assertEquals("Kurz", Note.shortenCaption("  Kurz.  "));
        assertEquals("Warum regnet es?", Note.shortenCaption("Warum regnet es? Weil..."));
        assertEquals("Zeile eins Zeile zwei", Note.shortenCaption("Zeile eins\nZeile  zwei"));
        assertEquals("", Note.shortenCaption("   "));
        assertEquals("", Note.shortenCaption(null));
        String shortened = Note.shortenCaption(
                "Dies ist eine sehr lange Zusammenfassung ohne Punkt die deutlich mehr als "
                        + "sechzig Zeichen umfasst");
        assertTrue(shortened.length() <= Note.MAX_CAPTION_LENGTH);
        assertTrue(shortened.endsWith("…"));
        assertFalse(shortened.contains(" …"));
    }

    @Test
    public void captionEditsAndSuggestionsRespectManualCaption() throws Exception {
        Note note = new Note("id", "Mathe", "5", 1L, "a.enc", "Text", "", "",
                new ArrayList<>(), new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                new ArrayList<>());
        String fallback = note.caption;

        assertThrows(IOException.class, () -> note.applySuggestedCaptionAndSave("Brüche",
                () -> { throw new IOException("Speichern fehlgeschlagen"); }));
        assertEquals(fallback, note.caption);
        assertTrue(note.applySuggestedCaptionAndSave("Brüche", () -> { }));
        assertEquals("Brüche", note.caption);

        assertThrows(IllegalArgumentException.class, () -> note.renameAndSave("  ", () -> { }));
        assertThrows(IOException.class, () -> note.renameAndSave("Eigene",
                () -> { throw new IOException("Speichern fehlgeschlagen"); }));
        assertEquals("Brüche", note.caption);
        assertFalse(note.captionEdited);

        note.renameAndSave(" Eigene ", () -> { });
        assertEquals("Eigene", note.caption);
        assertTrue(note.captionEdited);
        assertFalse(note.applySuggestedCaptionAndSave("KI-Vorschlag", () -> {
            throw new AssertionError("Manual caption must not be overwritten");
        }));
        assertEquals("Eigene", note.caption);
    }

    @Test
    public void appendPhotoKeepsAnalysisAndRollsBackOnSaveFailure() throws Exception {
        Note note = new Note("id", "Mathe", "5", 1L, "a.enc", "Seite eins", "Zusammenfassung",
                "Stichwort", new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_COMPLETE, "local", new ArrayList<>());
        note.questions.add(new Note.Question("Seite eins", "Seite eins"));
        note.quizQuestions.add(new QuizQuestion(QuizQuestion.Type.FREE_TEXT, "Frage?",
                Collections.emptyList(), "Antwort", "Erklärung"));

        assertThrows(IllegalArgumentException.class,
                () -> note.appendPhotoAndSave("b.enc", " ", () -> { }));
        assertThrows(IOException.class, () -> note.appendPhotoAndSave("b.enc", "Seite zwei",
                () -> { throw new IOException("Speichern fehlgeschlagen"); }));
        assertEquals(Collections.singletonList("a.enc"), note.imageFiles);
        assertEquals("Seite eins", note.recognizedText);
        assertEquals(1, note.questions.size());
        assertEquals(Note.QUESTION_STATUS_COMPLETE, note.questionExtractionStatus);

        note.appendPhotoAndSave("b.enc", " Seite zwei ", () -> { });

        assertEquals(Arrays.asList("a.enc", "b.enc"), note.imageFiles);
        assertEquals("Seite eins\n\nSeite zwei", note.recognizedText);
        assertTrue(note.questions.isEmpty());
        assertEquals(Note.QUESTION_STATUS_NOT_RUN, note.questionExtractionStatus);
        assertEquals("Zusammenfassung", note.summary);
        assertEquals("Stichwort", note.keywords);
        assertEquals(1, note.quizQuestions.size());
    }
}
