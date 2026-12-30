package de.schulbuddy;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.concurrent.Executors;

public final class SchulbuddyApplication extends Application {
    private AnalysisQueue analyses;
    private NoteRepository notes;
    private WorksheetAnalyses worksheets;
    private AppDiagnostics diagnostics;

    @Override
    public void onCreate() {
        super.onCreate();
        Handler main = new Handler(Looper.getMainLooper());
        SecureStorage storage = new SecureStorage(this);
        EncryptedFile journal = new EncryptedFile(
                new File(getNoBackupFilesDir(), "analyses.enc"), storage);
        notes = new NoteRepository(new EncryptedFile(new File(getFilesDir(), "notes.enc"), storage));
        analyses = new AnalysisQueue(Executors.newSingleThreadExecutor(),
                Executors.newSingleThreadExecutor(), main::post,
                new AnalysisJournal(journal, notes::completedResults));
        diagnostics = new AppDiagnostics(getSharedPreferences("photo_diagnostics", MODE_PRIVATE));
        worksheets = new WorksheetAnalyses(analyses, notes, storage, new File(getFilesDir(), "notes"),
                diagnostics);
    }

    AnalysisQueue analyses() {
        return analyses;
    }

    NoteRepository notes() {
        return notes;
    }

    WorksheetAnalyses worksheets() {
        return worksheets;
    }

    AppDiagnostics diagnostics() {
        return diagnostics;
    }
}
