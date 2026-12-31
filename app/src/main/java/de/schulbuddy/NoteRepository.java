package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class NoteRepository {
    interface Change {
        void apply(Note note) throws Exception;
    }

    interface Storage {
        boolean exists();
        byte[] read() throws Exception;
        void write(byte[] plaintext) throws Exception;
    }

    private final Storage file;
    private volatile List<Note> notes;

    NoteRepository(Storage file) {
        this.file = file;
    }

    synchronized List<Note> load() throws Exception {
        if (notes == null) {
            List<Note> loaded = new ArrayList<>();
            if (file.exists()) {
                JSONArray rows = new JSONObject(new String(file.read(), StandardCharsets.UTF_8))
                        .getJSONArray("notes");
                for (int i = 0; i < rows.length(); i++) {
                    loaded.add(Note.fromJson(rows.getJSONObject(i)));
                }
            }
            notes = Collections.unmodifiableList(loaded);
        }
        return notes;
    }

    synchronized Map<String, String> completedResults() throws Exception {
        Map<String, String> completed = new HashMap<>();
        for (Note note : load()) {
            completed.put(note.id, note.completedAnalysisId);
        }
        return completed;
    }

    List<Note> snapshot() {
        List<Note> current = notes;
        return current == null ? Collections.emptyList() : current;
    }

    synchronized Note add(Note note, String completedAnalysisId) throws Exception {
        List<Note> updated = new ArrayList<>(load());
        Note candidate = Note.fromJson(note.toJson());
        if (completedAnalysisId != null) {
            candidate.completedAnalysisId = completedAnalysisId;
        }
        updated.add(0, candidate);
        save(updated);
        return candidate;
    }

    synchronized Note update(String id, Revision expected, String completedAnalysisId,
                             Change change) throws Exception {
        List<Note> updated = new ArrayList<>(load());
        int index = findIndex(updated, id);
        Note previous = updated.get(index);
        if (completedAnalysisId != null && completedAnalysisId.equals(previous.completedAnalysisId)) {
            return previous;
        }
        if (expected != null && !expected.matches(previous)) {
            throw new StaleNote("Der Hefteintrag wurde inzwischen geändert.");
        }
        Note candidate = Note.fromJson(previous.toJson());
        change.apply(candidate);
        if (completedAnalysisId != null) {
            candidate.completedAnalysisId = completedAnalysisId;
        }
        updated.set(index, candidate);
        save(updated);
        return candidate;
    }

    synchronized Note remove(String id) throws Exception {
        List<Note> updated = new ArrayList<>(load());
        Note removed = updated.remove(findIndex(updated, id));
        save(updated);
        return removed;
    }

    synchronized void requireCurrent(String id, Revision expected) throws Exception {
        if (!expected.matches(requireNote(id))) {
            throw new StaleNote("Der Hefteintrag wurde inzwischen geändert.");
        }
    }

    synchronized Note requireNote(String id) throws Exception {
        List<Note> current = load();
        return current.get(findIndex(current, id));
    }

    static Note findNote(List<Note> snapshot, String id) {
        for (Note note : snapshot) {
            if (note.id.equals(id)) {
                return note;
            }
        }
        return null;
    }

    private static int findIndex(List<Note> entries, String id) {
        for (int i = 0; i < entries.size(); i++) {
            if (id.equals(entries.get(i).id)) {
                return i;
            }
        }
        throw new StaleNote("Der Hefteintrag ist nicht mehr verfügbar.");
    }

    private void save(List<Note> updated) throws Exception {
        JSONArray entries = new JSONArray();
        for (Note note : updated) {
            entries.put(note.toJson());
        }
        byte[] plaintext = new JSONObject().put("version", 1).put("notes", entries)
                .toString().getBytes(StandardCharsets.UTF_8);
        file.write(plaintext);
        notes = Collections.unmodifiableList(updated);
    }

    static final class Revision {
        private final List<String> photos;
        private final String text;

        Revision(Note note) {
            photos = new ArrayList<>(note.imageFiles);
            text = note.recognizedText;
        }

        boolean matches(Note note) {
            return photos.equals(note.imageFiles) && text.equals(note.recognizedText);
        }
    }

    static final class StaleNote extends IllegalStateException {
        StaleNote(String message) {
            super(message);
        }
    }
}
