package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public final class GeminiClientRequestTest {
    @Test
    public void cloudExercisesSendOnlyTheSameInputsAsTheLocalPrompt() throws Exception {
        Note note = new Note("notiz-id", "Geschichte", "8", 1L, "geheim.jpg",
                "Erkannter Lernstoff", "Nicht übertragene Zusammenfassung", "Schlagwörter",
                new ArrayList<>(), new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                new ArrayList<>());
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(30, 8);
        JSONObject request = GeminiClient.exerciseRequest(note, settings);
        JSONArray contents = request.getJSONArray("contents");
        JSONArray parts = contents.getJSONObject(0).getJSONArray("parts");

        assertEquals(1, contents.length());
        assertEquals(1, parts.length());
        String prompt = parts.getJSONObject(0).getString("text");
        assertEquals(ExerciseGeneration.prompt(note, settings), prompt);
        assertTrue(prompt.contains(note.subject));
        assertTrue(prompt.contains("Klasse " + note.grade));
        assertTrue(prompt.contains(note.recognizedText));
        assertTrue(prompt.contains("genau 30 altersgerechte Multiple-Choice-Fragen"));
        assertTrue(prompt.contains("genau 8 eindeutigen Antwortoptionen je Frage"));
        assertFalse(prompt.contains("Aufgabenwunsch"));
        assertFalse(prompt.contains("free_text"));
        assertEquals("application/json", request.getJSONObject("generationConfig")
                .getString("responseMimeType"));
        assertTrue(request.getJSONObject("generationConfig").getInt("maxOutputTokens") > 4096);
        assertFalse(prompt.contains(note.summary));
        assertFalse(prompt.contains(note.keywords));
        assertFalse(prompt.contains(note.imageFiles.get(0)));
        assertFalse(prompt.contains(note.id));
        assertFalse(parts.getJSONObject(0).has("inlineData"));
    }

    @Test
    public void photoRereadRequestsOnlyTranscriptionAndRequiresNonBlankText() throws Exception {
        JSONObject request = GeminiClient.photoTextRequest("dGVzdA==", "Geschichte", "8");
        JSONArray parts = request.getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts");
        assertEquals(2, parts.length());
        String prompt = parts.getJSONObject(0).getString("text");
        assertTrue(prompt.contains("Geschichte in Klasse 8"));
        assertTrue(prompt.contains("recognizedText"));
        assertFalse(prompt.contains("quizQuestions"));
        assertEquals("dGVzdA==", parts.getJSONObject(1).getJSONObject("inlineData")
                .getString("data"));
        assertEquals("Gelesener Text",
                GeminiClient.parsePhotoTextResponse("{\"recognizedText\":\" Gelesener Text \"}"));
        assertThrows(IOException.class, () -> GeminiClient.parsePhotoTextResponse("{}"));
        assertThrows(IOException.class,
                () -> GeminiClient.parsePhotoTextResponse("{\"recognizedText\":\" \"}"));
        assertThrows(IOException.class,
                () -> GeminiClient.parsePhotoTextResponse("{\"recognizedText\":42}"));
    }
}
