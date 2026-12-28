package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

public class QuizFlowTest {
    @Test
    public void analyzedQuizSurvivesPersistenceAndCanBeCompleted() throws Exception {
        JSONObject analysis = new JSONObject()
                .put("recognizedText", "Berlin ist die Hauptstadt Deutschlands.")
                .put("summary", "Deutschland und seine Hauptstadt.")
                .put("keywords", "Berlin, Deutschland")
                .put("quizQuestions", new JSONArray()
                        .put(new JSONObject()
                                .put("type", "multiple_choice")
                                .put("prompt", "Welche Stadt ist die Hauptstadt?")
                                .put("options", new JSONArray().put("Berlin").put("Paris"))
                                .put("answer", "Berlin")
                                .put("explanation", "Berlin ist die Hauptstadt Deutschlands."))
                        .put(new JSONObject()
                                .put("type", "free_text")
                                .put("prompt", "Welches Land hat Berlin als Hauptstadt?")
                                .put("options", new JSONArray())
                                .put("answer", "Deutschland")
                                .put("explanation", "Berlin ist die Hauptstadt Deutschlands."))
                        .put(new JSONObject()
                                .put("type", "free_text")
                                .put("prompt", "Nenne die Hauptstadt.")
                                .put("options", new JSONArray())
                                .put("answer", "Berlin")
                                .put("explanation", "Berlin ist die Hauptstadt Deutschlands.")));

        JSONObject validated = GeminiClient.parseAnalysisResponse(analysis.toString());
        Note note = new Note("id", "Erdkunde", "5", 1L, "image.enc",
                validated.getString("recognizedText"),
                validated.getString("summary"),
                validated.getString("keywords"),
                new ArrayList<>(Collections.singletonList(
                        new Note.Exercise("Eigene Aufgaben", "Zusatzaufgabe", 2L))),
                new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                GeminiClient.parseQuizQuestions(validated));
        Note storedNote = Note.fromJson(note.toJson());
        QuizSession session = new QuizSession(storedNote.quizQuestions);
        session.grantFreeTextConsent();

        assertEquals(QuizSession.Grade.CORRECT,
                session.answerMultipleChoice("Berlin").grade);
        session.advance();
        assertEquals(QuizSession.Grade.PARTIAL,
                session.answerFreeText("Deutschland", (question, response) ->
                        new QuizSession.Evaluation(QuizSession.Grade.PARTIAL,
                                "Fast richtig.")).grade);
        session.advance();
        assertEquals(QuizSession.Grade.INCORRECT,
                session.answerFreeText("München", (question, response) ->
                        new QuizSession.Evaluation(QuizSession.Grade.INCORRECT,
                                "Die Hauptstadt ist Berlin.")).grade);
        session.advance();

        assertTrue(session.isComplete());
        assertEquals(1, session.correctCount());
        assertEquals(1, session.partialCount());
        assertEquals(1, storedNote.exercises.size());
        assertEquals("Zusatzaufgabe", storedNote.exercises.get(0).text);
    }

    @Test
    public void invalidAnalysisCannotProduceQuizDataForNoteCreation() {
        assertThrows(IOException.class,
                () -> GeminiClient.parseAnalysisResponse("{}"));
    }

    @Test
    public void generatedMultipleChoiceGroupCanBeSavedAndCompletedWithoutConsent() throws Exception {
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(30, 8);
        JSONArray items = new JSONArray();
        for (int i = 1; i <= settings.questionCount; i++) {
            items.put(new JSONObject()
                    .put("type", "multiple_choice")
                    .put("prompt", "Frage " + i)
                    .put("options", new JSONArray(Arrays.asList(
                            "Ja", "Nein", "A", "B", "C", "D", "E", "F")))
                    .put("answer", "Ja")
                    .put("explanation", "Erklärung"));
        }
        JSONObject response = new JSONObject().put("quizQuestions", items);
        Note note = new Note("id", "Mathe", "5", 1L, "photo", "Text", "", "",
                new ArrayList<>(), Collections.emptyList(), Note.QUESTION_STATUS_NOT_RUN, "",
                Collections.emptyList());
        Note.Exercise group = new Note.Exercise(settings.label(),
                ExerciseGeneration.parse(response.toString(), settings), 2L);
        note.addExerciseAndSave(group, () -> { });

        Note.Exercise stored = Note.fromJson(note.toJson()).exercises.get(0);
        assertEquals("30 Fragen · 8 Optionen je Frage", stored.prompt);
        QuizSession session = new QuizSession(stored.quizQuestions);
        assertFalse(session.hasFreeTextQuestions());
        for (int i = 0; i < 30; i++) {
            assertEquals(8, session.currentQuestion().options.size());
            assertEquals(QuizSession.Grade.CORRECT, session.answerMultipleChoice("Ja").grade);
            session.advance();
        }
        assertTrue(session.isComplete());
    }

    @Test
    public void savedExerciseRunsAreIndependentOfAnalysisQuizAndRetryFailures() throws Exception {
        QuizQuestion choice = new QuizQuestion(QuizQuestion.Type.MULTIPLE_CHOICE, "Frage?",
                Arrays.asList("Ja", "Nein"), "Ja", "Erklärung");
        QuizQuestion free = new QuizQuestion(QuizQuestion.Type.FREE_TEXT, "Warum?",
                Collections.emptyList(), "Darum", "Erklärung");
        Note note = new Note("id", "Mathe", "5", 1L, "photo", "Text", "", "",
                new ArrayList<>(Collections.singletonList(new Note.Exercise("Wunsch",
                        Arrays.asList(choice, free, choice), 2L))),
                new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                new ArrayList<>(Collections.singletonList(free)));
        Note restored = Note.fromJson(note.toJson());
        QuizSession exercise = new QuizSession(restored.exercises.get(0).quizQuestions);
        QuizSession analysis = new QuizSession(restored.quizQuestions);

        assertTrue(exercise.hasFreeTextQuestions());
        assertThrows(IllegalArgumentException.class, () -> exercise.answerMultipleChoice(""));
        assertEquals(QuizSession.Grade.INCORRECT, exercise.answerMultipleChoice("Nein").grade);
        exercise.advance();
        assertThrows(IllegalStateException.class, () -> exercise.answerFreeText("Antwort",
                (question, response) -> { throw new AssertionError("Keine Zustimmung"); }));
        exercise.grantFreeTextConsent();
        assertThrows(IllegalArgumentException.class, () -> exercise.answerFreeText(" ",
                (question, response) -> { throw new AssertionError("Leere Antwort"); }));
        assertThrows(IOException.class, () -> exercise.answerFreeText("Antwort",
                (question, response) -> { throw new IOException("Fehler"); }));
        assertFalse(exercise.hasAnsweredCurrentQuestion());
        assertEquals(QuizSession.Grade.PARTIAL, exercise.answerFreeText("Antwort",
                (question, response) ->
                        new QuizSession.Evaluation(QuizSession.Grade.PARTIAL, "Hinweis")).grade);
        exercise.advance();
        assertEquals(QuizSession.Grade.CORRECT, exercise.answerMultipleChoice("Ja").grade);
        exercise.advance();
        assertTrue(exercise.isComplete());
        assertEquals(1, analysis.currentQuestionNumber());
        assertFalse(analysis.hasAnsweredCurrentQuestion());
        assertEquals(1, new QuizSession(restored.exercises.get(0).quizQuestions)
                .currentQuestionNumber());
    }
}
