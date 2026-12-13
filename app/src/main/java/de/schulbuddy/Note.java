package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Note {
    final String id;
    final String subject;
    final String grade;
    final long createdAt;
    final String imageFile;
    final String recognizedText;
    final String summary;
    final String keywords;
    final List<Exercise> exercises;
    final List<QuizQuestion> quizQuestions;

    Note(String id, String subject, String grade, long createdAt, String imageFile,
         String recognizedText, String summary, String keywords, List<Exercise> exercises,
         List<QuizQuestion> quizQuestions) {
        this.id = id;
        this.subject = subject;
        this.grade = grade;
        this.createdAt = createdAt;
        this.imageFile = imageFile;
        this.recognizedText = recognizedText;
        this.summary = summary;
        this.keywords = keywords;
        this.exercises = exercises;
        this.quizQuestions = quizQuestions;
    }

    JSONObject toJson() throws JSONException {
        JSONArray exerciseArray = new JSONArray();
        for (Exercise exercise : exercises) {
            exerciseArray.put(new JSONObject()
                    .put("prompt", exercise.prompt)
                    .put("text", exercise.text)
                    .put("createdAt", exercise.createdAt));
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
                quizQuestions);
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
