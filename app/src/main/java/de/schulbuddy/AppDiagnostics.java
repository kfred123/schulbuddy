package de.schulbuddy;

import android.content.SharedPreferences;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

final class AppDiagnostics {
    static final String TAG = "GeminiPhotoAnalysis";
    private static final int MAX_ENTRIES = 10;
    private static final int MAX_CAUSES = 4;
    private static final int MAX_FRAMES = 12;

    private final Deque<String> entries = new ArrayDeque<>();
    private final SharedPreferences storage;
    private boolean saveFailed;

    AppDiagnostics(SharedPreferences storage) {
        this.storage = storage;
        for (int i = 0; i < MAX_ENTRIES; i++) {
            String entry = storage.getString("entry_" + i, null);
            if (entry != null) {
                entries.addLast(entry);
            }
        }
    }

    AppDiagnostics() {
        storage = null;
    }

    synchronized void recordEvent(String operation) {
        append(newEntry(operation).toString());
    }

    synchronized String recordFailure(String operation, Throwable failure) {
        StringBuilder entry = newEntry(operation);
        int depth = 0;
        for (Throwable cause = failure; cause != null && depth < MAX_CAUSES;
             cause = cause.getCause(), depth++) {
            entry.append(depth == 0 ? "\n" : "\nUrsache: ").append(cause.getClass().getName());
            // Other exception messages can contain fragments of requests or responses.
            if (cause instanceof GeminiClient.RequestTimeout) {
                entry.append(": ").append(cause.getMessage());
            }
            StackTraceElement[] frames = cause.getStackTrace();
            for (int i = 0; i < Math.min(frames.length, MAX_FRAMES); i++) {
                entry.append("\n  at ").append(frames[i]);
            }
            if (frames.length > MAX_FRAMES) {
                entry.append("\n  …");
            }
        }
        String log = entry.toString();
        append(log);
        return log;
    }

    private static StringBuilder newEntry(String operation) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
                .format(new Date());
        return new StringBuilder(timestamp).append(" | ").append(operation);
    }

    private void append(String log) {
        if (entries.size() == MAX_ENTRIES) {
            entries.removeFirst();
        }
        entries.addLast(log);
        if (storage != null) {
            SharedPreferences.Editor editor = storage.edit();
            int index = 0;
            for (String entry : entries) {
                editor.putString("entry_" + index++, entry);
            }
            saveFailed = !editor.commit();
            if (saveFailed) {
                Log.w(TAG, "Diagnoseeinträge konnten nicht dauerhaft gespeichert werden.");
            }
        }
    }

    synchronized String snapshot() {
        StringBuilder logs = new StringBuilder();
        for (String entry : entries) {
            if (logs.length() > 0) {
                logs.append("\n\n");
            }
            logs.append(entry);
        }
        if (saveFailed) {
            logs.append("\n\nDiagnoseeinträge konnten nicht dauerhaft gespeichert werden.");
        }
        return logs.toString();
    }
}
