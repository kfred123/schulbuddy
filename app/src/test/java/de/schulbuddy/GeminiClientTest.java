package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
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
        JSONObject analysis = validAnalysis().put("quizQuestions", exerciseQuestions(3, 2));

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
    public void exerciseGenerationAcceptsExactMultipleChoiceCountsAtBothLimits() throws Exception {
        for (int[] counts : new int[][]{{1, 2}, {30, 8}}) {
            JSONObject response = new JSONObject()
                    .put("quizQuestions", exerciseQuestions(counts[0], counts[1]));
            List<QuizQuestion> questions = ExerciseGeneration.parse(
                    "```json\n" + response + "\n```",
                    new ExerciseGeneration.Settings(counts[0], counts[1]));
            assertEquals(counts[0], questions.size());
            for (QuizQuestion question : questions) {
                assertEquals(QuizQuestion.Type.MULTIPLE_CHOICE, question.type);
                assertEquals(counts[1], question.options.size());
            }
        }
    }

    @Test
    public void exerciseSettingsRejectCountsOutsideTheDialogLimits() {
        assertThrows(IllegalArgumentException.class, () -> new ExerciseGeneration.Settings(0, 4));
        assertThrows(IllegalArgumentException.class, () -> new ExerciseGeneration.Settings(31, 4));
        assertThrows(IllegalArgumentException.class, () -> new ExerciseGeneration.Settings(3, 1));
        assertThrows(IllegalArgumentException.class, () -> new ExerciseGeneration.Settings(3, 9));
    }

    @Test
    public void localExerciseGenerationCombinesBatchesAndPersistsTheOptionCountInEveryRequest()
            throws Exception {
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(11, 8);
        List<String> prompts = new ArrayList<>();

        List<QuizQuestion> questions = ExerciseGeneration.generateLocally(exerciseNote(), settings,
                prompt -> {
                    prompts.add(prompt);
                    return new JSONObject().put("quizQuestions",
                            exerciseQuestions(prompts.size() == 3 ? 1 : 5, 8)).toString();
                });

        assertEquals(11, questions.size());
        assertEquals(3, prompts.size());
        assertTrue(prompts.get(0).contains("genau 5 altersgerechte Multiple-Choice-Fragen"));
        assertTrue(prompts.get(1).contains("genau 5 altersgerechte Multiple-Choice-Fragen"));
        assertTrue(prompts.get(2).contains("genau 1 altersgerechte Multiple-Choice-Frage "));
        assertTrue(prompts.get(1).contains(questions.get(0).prompt));
        for (String prompt : prompts) {
            assertTrue(prompt.contains("genau 8 eindeutigen Antwortoptionen je Frage"));
            assertTrue(prompt.contains("Erkannter Lernstoff"));
        }
    }

    @Test
    public void localExerciseGenerationFailsTheWholeRunWhenALaterBatchIsInvalid() {
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(11, 8);
        List<String> prompts = new ArrayList<>();

        assertThrows(IOException.class, () -> ExerciseGeneration.generateLocally(
                exerciseNote(), settings, prompt -> {
                    prompts.add(prompt);
                    return new JSONObject().put("quizQuestions",
                            exerciseQuestions(5, prompts.size() == 1 ? 8 : 7)).toString();
                }));

        assertEquals(2, prompts.size());
    }

    @Test
    public void exerciseGenerationRejectsInvalidCountsAndQuestions() throws Exception {
        ExerciseGeneration.Settings settings = new ExerciseGeneration.Settings(4, 3);
        assertThrows(IOException.class, () -> ExerciseGeneration.parse("kein JSON", settings));
        assertThrows(IOException.class, () -> ExerciseGeneration.parse("{}", settings));
        assertInvalidExercises(exerciseQuestions(3, 3), settings);
        assertInvalidExercises(exerciseQuestions(5, 3), settings);
        assertInvalidExercises(exerciseQuestions(4, 2), settings);
        assertInvalidExercises(exerciseQuestions(4, 4), settings);
        assertInvalidExercises(exerciseQuestions(4, 3).put(2, freeTextQuestion("Warum?")), settings);

        JSONArray invalid = exerciseQuestions(4, 3);
        invalid.getJSONObject(2).put("answer", "Fehlt");
        assertInvalidExercises(invalid, settings);
        invalid.getJSONObject(2).put("answer", "A").getJSONArray("options").put(1, " a ");
        assertInvalidExercises(invalid, settings);
        invalid.getJSONObject(2).getJSONArray("options").put(1, 42);
        assertInvalidExercises(invalid, settings);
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

    private static void assertInvalidExercises(JSONArray questions, ExerciseGeneration.Settings settings)
            throws Exception {
        String response = new JSONObject().put("quizQuestions", questions).toString();
        assertThrows(IOException.class, () -> ExerciseGeneration.parse(response, settings));
    }

    private static JSONArray exerciseQuestions(int questionCount, int optionCount) throws Exception {
        JSONArray questions = new JSONArray();
        for (int i = 0; i < questionCount; i++) {
            JSONArray options = new JSONArray();
            for (int j = 0; j < optionCount; j++) {
                options.put(String.valueOf((char) ('A' + j)));
            }
            questions.put(new JSONObject()
                    .put("type", "multiple_choice")
                    .put("prompt", "Welche Antwort passt zu Frage " + (i + 1) + "?")
                    .put("options", options)
                    .put("answer", "A")
                    .put("explanation", "Der Text nennt A."));
        }
        return questions;
    }

    private static Note exerciseNote() {
        return new Note("id", "Mathe", "5", 1L, "photo", "Erkannter Lernstoff", "", "",
                new ArrayList<>(), new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                new ArrayList<>());
    }

    private static JSONObject validAnalysis() throws Exception {
        JSONArray questions = exerciseQuestions(1, 2)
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
