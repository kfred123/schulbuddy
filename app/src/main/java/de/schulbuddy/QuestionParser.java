package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class QuestionParser {
    private static final int MAX_QUESTIONS = 40;

    private QuestionParser() {
    }

    static List<Note.Question> parse(String json, String recognizedText)
            throws JSONException {
        JSONObject response = new JSONObject(json);
        JSONArray questions = response.getJSONArray("questions");
        if (questions.length() > MAX_QUESTIONS) {
            throw new JSONException("Zu viele Fragen in der Antwort.");
        }
        NormalizedText source = normalizeWithOffsets(recognizedText);
        List<LocatedQuestion> matches = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int invalidCount = 0;
        for (int i = 0; i < questions.length(); i++) {
            Object value = questions.get(i);
            if (!(value instanceof String)) {
                invalidCount++;
                continue;
            }
            String text = ((String) value).trim();
            String normalizedQuestion = normalize(text);
            if (normalizedQuestion.isEmpty() || !seen.add(normalizedQuestion)) {
                invalidCount++;
                continue;
            }
            int start = source.text.indexOf(normalizedQuestion);
            if (start < 0) {
                invalidCount++;
                continue;
            }
            int sourceStart = source.offsets.get(start);
            int sourceEnd = source.offsets.get(start + normalizedQuestion.length() - 1) + 1;
            String sourceText = recognizedText.substring(sourceStart, sourceEnd).trim();
            matches.add(new LocatedQuestion(
                    new Note.Question(sourceText, sourceText), start));
        }
        if (questions.length() > 0 && matches.isEmpty()) {
            throw new JSONException(invalidCount == questions.length()
                    ? "Keine ausgegebene Frage ist im erkannten Text belegt."
                    : "Die Antwort enthält keine gültige Frage.");
        }
        Collections.sort(matches, new Comparator<LocatedQuestion>() {
            @Override
            public int compare(LocatedQuestion left, LocatedQuestion right) {
                return Integer.compare(left.position, right.position);
            }
        });
        List<Note.Question> result = new ArrayList<>();
        for (LocatedQuestion match : matches) {
            result.add(match.question);
        }
        return result;
    }

    private static NormalizedText normalizeWithOffsets(String value) {
        StringBuilder normalized = new StringBuilder();
        List<Integer> offsets = new ArrayList<>();
        boolean pendingSpace = false;
        int pendingSpaceOffset = -1;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (Character.isWhitespace(character)) {
                if (normalized.length() > 0) {
                    if (!pendingSpace) {
                        pendingSpaceOffset = i;
                    }
                    pendingSpace = true;
                }
            } else {
                if (pendingSpace) {
                    normalized.append(' ');
                    offsets.add(pendingSpaceOffset);
                    pendingSpace = false;
                }
                normalized.append(character);
                offsets.add(i);
            }
        }
        return new NormalizedText(normalized.toString(), offsets);
    }

    private static String normalize(String value) {
        return normalizeWithOffsets(value).text;
    }

    private static final class NormalizedText {
        final String text;
        final List<Integer> offsets;

        NormalizedText(String text, List<Integer> offsets) {
            this.text = text;
            this.offsets = offsets;
        }
    }

    private static final class LocatedQuestion {
        final Note.Question question;
        final int position;

        LocatedQuestion(Note.Question question, int position) {
            this.question = question;
            this.position = position;
        }
    }
}
