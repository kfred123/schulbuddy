package de.schulbuddy;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class QuizSessionTest {
    @Test
    public void multipleChoiceAnswersAreGradedLocallyAndAdvanceInOrder() {
        QuizSession session = new QuizSession(Arrays.asList(
                multipleChoiceQuestion(),
                freeTextQuestion()));

        QuizSession.AnswerResult first = session.answerMultipleChoice("Berlin");

        assertEquals(QuizSession.Grade.CORRECT, first.grade);
        assertEquals(1, session.currentQuestionNumber());
        assertTrue(session.hasAnsweredCurrentQuestion());
        assertEquals(1, session.correctCount());

        session.advance();
        assertEquals(2, session.currentQuestionNumber());
        assertEquals(QuizQuestion.Type.FREE_TEXT, session.currentQuestion().type);
        assertFalse(session.isComplete());
    }

    @Test
    public void incorrectMultipleChoiceAnswerIncludesCorrection() {
        QuizSession session = new QuizSession(Collections.singletonList(multipleChoiceQuestion()));

        QuizSession.AnswerResult result = session.answerMultipleChoice("Paris");

        assertEquals(QuizSession.Grade.INCORRECT, result.grade);
        assertTrue(result.feedback.contains("Berlin"));
        assertEquals(0, session.correctCount());
    }

    @Test
    public void multipleChoiceQuestionRejectsDuplicateNormalizedOptions() {
        assertThrows(IllegalArgumentException.class, () -> new QuizQuestion(
                QuizQuestion.Type.MULTIPLE_CHOICE,
                "Welche Stadt ist die Hauptstadt?",
                Arrays.asList("Berlin", " Berlin "),
                "Berlin",
                "Berlin ist die Hauptstadt."));
    }

    @Test
    public void freeTextGraderIsNotCalledBeforeConsent() throws Exception {
        QuizSession session = new QuizSession(Arrays.asList(
                freeTextQuestion(),
                freeTextQuestion()));
        AtomicInteger callCount = new AtomicInteger();
        QuizQuestion[] receivedQuestion = new QuizQuestion[1];
        String[] receivedResponse = new String[1];
        QuizSession.FreeTextGrader grader = (question, response) -> {
            callCount.incrementAndGet();
            receivedQuestion[0] = question;
            receivedResponse[0] = response;
            return new QuizSession.Evaluation(QuizSession.Grade.CORRECT, "Richtig.");
        };

        assertThrows(IllegalStateException.class,
                () -> session.answerFreeText("Antwort", grader));
        assertEquals(0, callCount.get());

        session.grantFreeTextConsent();
        QuizSession.AnswerResult result = session.answerFreeText("Antwort", grader);

        assertEquals(1, callCount.get());
        assertEquals(QuizSession.Grade.CORRECT, result.grade);
        assertEquals("Nenne die Hauptstadt.", receivedQuestion[0].prompt);
        assertEquals("Berlin", receivedQuestion[0].answer);
        assertEquals("Antwort", receivedResponse[0]);
        assertEquals(1, session.correctCount());

        session.advance();
        session.answerFreeText("Noch eine Antwort", grader);
        assertEquals(2, callCount.get());
    }

    @Test
    public void failedFreeTextGradeCanBeRetriedWithoutLosingQuestion() throws Exception {
        QuizSession session = new QuizSession(Collections.singletonList(freeTextQuestion()));
        AtomicInteger callCount = new AtomicInteger();
        session.grantFreeTextConsent();

        assertThrows(java.io.IOException.class, () -> session.answerFreeText("Antwort",
                (question, response) -> {
                    callCount.incrementAndGet();
                    throw new java.io.IOException("Gemini nicht erreichbar.");
                }));
        assertFalse(session.hasAnsweredCurrentQuestion());
        assertEquals(1, session.currentQuestionNumber());

        QuizSession.AnswerResult result = session.answerFreeText("Antwort",
                (question, response) -> {
                    callCount.incrementAndGet();
                    return new QuizSession.Evaluation(QuizSession.Grade.PARTIAL, "Teilweise.");
                });
        assertEquals(2, callCount.get());
        assertEquals(QuizSession.Grade.PARTIAL, result.grade);
    }

    private static QuizQuestion multipleChoiceQuestion() {
        return new QuizQuestion(
                QuizQuestion.Type.MULTIPLE_CHOICE,
                "Was ist die Hauptstadt von Deutschland?",
                Arrays.asList("Berlin", "Paris"),
                "Berlin",
                "Berlin ist die Hauptstadt von Deutschland.");
    }

    private static QuizQuestion freeTextQuestion() {
        return new QuizQuestion(
                QuizQuestion.Type.FREE_TEXT,
                "Nenne die Hauptstadt.",
                Collections.emptyList(),
                "Berlin",
                "Berlin ist die Hauptstadt.");
    }
}
