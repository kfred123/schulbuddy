package de.schulbuddy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class QuizSession {
    enum Grade {
        CORRECT("correct"),
        PARTIAL("partial"),
        INCORRECT("incorrect");

        final String value;

        Grade(String value) {
            this.value = value;
        }

        static Grade fromValue(String value) throws IOException {
            for (Grade grade : values()) {
                if (grade.value.equals(value)) {
                    return grade;
                }
            }
            throw new IOException("Gemini hat keine gültige Antwortbewertung zurückgegeben.");
        }
    }

    interface FreeTextGrader {
        Evaluation grade(QuizQuestion question, String response) throws IOException;
    }

    static final class Evaluation {
        final Grade grade;
        final String feedback;

        Evaluation(Grade grade, String feedback) {
            if (grade == null || feedback == null || feedback.trim().isEmpty()) {
                throw new IllegalArgumentException("Bewertung enthält kein gültiges Feedback.");
            }
            this.grade = grade;
            this.feedback = feedback.trim();
        }
    }

    static final class AnswerResult {
        final QuizQuestion question;
        final String response;
        final Grade grade;
        final String feedback;

        AnswerResult(QuizQuestion question, String response, Grade grade, String feedback) {
            this.question = question;
            this.response = response;
            this.grade = grade;
            this.feedback = feedback;
        }
    }

    private final List<QuizQuestion> questions;
    private final List<AnswerResult> results = new ArrayList<>();
    private int currentIndex;
    private boolean freeTextConsentGranted;

    QuizSession(List<QuizQuestion> questions) {
        if (questions == null || questions.isEmpty()) {
            throw new IllegalArgumentException("Das Quiz enthält keine Fragen.");
        }
        this.questions = Collections.unmodifiableList(new ArrayList<>(questions));
    }

    QuizQuestion currentQuestion() {
        if (isComplete()) {
            throw new IllegalStateException("Das Quiz ist bereits abgeschlossen.");
        }
        return questions.get(currentIndex);
    }

    int currentQuestionNumber() {
        return currentIndex + 1;
    }

    int questionCount() {
        return questions.size();
    }

    boolean hasFreeTextQuestions() {
        for (QuizQuestion question : questions) {
            if (question.type == QuizQuestion.Type.FREE_TEXT) {
                return true;
            }
        }
        return false;
    }

    boolean isComplete() {
        return currentIndex >= questions.size();
    }

    boolean hasNextQuestion() {
        return currentIndex + 1 < questions.size();
    }

    boolean hasAnsweredCurrentQuestion() {
        return results.size() > currentIndex;
    }

    void grantFreeTextConsent() {
        freeTextConsentGranted = true;
    }

    AnswerResult answerMultipleChoice(String response) {
        QuizQuestion question = currentQuestion();
        if (question.type != QuizQuestion.Type.MULTIPLE_CHOICE) {
            throw new IllegalStateException("Die aktuelle Frage ist keine Multiple-Choice-Frage.");
        }
        if (response == null || !question.options.contains(response)) {
            throw new IllegalArgumentException("Bitte wähle eine gültige Antwortoption aus.");
        }
        boolean correct = question.answer.equals(response);
        String feedback = correct
                ? question.explanation
                : "Die richtige Antwort lautet: " + question.answer + ". "
                        + question.explanation;
        return recordAnswer(question, response,
                correct ? Grade.CORRECT : Grade.INCORRECT, feedback);
    }

    AnswerResult answerFreeText(String response, FreeTextGrader grader) throws IOException {
        if (!freeTextConsentGranted) {
            throw new IllegalStateException("Für die Freitextbewertung fehlt die Zustimmung.");
        }
        QuizQuestion question = currentQuestion();
        if (question.type != QuizQuestion.Type.FREE_TEXT) {
            throw new IllegalStateException("Die aktuelle Frage ist keine Freitextfrage.");
        }
        if (response == null || response.trim().isEmpty()) {
            throw new IllegalArgumentException("Bitte gib eine Antwort ein.");
        }
        if (grader == null) {
            throw new IllegalArgumentException("Für die Freitextbewertung fehlt Gemini.");
        }
        String normalizedResponse = response.trim();
        Evaluation evaluation = grader.grade(question, normalizedResponse);
        if (evaluation == null) {
            throw new IOException("Gemini hat keine gültige Antwortbewertung zurückgegeben.");
        }
        return recordAnswer(question, normalizedResponse, evaluation.grade, evaluation.feedback);
    }

    void advance() {
        if (!hasAnsweredCurrentQuestion()) {
            throw new IllegalStateException("Die aktuelle Quizfrage wurde noch nicht beantwortet.");
        }
        currentIndex++;
    }

    List<AnswerResult> results() {
        return Collections.unmodifiableList(results);
    }

    int correctCount() {
        int count = 0;
        for (AnswerResult result : results) {
            if (result.grade == Grade.CORRECT) {
                count++;
            }
        }
        return count;
    }

    int partialCount() {
        int count = 0;
        for (AnswerResult result : results) {
            if (result.grade == Grade.PARTIAL) {
                count++;
            }
        }
        return count;
    }

    private AnswerResult recordAnswer(QuizQuestion question, String response, Grade grade,
                                      String feedback) {
        if (hasAnsweredCurrentQuestion()) {
            throw new IllegalStateException("Die aktuelle Quizfrage wurde bereits beantwortet.");
        }
        AnswerResult result = new AnswerResult(question, response, grade, feedback);
        results.add(result);
        return result;
    }
}
