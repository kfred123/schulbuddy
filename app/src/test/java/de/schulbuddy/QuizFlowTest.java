package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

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
}
