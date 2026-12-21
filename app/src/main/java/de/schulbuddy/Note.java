package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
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

    interface SaveAction {
        void save() throws Exception;
    }

    void addExerciseAndSave(Exercise exercise, SaveAction save) throws Exception {
        exercises.add(exercise);
        try {
            save.save();
        } catch (Exception exception) {
            exercises.remove(exercise);
            throw exception;
        }
    }

    boolean replaceRecognizedTextAndSave(String text, SaveAction save) throws Exception {
        if (text.trim().isEmpty()) {
            throw new IllegalArgumentException("Auf dem Foto wurde kein Text erkannt.");
        }
        if (recognizedText.equals(text)) {
            return false;
        }
        String oldText = recognizedText;
        String oldSummary = summary;
        String oldKeywords = keywords;
        String oldStatus = questionExtractionStatus;
        String oldSource = questionExtractionSource;
        List<Question> oldQuestions = new ArrayList<>(questions);
        List<QuizQuestion> oldQuizQuestions = new ArrayList<>(quizQuestions);
        recognizedText = text;
        summary = "";
        keywords = "";
        questions.clear();
        quizQuestions.clear();
        questionExtractionStatus = QUESTION_STATUS_NOT_RUN;
        questionExtractionSource = "";
        try {
            save.save();
        } catch (Exception exception) {
            recognizedText = oldText;
            summary = oldSummary;
            keywords = oldKeywords;
            questionExtractionStatus = oldStatus;
            questionExtractionSource = oldSource;
            questions.addAll(oldQuestions);
            quizQuestions.addAll(oldQuizQuestions);
            throw exception;
        }
        return true;
    }

    JSONObject toJson() throws JSONException {
        JSONArray exerciseArray = new JSONArray();
        for (Exercise exercise : exercises) {
            exerciseArray.put(exercise.toJson());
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
                exercises.add(Exercise.fromJson(exerciseArray.getJSONObject(i)));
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
        final List<QuizQuestion> quizQuestions;

        Exercise(String prompt, String text, long createdAt) {
            this.prompt = prompt;
            this.text = text;
            this.createdAt = createdAt;
            this.quizQuestions = null;
        }

        Exercise(String prompt, List<QuizQuestion> quizQuestions, long createdAt) {
            if (quizQuestions == null || quizQuestions.size() < 3 || quizQuestions.size() > 5) {
                throw new IllegalArgumentException("Ungültige Anzahl an Übungsfragen.");
            }
            EnumSet<QuizQuestion.Type> types = EnumSet.noneOf(QuizQuestion.Type.class);
            for (QuizQuestion question : quizQuestions) {
                if (question == null) {
                    throw new IllegalArgumentException("Ungültige Übungsfrage.");
                }
                types.add(question.type);
            }
            if (types.size() != QuizQuestion.Type.values().length) {
                throw new IllegalArgumentException("Übungsaufgaben benötigen beide Fragetypen.");
            }
            this.prompt = prompt;
            this.text = null;
            this.createdAt = createdAt;
            this.quizQuestions = Collections.unmodifiableList(new ArrayList<>(quizQuestions));
        }

        boolean isInteractive() {
            return quizQuestions != null;
        }

        JSONObject toJson() throws JSONException {
            JSONObject json = new JSONObject().put("prompt", prompt).put("createdAt", createdAt);
            if (isInteractive()) {
                JSONArray questions = new JSONArray();
                for (QuizQuestion question : quizQuestions) {
                    questions.put(question.toJson());
                }
                json.put("quizQuestions", questions);
            } else {
                json.put("text", text);
            }
            return json;
        }

        static Exercise fromJson(JSONObject json) throws JSONException {
            String prompt = json.getString("prompt");
            long createdAt = json.getLong("createdAt");
            if (!json.has("quizQuestions")) {
                return new Exercise(prompt, json.getString("text"), createdAt);
            }
            JSONArray array = json.getJSONArray("quizQuestions");
            List<QuizQuestion> questions = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                questions.add(QuizQuestion.fromJson(array.getJSONObject(i)));
            }
            try {
                return new Exercise(prompt, questions, createdAt);
            } catch (IllegalArgumentException exception) {
                throw new JSONException(exception.getMessage());
            }
        }
    }
}
