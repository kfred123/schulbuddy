package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GeminiClientTest {
    @Test
    public void analysisAcceptsGroundedMixedQuestionStructure() throws Exception {
        JSONObject analysis = GeminiClient.parseAnalysisResponse(validAnalysis().toString());

        List<QuizQuestion> questions = GeminiClient.parseQuizQuestions(analysis);
        assertEquals(3, questions.size());
        assertEquals(QuizQuestion.Type.MULTIPLE_CHOICE, questions.get(0).type);
        assertEquals(QuizQuestion.Type.FREE_TEXT, questions.get(1).type);
    }

    @Test
    public void analysisRejectsQuizWithoutBothQuestionTypes() throws Exception {
        JSONObject analysis = validAnalysis();
        JSONArray questions = analysis.getJSONArray("quizQuestions");
        questions.put(0, freeTextQuestion("Welche Antwort passt als Freitext?"));

        assertThrows(IOException.class,
                () -> GeminiClient.parseAnalysisResponse(analysis.toString()));
    }

    @Test
    public void analysisRejectsMultipleChoiceAnswerOutsideOptions() throws Exception {
        JSONObject analysis = validAnalysis();
        analysis.getJSONArray("quizQuestions").getJSONObject(0).put("answer", "Nicht vorhanden");

        assertThrows(IOException.class,
                () -> GeminiClient.parseAnalysisResponse(analysis.toString()));
    }

    @Test
    public void analysisCaptionPrefersCaptionAndFallsBackToSummary() throws Exception {
        JSONObject withCaption = GeminiClient.parseAnalysisResponse(
                validAnalysis().put("caption", "Brüche addieren").toString());
        assertEquals("Brüche addieren", GeminiClient.analysisCaption(withCaption));

        JSONObject withoutCaption = GeminiClient.parseAnalysisResponse(
                validAnalysis().put("summary", "Der Wasserkreislauf. Mehr Text.").toString());
        assertEquals("Der Wasserkreislauf", GeminiClient.analysisCaption(withoutCaption));
        assertTrue(GeminiClient.analysisPrompt("Mathe", "5").contains("caption"));
    }

    @Test
    public void analysisRejectsEmptyRequiredText() throws Exception {
        JSONObject analysis = validAnalysis().put("recognizedText", " ");

        assertThrows(IOException.class,
                () -> GeminiClient.parseAnalysisResponse(analysis.toString()));
    }

    @Test
    public void timeoutFailureIdentifiesPhaseDurationAndTimeoutLimits() {
        SocketTimeoutException cause = new SocketTimeoutException("timeout");

        IOException failure = GeminiClient.timeoutFailure(
                "auf die Antwort von Gemini warten", 120_012, 120_000, cause);

        assertTrue(failure.getMessage().contains("auf die Antwort von Gemini warten"));
        assertTrue(failure.getMessage().contains("120012 ms"));
        assertTrue(failure.getMessage().contains("Verbindungs-Timeout 20 s"));
        assertTrue(failure.getMessage().contains("Antwort-Timeout 120 s"));
        assertEquals(cause, failure.getCause());
    }

    @Test
    public void appDiagnosticsKeepTimeoutDetailsButOmitRawExceptionMessages() {
        AppDiagnostics diagnostics = new AppDiagnostics();
        SocketTimeoutException cause = new SocketTimeoutException("uncensored transport detail");
        cause.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("example.Transport", "readHeaders", "Transport.java", 22)
        });
        diagnostics.recordFailure("Gemini-Fotoanalyse", GeminiClient.timeoutFailure(
                "auf die Antwort von Gemini warten", 60_117, 60_000, cause));

        String logs = diagnostics.snapshot();
        assertTrue(logs.contains("Gemini-Fotoanalyse"));
        assertTrue(logs.contains("auf die Antwort von Gemini warten (60117 ms"));
        assertTrue(logs.contains("Antwort-Timeout 60 s"));
        assertTrue(logs.contains("SocketTimeoutException"));
        assertTrue(logs.contains("example.Transport.readHeaders(Transport.java:22)"));
        assertFalse(logs.contains("uncensored transport detail"));
    }

    @Test
    public void appDiagnosticsDiscardOldestEntryWhenFull() {
        AppDiagnostics diagnostics = new AppDiagnostics();
        diagnostics.recordFailure("Alter Fehler", new IOException());
        for (int i = 0; i < 10; i++) {
            diagnostics.recordFailure("Fotoanalyse " + i, new IOException());
        }

        String logs = diagnostics.snapshot();
        assertFalse(logs.contains("Alter Fehler"));
        assertTrue(logs.indexOf("Fotoanalyse 0") < logs.indexOf("Fotoanalyse 9"));
        assertTrue(logs.contains("Fotoanalyse 0"));
    }

    @Test
    public void appDiagnosticsShowAnalysisStartEvenWithoutFailure() {
        AppDiagnostics diagnostics = new AppDiagnostics();
        diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (gespeichertes Foto)");

        assertTrue(diagnostics.snapshot()
                .contains("Gemini-Fotoanalyse gestartet (gespeichertes Foto)"));
    }

    @Test
    public void exerciseGenerationUsesPromptAndValidatesStructuredQuestions() throws Exception {
        Note note = new Note("id", "Mathe", "5", 1L, "photo", "Lernstoff", "Kurz", "",
                java.util.Collections.emptyList(), java.util.Collections.emptyList(),
                Note.QUESTION_STATUS_NOT_RUN, "", java.util.Collections.emptyList());
        JSONObject request = GeminiClient.exerciseRequest(note, "Brüche üben");
        String prompt = request.getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text");
        assertTrue(prompt.contains("Brüche üben"));
        assertTrue(prompt.contains("Lernstoff"));
        assertEquals("application/json", request.getJSONObject("generationConfig")
                .getString("responseMimeType"));
        assertEquals(3, ExerciseGeneration.parse(validAnalysis().toString()).size());
        assertEquals(3, ExerciseGeneration.parse("```json\n" + validAnalysis() + "\n```").size());

        assertThrows(IOException.class, () -> ExerciseGeneration.parse("kein JSON"));
        assertThrows(IOException.class, () -> ExerciseGeneration.parse("{}"));
        JSONObject invalid = validAnalysis();
        invalid.getJSONArray("quizQuestions").getJSONObject(0).put("answer", "Fehlt");
        assertThrows(IOException.class,
                () -> ExerciseGeneration.parse(invalid.toString()));
    }

    @Test
    public void freeTextRequestContainsOnlyQuestionExpectedAnswerAndStudentAnswer()
            throws Exception {
        QuizQuestion question = new QuizQuestion(
                QuizQuestion.Type.FREE_TEXT,
                "Warum regnet es?",
                java.util.Collections.emptyList(),
                "Wasserdampf kondensiert.",
                "Kondensation bildet Regentropfen.");

        JSONObject data = GeminiClient.buildFreeTextAnswerData(question, "Weil Wasser abkühlt.");

        assertEquals(3, data.length());
        assertTrue(data.has("question"));
        assertTrue(data.has("expectedAnswer"));
        assertTrue(data.has("studentAnswer"));
        assertEquals("Weil Wasser abkühlt.", data.getString("studentAnswer"));
    }

    @Test
    public void freeTextEvaluationAcceptsPartialGrade() throws Exception {
        QuizSession.Evaluation evaluation = GeminiClient.parseFreeTextEvaluation(
                "{\"grade\":\"partial\",\"feedback\":\"Fast richtig.\"}");

        assertEquals(QuizSession.Grade.PARTIAL, evaluation.grade);
        assertEquals("Fast richtig.", evaluation.feedback);
    }

    @Test
    public void freeTextEvaluationRejectsUnknownGrade() {
        assertThrows(IOException.class, () -> GeminiClient.parseFreeTextEvaluation(
                "{\"grade\":\"maybe\",\"feedback\":\"Unklar.\"}"));
    }

    private static JSONObject validAnalysis() throws Exception {
        JSONArray questions = new JSONArray()
                .put(new JSONObject()
                        .put("type", "multiple_choice")
                        .put("prompt", "Welche Antwort passt?")
                        .put("options", new JSONArray().put("A").put("B"))
                        .put("answer", "A")
                        .put("explanation", "Der Text nennt A."))
                .put(freeTextQuestion("Nenne den Begriff."))
                .put(freeTextQuestion("Was wird beschrieben?"));
        return new JSONObject()
                .put("recognizedText", "Lernstoff")
                .put("summary", "Zusammenfassung")
                .put("keywords", "Begriff")
                .put("quizQuestions", questions);
    }

    private static JSONObject freeTextQuestion(String prompt) throws Exception {
        return new JSONObject()
                .put("type", "free_text")
                .put("prompt", prompt)
                .put("options", new JSONArray())
                .put("answer", "Der Begriff")
                .put("explanation", "Das steht im Lernstoff.");
    }
}
