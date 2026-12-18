package de.schulbuddy;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

final class AppDiagnostics {
    private static final int MAX_ENTRIES = 10;
    private static final int MAX_CAUSES = 4;
    private static final int MAX_FRAMES = 12;

    private final Deque<String> entries = new ArrayDeque<>();

    synchronized String recordFailure(String operation, Throwable failure) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
                .format(new Date());
        StringBuilder entry = new StringBuilder(timestamp).append(" | ").append(operation);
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
        if (entries.size() == MAX_ENTRIES) {
            entries.removeFirst();
        }
        entries.addLast(log);
        return log;
    }

    synchronized String snapshot() {
        StringBuilder logs = new StringBuilder();
        for (String entry : entries) {
            if (logs.length() > 0) {
                logs.append("\n\n");
            }
            logs.append(entry);
        }
        return logs.toString();
    }
}
