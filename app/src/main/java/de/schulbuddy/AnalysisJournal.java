package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class AnalysisJournal implements AnalysisQueue.Journal {
    interface CompletedResults {
        Map<String, String> load() throws Exception;
    }

    private final EncryptedFile file;
    private final CompletedResults completedResults;

    AnalysisJournal(EncryptedFile file, CompletedResults completedResults) {
        this.file = file;
        this.completedResults = completedResults;
    }

    @Override
    public List<AnalysisQueue.Task> restore() throws Exception {
        if (!file.exists()) {
            return Collections.emptyList();
        }
        JSONArray document = new JSONArray(new String(file.read(), StandardCharsets.UTF_8));
        List<AnalysisQueue.Task> tasks = restore(document, completedResults);
        save(tasks);
        return tasks;
    }

    @Override
    public void save(List<AnalysisQueue.Task> tasks) throws Exception {
        file.write(encode(tasks).toString().getBytes(StandardCharsets.UTF_8));
    }

    static List<AnalysisQueue.Task> restore(JSONArray document, CompletedResults results)
            throws Exception {
        List<AnalysisQueue.Task> tasks = new ArrayList<>();
        Map<String, String> completed = null;
        for (int i = 0; i < document.length(); i++) {
            JSONObject row = document.getJSONObject(i);
            String id = row.getString("id");
            String noteId = row.getString("noteId");
            AnalysisQueue.Status status = AnalysisQueue.Status.valueOf(row.getString("status"));
            String detail = row.getString("detail");
            if (status.isOpen()) {
                if (completed == null) {
                    completed = results.load();
                }
                boolean committed = id.equals(completed.get(noteId));
                status = committed ? AnalysisQueue.Status.SUCCEEDED
                        : AnalysisQueue.Status.INTERRUPTED;
                detail = committed ? "" : "Die App wurde während der Analyse beendet.";
            }
            tasks.add(new AnalysisQueue.Task(id, noteId,
                    AnalysisQueue.Kind.valueOf(row.getString("kind")), status, detail));
        }
        return tasks;
    }

    static JSONArray encode(List<AnalysisQueue.Task> tasks) throws JSONException {
        JSONArray document = new JSONArray();
        for (AnalysisQueue.Task task : tasks) {
            document.put(new JSONObject()
                    .put("id", task.id)
                    .put("noteId", task.noteId)
                    .put("kind", task.kind.name())
                    .put("status", task.status.name())
                    .put("detail", task.detail));
        }
        return document;
    }
}
