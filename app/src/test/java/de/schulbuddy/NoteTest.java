package de.schulbuddy;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.assertEquals;

public final class NoteTest {
    @Test
    public void olderNotesLoadWithoutGeneratedMetadataOrQuestionResults() throws Exception {
        Note note = Note.fromJson(new JSONObject()
                .put("id", "old-note")
                .put("subject", "Biologie")
                .put("grade", "7")
                .put("createdAt", 1L)
                .put("imageFile", "photo.enc")
                .put("recognizedText", "Warum regnet es?")
                .put("summary", "")
                .put("keywords", "")
                .put("exercises", new ArrayList<>()));

        assertEquals(Note.QUESTION_STATUS_NOT_RUN, note.questionExtractionStatus);
        assertEquals(0, note.questions.size());
        assertEquals(0, note.exercises.size());
    }

    @Test
    public void questionResultsAndStatusRoundTrip() throws Exception {
        Note note = new Note("id", "Biologie", "7", 1L, "photo.enc",
                "Warum regnet es?", "", "", new ArrayList<>(),
                new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "");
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
                Note.QUESTION_STATUS_COMPLETE, "cloud");
        note.questions.add(new Note.Question(question, question));

        note.updateRecognizedText(question);

        assertEquals(Note.QUESTION_STATUS_COMPLETE, note.questionExtractionStatus);
        assertEquals("cloud", note.questionExtractionSource);
        assertEquals(question, note.questions.get(0).sourceText);

        note.updateRecognizedText("Wie entsteht Schnee?");

        assertEquals("Wie entsteht Schnee?", note.recognizedText);
        assertEquals(Note.QUESTION_STATUS_NOT_RUN, note.questionExtractionStatus);
        assertEquals("", note.questionExtractionSource);
        assertEquals(0, note.questions.size());
    }
}
