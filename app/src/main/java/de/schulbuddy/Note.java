package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Note {
    static final String QUESTION_STATUS_NOT_RUN = "not_run";
    static final String QUESTION_STATUS_COMPLETE = "complete";
    static final String QUESTION_STATUS_UNAVAILABLE = "unavailable";
    static final String QUESTION_STATUS_ERROR = "error";

    final String id;
    final String subject;
    final String grade;
    final long createdAt;
    final String imageFile;
    String recognizedText;
    String summary;
    String keywords;
    final List<Exercise> exercises;
    final List<Question> questions;
    String questionExtractionStatus;
    String questionExtractionSource;
    final List<QuizQuestion> quizQuestions;

    Note(String id, String subject, String grade, long createdAt, String imageFile,
         String recognizedText, String summary, String keywords, List<Exercise> exercises,
         List<Question> questions, String questionExtractionStatus,
         String questionExtractionSource, List<QuizQuestion> quizQuestions) {
        this.id = id;
        this.subject = subject;
        this.grade = grade;
        this.createdAt = createdAt;
        this.imageFile = imageFile;
        this.recognizedText = recognizedText;
        this.summary = summary;
        this.keywords = keywords;
        this.exercises = exercises;
        this.questions = questions;
        this.questionExtractionStatus = questionExtractionStatus;
        this.questionExtractionSource = questionExtractionSource;
        this.quizQuestions = quizQuestions;
    }

    boolean hasCompletedQuestionExtraction() {
        return QUESTION_STATUS_COMPLETE.equals(questionExtractionStatus);
    }

    void updateRecognizedText(String text) {
        if (!recognizedText.equals(text)) {
            recognizedText = text;
            questions.clear();
            quizQuestions.clear();
            questionExtractionStatus = QUESTION_STATUS_NOT_RUN;
            questionExtractionSource = "";
        }
    }

    JSONObject toJson() throws JSONException {
        JSONArray exerciseArray = new JSONArray();
        for (Exercise exercise : exercises) {
            exerciseArray.put(new JSONObject()
                    .put("prompt", exercise.prompt)
                    .put("text", exercise.text)
                    .put("createdAt", exercise.createdAt));
        }
        JSONArray questionArray = new JSONArray();
        for (Question question : questions) {
            questionArray.put(new JSONObject()
                    .put("text", question.text)
                    .put("sourceText", question.sourceText));
        }
        JSONArray quizArray = new JSONArray();
        for (QuizQuestion question : quizQuestions) {
            quizArray.put(question.toJson());
        }
        return new JSONObject()
                .put("id", id)
                .put("subject", subject)
                .put("grade", grade)
                .put("createdAt", createdAt)
                .put("imageFile", imageFile)
                .put("recognizedText", recognizedText)
                .put("summary", summary)
                .put("keywords", keywords)
                .put("exercises", exerciseArray)
                .put("questions", questionArray)
                .put("questionExtractionStatus", questionExtractionStatus)
                .put("questionExtractionSource", questionExtractionSource)
                .put("quizQuestions", quizArray);
    }

    static Note fromJson(JSONObject json) throws JSONException {
        JSONArray exerciseArray = json.optJSONArray("exercises");
        List<Exercise> exercises = new ArrayList<>();
        if (exerciseArray != null) {
            for (int i = 0; i < exerciseArray.length(); i++) {
                JSONObject exercise = exerciseArray.getJSONObject(i);
                exercises.add(new Exercise(
                        exercise.getString("prompt"),
                        exercise.getString("text"),
                        exercise.getLong("createdAt")));
            }
        }
        JSONArray questionArray = json.optJSONArray("questions");
        List<Question> questions = new ArrayList<>();
        if (questionArray != null) {
            for (int i = 0; i < questionArray.length(); i++) {
                JSONObject question = questionArray.getJSONObject(i);
                questions.add(new Question(
                        question.getString("text"),
                        question.getString("sourceText")));
            }
        }
        String questionStatus = json.optString(
                "questionExtractionStatus", QUESTION_STATUS_NOT_RUN);
        if (!QUESTION_STATUS_NOT_RUN.equals(questionStatus)
                && !QUESTION_STATUS_COMPLETE.equals(questionStatus)
                && !QUESTION_STATUS_UNAVAILABLE.equals(questionStatus)
                && !QUESTION_STATUS_ERROR.equals(questionStatus)) {
            throw new JSONException("Unbekannter Fragenextraktionsstatus.");
        }
        if (questionArray == null && json.has("questions")) {
            throw new JSONException("Extrahierte Fragen sind ungültig.");
        }
        JSONArray quizArray = json.optJSONArray("quizQuestions");
        List<QuizQuestion> quizQuestions = new ArrayList<>();
        if (quizArray != null) {
            for (int i = 0; i < quizArray.length(); i++) {
                quizQuestions.add(QuizQuestion.fromJson(quizArray.getJSONObject(i)));
            }
        } else if (json.has("quizQuestions")) {
            throw new JSONException("Quizdaten sind ungültig.");
        }
        return new Note(
                json.getString("id"),
                json.getString("subject"),
                json.getString("grade"),
                json.getLong("createdAt"),
                json.getString("imageFile"),
                json.getString("recognizedText"),
                json.getString("summary"),
                json.getString("keywords"),
                exercises,
                questions,
                questionStatus,
                json.optString("questionExtractionSource", ""),
                quizQuestions);
    }

    static final class Question {
        final String text;
        final String sourceText;

        Question(String text, String sourceText) {
            this.text = text;
            this.sourceText = sourceText;
        }
    }

    static final class Exercise {
        final String prompt;
        final String text;
        final long createdAt;

        Exercise(String prompt, String text, long createdAt) {
            this.prompt = prompt;
            this.text = text;
            this.createdAt = createdAt;
        }
    }
}
