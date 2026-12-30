package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Note {
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s");
    static final String QUESTION_STATUS_NOT_RUN = "not_run";
    static final String QUESTION_STATUS_COMPLETE = "complete";
    static final String QUESTION_STATUS_UNAVAILABLE = "unavailable";
    static final String QUESTION_STATUS_ERROR = "error";

    final String id;
    final String subject;
    final String grade;
    static final int MAX_CAPTION_LENGTH = 60;

    final long createdAt;
    final List<String> imageFiles;
    String recognizedText;
    String summary;
    String keywords;
    final List<Exercise> exercises;
    final List<Question> questions;
    String questionExtractionStatus;
    String questionExtractionSource;
    final List<QuizQuestion> quizQuestions;
    String caption;
    boolean captionEdited;
    String completedAnalysisId = "";

    Note(String id, String subject, String grade, long createdAt, String imageFile,
         String recognizedText, String summary, String keywords, List<Exercise> exercises,
         List<Question> questions, String questionExtractionStatus,
         String questionExtractionSource, List<QuizQuestion> quizQuestions) {
        this(id, subject, grade, createdAt, Collections.singletonList(imageFile), recognizedText,
                summary, keywords, exercises, questions, questionExtractionStatus,
                questionExtractionSource, quizQuestions,
                defaultCaption(subject, createdAt, summary), false);
    }

    Note(String id, String subject, String grade, long createdAt, List<String> imageFiles,
         String recognizedText, String summary, String keywords, List<Exercise> exercises,
         List<Question> questions, String questionExtractionStatus,
         String questionExtractionSource, List<QuizQuestion> quizQuestions,
         String caption, boolean captionEdited) {
        if (imageFiles == null || imageFiles.isEmpty()) {
            throw new IllegalArgumentException("Ein Hefteintrag benötigt mindestens ein Foto.");
        }
        this.id = id;
        this.subject = subject;
        this.grade = grade;
        this.createdAt = createdAt;
        this.imageFiles = new ArrayList<>(imageFiles);
        this.recognizedText = recognizedText;
        this.summary = summary;
        this.keywords = keywords;
        this.exercises = exercises;
        this.questions = questions;
        this.questionExtractionStatus = questionExtractionStatus;
        this.questionExtractionSource = questionExtractionSource;
        this.quizQuestions = quizQuestions;
        this.caption = caption;
        this.captionEdited = captionEdited;
    }

    boolean hasCompletedQuestionExtraction() {
        return QUESTION_STATUS_COMPLETE.equals(questionExtractionStatus);
    }

    static String shortenCaption(String text) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        Matcher sentenceEnd = SENTENCE_END.matcher(normalized);
        if (sentenceEnd.find()) {
            normalized = normalized.substring(0, sentenceEnd.start()).trim();
        }
        while (normalized.endsWith(".") || normalized.endsWith(":")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }
        if (normalized.length() <= MAX_CAPTION_LENGTH) {
            return normalized;
        }
        int cut = normalized.lastIndexOf(' ', MAX_CAPTION_LENGTH - 1);
        if (cut <= 0) {
            cut = MAX_CAPTION_LENGTH - 1;
        }
        return normalized.substring(0, cut).trim() + "…";
    }

    static String defaultCaption(String subject, long createdAt, String summary) {
        String shortened = shortenCaption(summary);
        if (!shortened.isEmpty()) {
            return shortened;
        }
        return fallbackCaption(subject, createdAt);
    }

    static String fallbackCaption(String subject, long createdAt) {
        return subject + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.GERMANY)
                .format(new Date(createdAt));
    }

    interface SaveAction {
        void save() throws Exception;
    }

    void renameAndSave(String newCaption, SaveAction save) throws Exception {
        String trimmed = newCaption == null ? "" : newCaption.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Die Bezeichnung darf nicht leer sein.");
        }
        String oldCaption = caption;
        boolean oldEdited = captionEdited;
        caption = trimmed;
        captionEdited = true;
        try {
            save.save();
        } catch (Exception exception) {
            caption = oldCaption;
            captionEdited = oldEdited;
            throw exception;
        }
    }

    boolean applySuggestedCaptionAndSave(String suggestion, SaveAction save) throws Exception {
        if (captionEdited) {
            return false;
        }
        String shortened = shortenCaption(suggestion);
        if (shortened.isEmpty() || shortened.equals(caption)) {
            return false;
        }
        String oldCaption = caption;
        caption = shortened;
        try {
            save.save();
        } catch (Exception exception) {
            caption = oldCaption;
            throw exception;
        }
        return true;
    }

    void appendPhotoAndSave(String imageFile, String text, SaveAction save) throws Exception {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Auf dem Foto wurde kein Text erkannt.");
        }
        String oldText = recognizedText;
        String oldStatus = questionExtractionStatus;
        String oldSource = questionExtractionSource;
        List<Question> oldQuestions = new ArrayList<>(questions);
        imageFiles.add(imageFile);
        recognizedText = recognizedText.trim().isEmpty() ? text.trim()
                : recognizedText + "\n\n" + text.trim();
        questions.clear();
        questionExtractionStatus = QUESTION_STATUS_NOT_RUN;
        questionExtractionSource = "";
        try {
            save.save();
        } catch (Exception exception) {
            imageFiles.remove(imageFiles.size() - 1);
            recognizedText = oldText;
            questionExtractionStatus = oldStatus;
            questionExtractionSource = oldSource;
            questions.addAll(oldQuestions);
            throw exception;
        }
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
        JSONArray imageArray = new JSONArray();
        for (String imageFile : imageFiles) {
            imageArray.put(imageFile);
        }
        return new JSONObject()
                .put("id", id)
                .put("subject", subject)
                .put("grade", grade)
                .put("createdAt", createdAt)
                .put("imageFile", imageFiles.get(0))
                .put("imageFiles", imageArray)
                .put("recognizedText", recognizedText)
                .put("summary", summary)
                .put("keywords", keywords)
                .put("exercises", exerciseArray)
                .put("questions", questionArray)
                .put("questionExtractionStatus", questionExtractionStatus)
                .put("questionExtractionSource", questionExtractionSource)
                .put("quizQuestions", quizArray)
                .put("caption", caption)
                .put("captionEdited", captionEdited)
                .put("completedAnalysisId", completedAnalysisId);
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
        List<String> imageFiles = new ArrayList<>();
        JSONArray imageArray = json.optJSONArray("imageFiles");
        if (imageArray != null) {
            for (int i = 0; i < imageArray.length(); i++) {
                imageFiles.add(imageArray.getString(i));
            }
        } else if (json.has("imageFiles")) {
            throw new JSONException("Fotoliste ist ungültig.");
        } else {
            imageFiles.add(json.getString("imageFile"));
        }
        if (imageFiles.isEmpty()) {
            throw new JSONException("Ein Hefteintrag benötigt mindestens ein Foto.");
        }
        String subject = json.getString("subject");
        long createdAt = json.getLong("createdAt");
        String summary = json.getString("summary");
        String caption = json.optString("caption", "").trim();
        boolean captionEdited = !caption.isEmpty() && json.optBoolean("captionEdited", false);
        if (caption.isEmpty()) {
            caption = defaultCaption(subject, createdAt, summary);
        }
        Note note = new Note(
                json.getString("id"),
                subject,
                json.getString("grade"),
                createdAt,
                imageFiles,
                json.getString("recognizedText"),
                summary,
                json.getString("keywords"),
                exercises,
                questions,
                questionStatus,
                json.optString("questionExtractionSource", ""),
                quizQuestions,
                caption,
                captionEdited);
        note.completedAnalysisId = json.optString("completedAnalysisId");
        return note;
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
            if (quizQuestions == null
                    || quizQuestions.size() < ExerciseGeneration.Settings.MIN_QUESTIONS
                    || quizQuestions.size() > ExerciseGeneration.Settings.MAX_QUESTIONS) {
                throw new IllegalArgumentException("Ungültige Anzahl an Übungsfragen.");
            }
            boolean hasMultipleChoice = false;
            for (QuizQuestion question : quizQuestions) {
                if (question == null) {
                    throw new IllegalArgumentException("Ungültige Übungsfrage.");
                }
                hasMultipleChoice |= question.type == QuizQuestion.Type.MULTIPLE_CHOICE;
            }
            if (!hasMultipleChoice) {
                throw new IllegalArgumentException("Übungsaufgaben benötigen Multiple-Choice-Fragen.");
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
