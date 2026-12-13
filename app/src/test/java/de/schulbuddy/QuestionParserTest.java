package de.schulbuddy;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public final class QuestionParserTest {
    @Test
    public void preservesSourceAndOrdersQuestionsByDocumentPosition() throws Exception {
        String text = "Beschreibe den Wasserkreislauf.\n\nWarum regnet es?";

        List<Note.Question> questions = QuestionParser.parse(
                "{\"questions\":[\"Warum regnet es?\","
                        + "\"Beschreibe den Wasserkreislauf.\"]}",
                text);

        assertEquals(2, questions.size());
        assertEquals("Beschreibe den Wasserkreislauf.", questions.get(0).text);
        assertEquals(questions.get(0).text, questions.get(0).sourceText);
        assertEquals("Warum regnet es?", questions.get(1).text);
    }

    @Test
    public void acceptsWhitespaceDifferencesButReturnsExactSource() throws Exception {
        String text = "Nenne drei\nBeispiele für Energie.";

        List<Note.Question> questions = QuestionParser.parse(
                "{\"questions\":[\"Nenne drei Beispiele für Energie.\"]}",
                text);

        assertEquals(1, questions.size());
        assertEquals(text, questions.get(0).sourceText);
    }

    @Test
    public void rejectsUnverifiableModelOutput() {
        assertThrows(JSONException.class, () -> QuestionParser.parse(
                "{\"questions\":[\"Was ist die Antwort auf 42?\"]}",
                "Erkläre die Photosynthese."));
    }

    @Test
    public void keepsValidQuestionsAndDropsUnverifiableOnes() throws Exception {
        List<Note.Question> questions = QuestionParser.parse(
                "{\"questions\":[\"Erfundene Frage?\",\"Warum regnet es?\"]}",
                "Warum regnet es?");

        assertEquals(1, questions.size());
        assertEquals("Warum regnet es?", questions.get(0).text);
    }

    @Test
    public void acceptsAValidEmptyResult() throws Exception {
        assertEquals(0, QuestionParser.parse(
                "{\"questions\":[]}", "Nur eine Aussage.").size());
    }
}
