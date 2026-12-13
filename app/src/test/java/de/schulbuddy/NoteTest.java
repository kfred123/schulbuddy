package de.schulbuddy;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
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
    public void photoAnalysisOnlyDiscardsQuestionsWhenTheirSourceChanges() {
        String question = "Warum regnet es?";
        Note note = new Note("id", "Biologie", "7", 1L, "photo.enc",
                question, "", "", new ArrayList<>(), new ArrayList<>(),
                Note.QUESTION_STATUS_COMPLETE, "cloud", new ArrayList<>());
        note.questions.add(new Note.Question(question, question));
        note.quizQuestions.add(new QuizQuestion(
                QuizQuestion.Type.FREE_TEXT, question, Collections.emptyList(), "Antwort",
                "Diese Antwort steht im Lernstoff."));

        note.updateRecognizedText(question);

        assertEquals(Note.QUESTION_STATUS_COMPLETE, note.questionExtractionStatus);
        assertEquals("cloud", note.questionExtractionSource);
        assertEquals(question, note.questions.get(0).sourceText);

        note.updateRecognizedText("Wie entsteht Schnee?");

        assertEquals("Wie entsteht Schnee?", note.recognizedText);
        assertEquals(Note.QUESTION_STATUS_NOT_RUN, note.questionExtractionStatus);
        assertEquals("", note.questionExtractionSource);
        assertEquals(0, note.questions.size());
        assertEquals(0, note.quizQuestions.size());
    }
}
