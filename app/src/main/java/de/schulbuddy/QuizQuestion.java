package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class QuizQuestion {
    enum Type {
        MULTIPLE_CHOICE("multiple_choice"),
        FREE_TEXT("free_text");

        final String value;

        Type(String value) {
            this.value = value;
        }

        static Type fromValue(String value) throws JSONException {
            for (Type type : values()) {
                if (type.value.equals(value)) {
                    return type;
                }
            }
            throw new JSONException("Unbekannter Quiz-Fragetyp.");
        }
    }

    final Type type;
    final String prompt;
    final List<String> options;
    final String answer;
    final String explanation;

    QuizQuestion(Type type, String prompt, List<String> options, String answer,
                 String explanation) {
        if (type == null || prompt == null || prompt.trim().isEmpty()
                || answer == null || answer.trim().isEmpty()
                || explanation == null || explanation.trim().isEmpty()
                || options == null) {
            throw new IllegalArgumentException("Quizfrage enthält ein leeres Pflichtfeld.");
        }
        List<String> copiedOptions = new ArrayList<>(options);
        Set<String> normalizedOptions = new HashSet<>();
        for (int i = 0; i < copiedOptions.size(); i++) {
            String option = copiedOptions.get(i);
            if (option == null || option.trim().isEmpty()) {
                throw new IllegalArgumentException("Antwortoption darf nicht leer sein.");
            }
            String normalizedOption = option.trim();
            if (!normalizedOptions.add(normalizedOption.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Antwortoptionen müssen eindeutig sein.");
            }
            copiedOptions.set(i, normalizedOption);
        }
        String normalizedAnswer = answer.trim();
        if (type == Type.MULTIPLE_CHOICE
                && (copiedOptions.size() < 2 || !copiedOptions.contains(normalizedAnswer))) {
            throw new IllegalArgumentException("Multiple-Choice-Frage hat ungültige Optionen.");
        }
        if (type == Type.FREE_TEXT && !copiedOptions.isEmpty()) {
            throw new IllegalArgumentException("Freitextfrage darf keine Auswahloptionen haben.");
        }
        this.type = type;
        this.prompt = prompt.trim();
        this.options = Collections.unmodifiableList(copiedOptions);
        this.answer = normalizedAnswer;
        this.explanation = explanation.trim();
    }

    JSONObject toJson() throws JSONException {
        JSONArray optionArray = new JSONArray();
        for (String option : options) {
            optionArray.put(option);
        }
        return new JSONObject()
                .put("type", type.value)
                .put("prompt", prompt)
                .put("options", optionArray)
                .put("answer", answer)
                .put("explanation", explanation);
    }

    static QuizQuestion fromJson(JSONObject json) throws JSONException {
        JSONArray optionArray = json.getJSONArray("options");
        List<String> options = new ArrayList<>();
        for (int i = 0; i < optionArray.length(); i++) {
            options.add(optionArray.getString(i));
        }
        try {
            return new QuizQuestion(
                    Type.fromValue(json.getString("type")),
                    json.getString("prompt"),
                    options,
                    json.getString("answer"),
                    json.getString("explanation"));
        } catch (IllegalArgumentException exception) {
            throw new JSONException(exception.getMessage());
        }
    }
}
