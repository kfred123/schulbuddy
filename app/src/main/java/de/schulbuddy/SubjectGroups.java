package de.schulbuddy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SubjectGroups {
    static final class Group {
        final String key;
        String displayName;
        long oldest = Long.MAX_VALUE;
        final List<Note> notes = new ArrayList<>();

        Group(String key, String displayName) {
            this.key = key;
            this.displayName = displayName;
        }
    }

    private SubjectGroups() { }

    static String keyOf(String subject) {
        return subject.trim().toLowerCase(Locale.GERMANY);
    }

    // Der Anzeigename stammt vom ältesten Eintrag; die Reihenfolge der Einträge bleibt erhalten.
    static List<Group> group(List<Note> notes) {
        Map<String, Group> groups = new LinkedHashMap<>();
        for (Note note : notes) {
            String key = keyOf(note.subject);
            Group group = groups.get(key);
            if (group == null) {
                group = new Group(key, note.subject.trim());
                groups.put(key, group);
            }
            group.notes.add(note);
            if (note.createdAt < group.oldest) {
                group.oldest = note.createdAt;
                group.displayName = note.subject.trim();
            }
        }
        List<Group> result = new ArrayList<>(groups.values());
        Collections.sort(result, (a, b) -> a.displayName.compareToIgnoreCase(b.displayName));
        return result;
    }

    static List<String> subjectNames(List<Note> notes) {
        List<String> names = new ArrayList<>();
        for (Group group : group(notes)) {
            names.add(group.displayName);
        }
        return names;
    }

    static String canonicalSubject(List<Note> notes, String input) {
        String key = keyOf(input);
        for (Group group : group(notes)) {
            if (group.key.equals(key)) {
                return group.displayName;
            }
        }
        return input.trim();
    }
}
