package de.schulbuddy;

import org.junit.Test;

import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;

import javax.net.ssl.HttpsURLConnection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AnalysisQueueTest {
    @Test
    public void analysisTimeoutDoesNotChangeConnectionOrInteractiveTimeouts() throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL("https://example.invalid")
                .openConnection();
        GeminiClient.configureTimeouts(connection, true);
        assertEquals(20_000, connection.getConnectTimeout());
        assertEquals(300_000, connection.getReadTimeout());
        GeminiClient.RequestTimeout error = GeminiClient.timeoutFailure("Antwort lesen", 300_000,
                connection.getReadTimeout(), new SocketTimeoutException());
        assertTrue(WorksheetAnalyses.message(error).contains("300 s"));
        GeminiClient.configureTimeouts(connection, false);
        assertEquals(20_000, connection.getConnectTimeout());
        assertEquals(60_000, connection.getReadTimeout());
    }

    @Test
    public void footerCountsOnlyTerminalTasksAsCompleted() {
        assertEquals("", AnalysisQueue.summary(Collections.emptyList()));
        List<AnalysisQueue.Task> tasks = new ArrayList<>();
        tasks.add(new AnalysisQueue.Task("first", "note", AnalysisQueue.Kind.IMPORT,
                AnalysisQueue.Status.WAITING, ""));
        assertEquals("0 erledigte Analysen, 1 offene", AnalysisQueue.summary(tasks));
        tasks.set(0, new AnalysisQueue.Task("first", "note", AnalysisQueue.Kind.IMPORT,
                AnalysisQueue.Status.SUCCEEDED, ""));
        assertEquals("1 erledigte Analyse, 0 offene", AnalysisQueue.summary(tasks));
        tasks.add(new AnalysisQueue.Task("second", "note", AnalysisQueue.Kind.REREAD,
                AnalysisQueue.Status.INTERRUPTED, ""));
        tasks.add(new AnalysisQueue.Task("third", "note", AnalysisQueue.Kind.APPEND,
                AnalysisQueue.Status.FAILED, ""));
        for (int i = 0; i < 4; i++) {
            tasks.add(new AnalysisQueue.Task("open" + i, "note", AnalysisQueue.Kind.EXERCISES,
                    i == 0 ? AnalysisQueue.Status.RUNNING : AnalysisQueue.Status.WAITING, ""));
        }
        assertEquals("3 erledigte Analysen, 4 offene", AnalysisQueue.summary(tasks));
    }

    @Test
    public void acceptsAnotherJobWhileWaitingForCallbackAndStartsEachOnlyOnce() {
        ManualExecutor worker = new ManualExecutor();
        ManualExecutor state = new ManualExecutor();
        AnalysisQueue queue = new AnalysisQueue(state, worker, Runnable::run,
                new AnalysisQueue.Journal() {
                    @Override
                    public List<AnalysisQueue.Task> restore() {
                        return Collections.emptyList();
                    }

                    @Override
                    public void save(List<AnalysisQueue.Task> tasks) {
                    }
                });
        List<String> started = new ArrayList<>();
        List<AnalysisQueue.Completion> completions = new ArrayList<>();
        List<AnalysisQueue.Status> observed = new ArrayList<>();
        queue.observe(() -> {
            if (!queue.snapshot().isEmpty()) {
                observed.add(queue.snapshot().get(0).status);
            }
        });
        queue.submit("first", "note", AnalysisQueue.Kind.IMPORT, (callbacks, done) -> {
            started.add("first");
            completions.add(done);
        });
        state.drain();
        queue.submit("second", "note", AnalysisQueue.Kind.EXERCISES, (callbacks, done) -> {
            started.add("second");
            callbacks.execute(() -> done.finish("Fehlgeschlagen"));
        });
        state.drain();
        assertEquals(Collections.emptyList(), started);
        assertEquals(AnalysisQueue.Status.RUNNING, queue.snapshot().get(0).status);
        assertEquals(AnalysisQueue.Status.WAITING, queue.snapshot().get(1).status);

        worker.drain();
        completions.get(0).finish(null);
        completions.get(0).finish("Verspäteter zweiter Callback");
        state.drain();
        worker.drain();
        state.drain();
        assertEquals(Arrays.asList("first", "second"), started);
        assertEquals(AnalysisQueue.Status.SUCCEEDED, queue.snapshot().get(0).status);
        assertEquals(AnalysisQueue.Status.FAILED, queue.snapshot().get(1).status);
        assertEquals(Arrays.asList(AnalysisQueue.Status.WAITING, AnalysisQueue.Status.RUNNING,
                AnalysisQueue.Status.RUNNING, AnalysisQueue.Status.SUCCEEDED,
                AnalysisQueue.Status.SUCCEEDED, AnalysisQueue.Status.SUCCEEDED), observed);
    }

    @Test
    public void restoresOnlyPersistedRowsWithoutRunningInterruptedWork() throws Exception {
        List<AnalysisQueue.Task> rows = Arrays.asList(
                new AnalysisQueue.Task("committed", "note", AnalysisQueue.Kind.IMPORT,
                        AnalysisQueue.Status.RUNNING, ""),
                new AnalysisQueue.Task("running", "other", AnalysisQueue.Kind.REREAD,
                        AnalysisQueue.Status.RUNNING, ""),
                new AnalysisQueue.Task("waiting", "note", AnalysisQueue.Kind.EXERCISES,
                        AnalysisQueue.Status.WAITING, ""),
                new AnalysisQueue.Task("failed", "note", AnalysisQueue.Kind.APPEND,
                        AnalysisQueue.Status.FAILED, "Kein Text erkannt"));
        List<AnalysisQueue.Task> restored = AnalysisJournal.restore(AnalysisJournal.encode(rows),
                () -> Collections.singletonMap("note", "committed"));
        assertEquals(Arrays.asList(AnalysisQueue.Status.SUCCEEDED, AnalysisQueue.Status.INTERRUPTED,
                        AnalysisQueue.Status.INTERRUPTED, AnalysisQueue.Status.FAILED),
                Arrays.asList(restored.get(0).status, restored.get(1).status,
                        restored.get(2).status, restored.get(3).status));
        assertEquals("Kein Text erkannt", restored.get(3).detail);
    }

    @Test
    public void removalOfFinishedRowPersistsButOpenRowsCannotBeRemoved() throws Exception {
        ManualExecutor state = new ManualExecutor();
        ManualExecutor worker = new ManualExecutor();
        AnalysisQueue.Task finished = new AnalysisQueue.Task("completed", "note",
                AnalysisQueue.Kind.IMPORT, AnalysisQueue.Status.SUCCEEDED, "");
        List<AnalysisQueue.Task> saved = new ArrayList<>();
        saved.add(finished);
        AnalysisQueue queue = new AnalysisQueue(state, worker, Runnable::run,
                new AnalysisQueue.Journal() {
                    @Override
                    public List<AnalysisQueue.Task> restore() throws Exception {
                        return AnalysisJournal.restore(AnalysisJournal.encode(saved),
                                Collections::emptyMap);
                    }

                    @Override
                    public void save(List<AnalysisQueue.Task> tasks) {
                        saved.clear();
                        saved.addAll(tasks);
                    }
                });
        queue.submit("open", "note", AnalysisQueue.Kind.EXERCISES, (callbacks, done) -> {});
        queue.removeFinished("open");
        queue.removeFinished("completed");
        state.drain();
        assertEquals(1, saved.size());
        assertEquals("open", saved.get(0).id);
        assertEquals(AnalysisQueue.Status.RUNNING, saved.get(0).status);
    }

    private static final class ManualExecutor implements Executor {
        private final Queue<Runnable> pending = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            pending.add(command);
        }

        void drain() {
            while (!pending.isEmpty()) {
                pending.remove().run();
            }
        }
    }
}
