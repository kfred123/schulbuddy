package de.schulbuddy;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NoteTest {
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
    }
}
