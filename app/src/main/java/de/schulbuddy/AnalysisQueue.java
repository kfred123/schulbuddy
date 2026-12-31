package de.schulbuddy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

final class AnalysisQueue {
    enum Kind { IMPORT, APPEND, REREAD, EXTRACT, EXTRACT_WITH_CAPTION, EXERCISES }

    enum Status {
        WAITING, RUNNING, SUCCEEDED, FAILED, INTERRUPTED;

        boolean isOpen() {
            return this == WAITING || this == RUNNING;
        }
    }

    static final class Task {
        final String id;
        final String noteId;
        final Kind kind;
        final Status status;
        final String detail;

        Task(String id, String noteId, Kind kind, Status status, String detail) {
            this.id = id;
            this.noteId = noteId;
            this.kind = kind;
            this.status = status;
            this.detail = detail;
        }

        private Task withStatus(Status status, String detail) {
            return new Task(id, noteId, kind, status, detail);
        }
    }

    interface Work {
        void start(Executor callbacks, Completion completion) throws Exception;

        default void discard() throws Exception {
        }
    }

    interface Completion {
        // A null detail indicates a successful, committed result.
        void finish(String failure);
    }

    interface Journal {
        List<Task> restore() throws Exception;
        void save(List<Task> tasks) throws Exception;
    }

    private static final class Pending {
        final Task task;
        final Work work;

        Pending(Task task, Work work) {
            this.task = task;
            this.work = work;
        }
    }

    private final Executor state;
    private final Executor worker;
    private final Executor notifications;
    private final Journal journal;
    private final Queue<Pending> waiting = new ArrayDeque<>();
    private final Map<String, Task> tasks = new LinkedHashMap<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private volatile List<Task> snapshot = Collections.emptyList();
    private volatile String storageError;
    private boolean restored;
    private Pending running;

    AnalysisQueue(Executor state, Executor worker, Executor notifications, Journal journal) {
        this.state = state;
        this.worker = worker;
        this.notifications = notifications;
        this.journal = journal;
        state.execute(this::restore);
    }

    void submit(String id, String noteId, Kind kind, Work work) {
        state.execute(() -> {
            if (!restored) {
                publish();
                discard(work);
                return;
            }
            Task task = new Task(id, noteId, kind, Status.WAITING, "");
            if (update(task)) {
                waiting.add(new Pending(task, work));
                startNext();
            } else {
                discard(work);
            }
        });
    }

    List<Task> snapshot() {
        return snapshot;
    }

    static String summary(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return "";
        }
        int open = 0;
        for (Task task : tasks) {
            if (task.status.isOpen()) {
                open++;
            }
        }
        int completed = tasks.size() - open;
        return completed + (completed == 1 ? " erledigte Analyse, " : " erledigte Analysen, ")
                + open + " offene";
    }

    String storageError() {
        return storageError;
    }

    void removeFinished(String id) {
        state.execute(() -> {
            Task task = tasks.get(id);
            if (task == null || task.status.isOpen()) {
                return;
            }
            Map<String, Task> remaining = new LinkedHashMap<>(tasks);
            remaining.remove(id);
            if (save(remaining)) {
                tasks.remove(id);
            }
            publish();
        });
    }

    void observe(Runnable listener) {
        listeners.add(listener);
        notifications.execute(() -> notifyIfAttached(listener));
    }

    void stopObserving(Runnable listener) {
        listeners.remove(listener);
    }

    private void startNext() {
        if (running != null || waiting.isEmpty()) {
            return;
        }
        Pending job = waiting.remove();
        if (!update(job.task.withStatus(Status.RUNNING, ""))) {
            tasks.put(job.task.id, job.task.withStatus(Status.FAILED, storageError));
            discard(job.work);
            publish();
            state.execute(this::startNext);
            return;
        }

        running = job;
        Completion completion = failure -> state.execute(() -> finish(job, failure));
        worker.execute(() -> {
            try {
                job.work.start(worker, completion);
            } catch (Exception failure) {
                completion.finish("Analyse fehlgeschlagen: " + failure.getClass().getSimpleName());
            }
        });
    }

    private void discard(Work work) {
        try {
            work.discard();
        } catch (Exception failure) {
            storageError = "Die Fotoquelle konnte nicht geschlossen werden.";
            publish();
        }
    }

    private void finish(Pending job, String failure) {
        if (running != job) {
            return;
        }
        running = null;
        Task finished = job.task.withStatus(failure == null ? Status.SUCCEEDED : Status.FAILED,
                failure == null ? "" : failure);
        if (!update(finished)) {
            tasks.put(finished.id, finished);
            publish();
        }
        startNext();
    }

    private void restore() {
        try {
            for (Task task : journal.restore()) {
                tasks.put(task.id, task);
            }
            restored = true;
        } catch (Exception failure) {
            storageError = "Die Analyseaufträge konnten nicht gelesen werden.";
        }
        publish();
    }

    private boolean update(Task task) {
        Map<String, Task> next = new LinkedHashMap<>(tasks);
        next.put(task.id, task);
        boolean saved = save(next);
        if (saved) {
            tasks.put(task.id, task);
        }
        publish();
        return saved;
    }

    private boolean save(Map<String, Task> next) {
        try {
            journal.save(new ArrayList<>(next.values()));
            storageError = null;
            return true;
        } catch (Exception failure) {
            storageError = "Die Analyseaufträge konnten nicht gespeichert werden.";
            return false;
        }
    }

    private void publish() {
        snapshot = Collections.unmodifiableList(new ArrayList<>(tasks.values()));
        for (Runnable listener : listeners) {
            notifications.execute(() -> notifyIfAttached(listener));
        }
    }

    private void notifyIfAttached(Runnable listener) {
        if (listeners.contains(listener)) {
            listener.run();
        }
    }
}
