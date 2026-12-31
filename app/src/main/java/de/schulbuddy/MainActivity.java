package de.schulbuddy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private AppDiagnostics diagnostics;
    private static final int PICK_IMAGE = 21;
    private static final int CAPTURE_IMAGE = 22;
    private static final String STATE_PENDING_SUBJECT = "pendingSubject";
    private static final String STATE_PENDING_GRADE = "pendingGrade";
    private static final String STATE_PENDING_CAMERA_FILE = "pendingCameraFile";
    private static final String STATE_CAMERA_RESULT_PENDING = "cameraResultPending";
    private static final String STATE_PENDING_APPEND_NOTE = "pendingAppendNote";
    private static final String STATE_PENDING_CLOUD_PHOTO = "pendingCloudPhoto";
    private static final int BACKGROUND = Color.rgb(245, 247, 252);
    private static final int TEXT = Color.rgb(30, 40, 61);
    private static final int MUTED = Color.rgb(91, 103, 125);
    private static final int BLUE = Color.rgb(52, 94, 195);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private NoteRepository noteRepository;
    private WorksheetAnalyses worksheets;
    private QueuedPhoto.Sources photoSources;
    private AnalysisQueue analyses;
    private final Runnable analysisObserver = this::refreshAnalysisViews;
    private List<Note> visibleNotes;
    private Button analysisSummary;
    private AlertDialog analysisDialog;
    private LinearLayout analysisRows;
    private ScrollView notesScroll;
    private ScrollView visibleScroll;
    private String focusedNoteId;
    private String displayedStorageError;
    private RetainedQuizState retainedQuizState;
    private SecureStorage secureStorage;
    private LinearLayout noteList;
    private String pendingSubject;
    private String openSubjectKey;
    private String pendingGrade;
    private String pendingAppendNoteId;
    private Uri pendingCameraPhotoUri;
    private File pendingCameraPhotoFile;
    private boolean cameraResultPending;
    private boolean pendingCloudPhoto;
    private AlertDialog progressDialog;
    private QuestionModelStatus localQuestionModelStatus;
    private OnBackInvokedCallback exerciseBackCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        diagnostics = ((SchulbuddyApplication) getApplication()).diagnostics();
        Object retainedState = getLastNonConfigurationInstance();
        retainedQuizState = retainedState instanceof RetainedQuizState
                ? (RetainedQuizState) retainedState : new RetainedQuizState();
        secureStorage = new SecureStorage(this);
        noteRepository = ((SchulbuddyApplication) getApplication()).notes();
        worksheets = ((SchulbuddyApplication) getApplication()).worksheets();
        photoSources = ((SchulbuddyApplication) getApplication()).photoSources();
        analyses = ((SchulbuddyApplication) getApplication()).analyses();
        buildScreen();
        restorePendingCameraPhoto(savedInstanceState);
        cleanupStaleCameraPhotos();
        File imageDirectory = new File(getFilesDir(), "notes");
        if (!imageDirectory.exists() && !imageDirectory.mkdirs()) {
            showError("Der geschützte Speicher konnte nicht angelegt werden.");
            return;
        }
        try {
            noteRepository.load();
        } catch (Exception exception) {
            showError("Deine lokal verschlüsselten Inhalte konnten nicht gelesen werden. "
                    + "Sie wurden nicht überschrieben. " + exception.getMessage());
        }
        renderNotes();
        synchronized (retainedQuizState) {
            retainedQuizState.activity = this;
        }
        restoreRetainedQuiz();
        analyses.observe(analysisObserver);
    }

    private void restorePendingCameraPhoto(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }
        pendingSubject = savedInstanceState.getString(STATE_PENDING_SUBJECT);
        pendingGrade = savedInstanceState.getString(STATE_PENDING_GRADE);
        pendingAppendNoteId = savedInstanceState.getString(STATE_PENDING_APPEND_NOTE);
        pendingCloudPhoto = savedInstanceState.getBoolean(STATE_PENDING_CLOUD_PHOTO);
        if (!savedInstanceState.getBoolean(STATE_CAMERA_RESULT_PENDING)) {
            return;
        }
        String path = savedInstanceState.getString(STATE_PENDING_CAMERA_FILE);
        if (path == null) {
            showError("Die laufende Kameraaufnahme konnte nicht wiederhergestellt werden.");
            return;
        }
        try {
            File cameraDirectory = new File(getCacheDir(), "camera").getCanonicalFile();
            File imageFile = new File(path).getCanonicalFile();
            if (!cameraDirectory.equals(imageFile.getParentFile())
                    || !imageFile.getName().startsWith("capture-")
                    || !imageFile.getName().endsWith(".jpg")) {
                showError("Die laufende Kameraaufnahme konnte nicht sicher wiederhergestellt "
                        + "werden.");
                return;
            }
            pendingCameraPhotoFile = imageFile;
            pendingCameraPhotoUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", imageFile);
            cameraResultPending = true;
        } catch (IOException | IllegalArgumentException exception) {
            showError("Die laufende Kameraaufnahme konnte nicht wiederhergestellt werden.");
        }
    }

    private void cleanupStaleCameraPhotos() {
        File cameraDirectory = new File(getCacheDir(), "camera");
        if (!cameraDirectory.exists()) {
            return;
        }
        File[] files = cameraDirectory.listFiles();
        if (files == null) {
            showError("Temporäre Kameraaufnahmen konnten nicht geprüft werden.");
            return;
        }
        for (File file : files) {
            if ((cameraResultPending && pendingCameraPhotoFile != null
                    && file.getName().equals(pendingCameraPhotoFile.getName()))
                    || photoSources.ownsCameraFile(file)
                    || !file.isFile()
                    || !file.getName().startsWith("capture-")
                    || !file.getName().endsWith(".jpg")) {
                continue;
            }
            if (!CameraPhotoFile.delete(file)) {
                showError("Eine alte temporäre Kameraaufnahme konnte nicht gelöscht werden.");
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PENDING_SUBJECT, pendingSubject);
        outState.putString(STATE_PENDING_GRADE, pendingGrade);
        outState.putString(STATE_PENDING_APPEND_NOTE, pendingAppendNoteId);
        outState.putBoolean(STATE_PENDING_CLOUD_PHOTO, pendingCloudPhoto);
        outState.putBoolean(STATE_CAMERA_RESULT_PENDING, cameraResultPending);
        if (cameraResultPending && pendingCameraPhotoFile != null) {
            outState.putString(STATE_PENDING_CAMERA_FILE,
                    pendingCameraPhotoFile.getAbsolutePath());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CAPTURE_IMAGE) {
            cameraResultPending = false;
            Uri uri = pendingCameraPhotoUri;
            File imageFile = pendingCameraPhotoFile;
            String subject = pendingSubject;
            String grade = pendingGrade;
            String appendNoteId = pendingAppendNoteId;
            pendingAppendNoteId = null;
            Note appendTarget = appendNoteId == null ? null : findNote(appendNoteId);
            if (resultCode != RESULT_OK) {
                clearPendingCameraPhoto();
                if (appendNoteId == null && subject != null && grade != null) {
                    showPhotoSourceDialog();
                }
                return;
            }
            boolean hasTarget = appendNoteId == null
                    ? subject != null && grade != null : appendTarget != null;
            if (uri == null || !hasTarget
                    || !CameraPhotoFile.hasUsableOutput(true, imageFile)) {
                clearPendingCameraPhoto();
                showError("Die Kamera hat kein verwendbares Foto zurückgegeben.");
                return;
            }
            if (pendingCloudPhoto) {
                if (appendTarget != null) {
                    showAppendPhotoConsent(uri, appendTarget);
                } else {
                    showPhotoConsent(uri, subject, grade);
                }
            } else {
                submitPhoto(uri, subject, grade, appendTarget, false);
            }
            return;
        }
        if (requestCode == PICK_IMAGE) {
            String appendNoteId = pendingAppendNoteId;
            pendingAppendNoteId = null;
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                return;
            }
            Uri uri = data.getData();
            if (appendNoteId != null) {
                Note appendTarget = findNote(appendNoteId);
                if (appendTarget == null) {
                    showError("Der Hefteintrag für das Foto ist nicht mehr vorhanden.");
                    return;
                }
                if (pendingCloudPhoto) {
                    showAppendPhotoConsent(uri, appendTarget);
                } else {
                    submitPhoto(uri, null, null, appendTarget, false);
                }
                return;
            }
            String subject = pendingSubject;
            String grade = pendingGrade;
            if (subject == null || grade == null) {
                return;
            }
            if (pendingCloudPhoto) {
                showPhotoConsent(uri, subject, grade);
            } else {
                submitPhoto(uri, subject, grade, null, false);
            }
        }
    }

    @Override
    protected void onDestroy() {
        analyses.stopObserving(analysisObserver);
        if (analysisDialog != null) {
            analysisDialog.dismiss();
        }
        setExerciseBackEnabled(false);
        hideProgress();
        synchronized (retainedQuizState) {
            if (retainedQuizState.activity == this) {
                retainedQuizState.activity = null;
            }
        }
        executor.shutdownNow();
        if (!isChangingConfigurations()) {
            retainedQuizState.quizExecutor.shutdownNow();
        }
        super.onDestroy();
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        synchronized (retainedQuizState) {
            if (retainedQuizState.activity == this) {
                retainedQuizState.activity = null;
            }
        }
        return retainedQuizState;
    }

    @Override
    public void onBackPressed() {
        handleExerciseBack();
    }

    private void handleExerciseBack() {
        String noteId;
        ExerciseScreen screen;
        boolean quizReturnsToList;
        synchronized (retainedQuizState) {
            noteId = retainedQuizState.noteId;
            screen = retainedQuizState.exerciseScreen;
            quizReturnsToList = retainedQuizState.quizReturnsToList;
        }
        if (screen == null && quizReturnsToList) {
            finishQuiz();
            return;
        }
        if (screen == null) {
            if (openSubjectKey != null) {
                openSubjectKey = null;
                renderNotes();
            } else {
                super.onBackPressed();
            }
            return;
        }
        Note note = findNote(noteId);
        if (screen == ExerciseScreen.LIST || note == null) {
            clearRetainedQuiz();
            buildScreen();
            renderNotes();
        } else {
            showExerciseList(note);
        }
    }

    private void setExerciseBackEnabled(boolean enabled) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (enabled && exerciseBackCallback == null) {
            exerciseBackCallback = this::handleExerciseBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, exerciseBackCallback);
        } else if (!enabled && exerciseBackCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(exerciseBackCallback);
            exerciseBackCallback = null;
        }
    }

    private void buildScreen() {
        setExerciseBackEnabled(false);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        int systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            systemUiVisibility |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(systemUiVisibility);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int sidePadding = dp(22);
        page.setPadding(sidePadding, dp(24), sidePadding, dp(32));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView eyebrow = text("DEIN LERNPLATZ", 11, BLUE, true);
        header.addView(eyebrow, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView menuButton = text("⋮", 24, TEXT, true);
        menuButton.setGravity(Gravity.CENTER);
        menuButton.setContentDescription("Menü");
        menuButton.setClickable(true);
        menuButton.setFocusable(true);
        menuButton.setOnClickListener(this::showOverflowMenu);
        header.addView(menuButton, new LinearLayout.LayoutParams(dp(40), dp(40)));
        page.addView(header);
        TextView title = text("Schulbuddy", 30, TEXT, true);
        title.setPadding(0, dp(5), 0, dp(4));
        page.addView(title);
        TextView subtitle = text("Deine Hefteinträge. Dein Lernfortschritt.", 15, MUTED, false);
        page.addView(subtitle);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(18), 0, dp(14));
        Button add = button("＋ Foto hinzufügen", BLUE, Color.WHITE);
        actions.addView(add, new LinearLayout.LayoutParams(0, dp(48), 1f));
        add.setOnClickListener(view -> showNoteDetailsDialog(currentSubjectName()));
        Button settings = button("Gemini", Color.WHITE, BLUE);
        LinearLayout.LayoutParams settingsParams =
                new LinearLayout.LayoutParams(dp(96), dp(48));
        settingsParams.setMarginStart(dp(10));
        actions.addView(settings, settingsParams);
        settings.setOnClickListener(view -> showApiKeyDialog());
        page.addView(actions);

        TextView privacy = text(
                "Fotos werden zuerst lokal ausgelesen und verschlüsselt gespeichert. Nur "
                        + "wenn du eine Gemini-Funktion ausdrücklich bestätigst, werden die "
                        + "dabei genannten Inhalte an Google übertragen.",
                13, MUTED, false);
        privacy.setPadding(dp(14), dp(12), dp(14), dp(12));
        privacy.setBackground(rounded(Color.WHITE, dp(12)));
        page.addView(privacy);

        TextView libraryHeading = text("MEINE HEFTE", 12, MUTED, true);
        libraryHeading.setPadding(0, dp(26), 0, dp(10));
        page.addView(libraryHeading);
        noteList = new LinearLayout(this);
        noteList.setOrientation(LinearLayout.VERTICAL);
        page.addView(noteList);
        scroll.addView(page);
        notesScroll = scroll;
        setScreen(scroll);
    }

    private void setScreen(ScrollView scroll) {
        visibleScroll = scroll;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        analysisSummary = button("", Color.WHITE, BLUE);
        analysisSummary.setMinHeight(dp(48));
        LinearLayout.LayoutParams footer = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footer.gravity = Gravity.CENTER_HORIZONTAL;
        footer.bottomMargin = dp(6);
        root.addView(analysisSummary, footer);
        analysisSummary.setOnClickListener(view -> showAnalysisTasks());
        if (Build.VERSION.SDK_INT >= 35) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                root.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
        setContentView(root);
        updateAnalysisSummary();
    }

    private void refreshAnalysisViews() {
        String error = analyses.storageError();
        if (error != null && !error.equals(displayedStorageError)) {
            toast(error);
        }
        displayedStorageError = error;
        updateAnalysisSummary();
        if (visibleNotes != noteRepository.snapshot()) {
            if (visibleScroll == notesScroll) {
                ScrollView scroll = notesScroll;
                int y = scroll.getScrollY();
                renderNotes();
                scroll.post(() -> scroll.scrollTo(0, y));
            } else if (retainedQuizState.exerciseScreen == ExerciseScreen.LIST) {
                renderExerciseList(retainedQuizState.noteId);
            }
        }
        if (analysisRows != null) {
            renderAnalysisRows();
        }
    }

    private void updateAnalysisSummary() {
        if (analysisSummary == null) {
            return;
        }
        String summary = AnalysisQueue.summary(analyses.snapshot());
        analysisSummary.setText(summary);
        analysisSummary.setVisibility(summary.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showAnalysisTasks() {
        analysisRows = new LinearLayout(this);
        analysisRows.setOrientation(LinearLayout.VERTICAL);
        analysisRows.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(analysisRows);
        analysisDialog = new AlertDialog.Builder(this)
                .setTitle("Analyseaufträge")
                .setView(scroll)
                .setPositiveButton("Schließen", null)
                .create();
        analysisDialog.setOnDismissListener(dialog -> {
            analysisRows = null;
            analysisDialog = null;
        });
        renderAnalysisRows();
        analysisDialog.show();
    }

    private void renderAnalysisRows() {
        analysisRows.removeAllViews();
        List<AnalysisQueue.Task> tasks = analyses.snapshot();
        if (tasks.isEmpty()) {
            analysisRows.addView(text("Keine Analyseaufträge vorhanden.", 14, MUTED, false));
        }
        for (int i = tasks.size() - 1; i >= 0; i--) {
            AnalysisQueue.Task task = tasks.get(i);
            Note note = findNote(task.noteId);
            String subject = note == null ? missingAnalysisNote(task) : note.caption;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            TextView target = text(analysisKind(task.kind) + " · " + subject
                    + "\n" + analysisStatus(task.status)
                    + (task.detail.isEmpty() ? "" : " · " + task.detail), 15, TEXT, false);
            target.setPadding(dp(8), dp(8), dp(8), dp(8));
            target.setFocusable(true);
            target.setOnClickListener(view -> openAnalysisNote(task));
            row.addView(target);
            if (!task.status.isOpen()) {
                allowAnalysisSwipe(target, task);
                Button remove = button("Aus Liste entfernen", BACKGROUND, BLUE);
                remove.setOnClickListener(view -> analyses.removeFinished(task.id));
                row.addView(remove);
            }
            if (task.status == AnalysisQueue.Status.FAILED
                    || task.status == AnalysisQueue.Status.INTERRUPTED) {
                boolean savedAppend = WorksheetAnalyses.hasSavedAppend(task, note);
                if ((task.kind == AnalysisQueue.Kind.IMPORT && note == null)
                        || (task.kind == AnalysisQueue.Kind.APPEND && note != null
                        && !savedAppend)) {
                    Button retry = button("Foto erneut auswählen", BACKGROUND, BLUE);
                    retry.setOnClickListener(view -> {
                        analysisDialog.dismiss();
                        if (note == null) {
                            showNoteDetailsDialog(null);
                        } else {
                            requestAppendPhoto(note);
                        }
                    });
                    row.addView(retry);
                }
                boolean downloadNeeded = WorksheetAnalyses.MODEL_DOWNLOAD_NEEDED.equals(task.detail);
                boolean regenerateCaption = savedAppend
                        || task.kind == AnalysisQueue.Kind.EXTRACT_WITH_CAPTION;
                if (note != null && (regenerateCaption || task.kind == AnalysisQueue.Kind.EXTRACT
                        || (task.kind == AnalysisQueue.Kind.IMPORT && downloadNeeded))) {
                    boolean caption = regenerateCaption || (task.kind == AnalysisQueue.Kind.IMPORT
                            && note.summary.isEmpty());
                    Button retry = button(downloadNeeded ? "Lokale KI laden"
                            : "Lokale Analyse erneut starten", BACKGROUND, BLUE);
                    retry.setOnClickListener(view -> {
                        if (downloadNeeded) {
                            confirmLocalModelDownload(() ->
                                    worksheets.retryLocalAnalysis(note.id, caption, true));
                        } else {
                            worksheets.retryLocalAnalysis(note.id, caption, false);
                        }
                    });
                    row.addView(retry);
                }
                Button diagnose = button("Diagnose anzeigen", BACKGROUND, BLUE);
                diagnose.setOnClickListener(view -> showLogDialog(diagnostics.snapshot()));
                row.addView(diagnose);
            }
            analysisRows.addView(row);
        }
    }

    private void allowAnalysisSwipe(TextView target, AnalysisQueue.Task task) {
        target.setOnTouchListener(new View.OnTouchListener() {
            private float x;
            private float y;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        x = event.getX();
                        y = event.getY();
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (event.getX() - x > dp(12)
                                && event.getX() - x > Math.abs(event.getY() - y)) {
                            view.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (event.getX() - x > dp(72)
                                && event.getX() - x > Math.abs(event.getY() - y)) {
                            view.setPressed(false);
                            view.cancelPendingInputEvents();
                            analyses.removeFinished(task.id);
                            return true;
                        }
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    private void openAnalysisNote(AnalysisQueue.Task task) {
        Note note = findNote(task.noteId);
        if (note == null) {
            toast(missingAnalysisNote(task));
            return;
        }
        analysisDialog.dismiss();
        clearRetainedQuiz();
        openSubjectKey = SubjectGroups.keyOf(note.subject);
        focusedNoteId = note.id;
        buildScreen();
        renderNotes();
    }

    private static String missingAnalysisNote(AnalysisQueue.Task task) {
        return task.kind == AnalysisQueue.Kind.IMPORT
                && task.status != AnalysisQueue.Status.SUCCEEDED
                ? (task.status.isOpen() ? "Hefteintrag noch nicht verfügbar"
                        : "Kein Hefteintrag verfügbar")
                : "Hefteintrag nicht mehr verfügbar";
    }

    private static String analysisKind(AnalysisQueue.Kind kind) {
        switch (kind) {
            case IMPORT: return "Fotoimport";
            case APPEND: return "Weiteres Foto";
            case REREAD: return "Texterkennung";
            case EXTRACT: return "Fragenextraktion";
            case EXTRACT_WITH_CAPTION: return "Lokale Folgeanalyse";
            case EXERCISES: return "Übungserstellung";
            default: throw new AssertionError(kind);
        }
    }

    private static String analysisStatus(AnalysisQueue.Status status) {
        switch (status) {
            case WAITING: return "Wartet";
            case RUNNING: return "Läuft";
            case SUCCEEDED: return "Erfolgreich";
            case FAILED: return "Fehlgeschlagen";
            case INTERRUPTED: return "Unterbrochen";
            default: throw new AssertionError(status);
        }
    }

    private String currentSubjectName() {
        if (openSubjectKey == null) {
            return null;
        }
        for (SubjectGroups.Group group : SubjectGroups.group(noteRepository.snapshot())) {
            if (group.key.equals(openSubjectKey)) {
                return group.displayName;
            }
        }
        return null;
    }

    private void showOverflowMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Logs anzeigen");
        menu.setOnMenuItemClickListener(item -> {
            showAppLogs();
            return true;
        });
        menu.show();
    }

    private void showAppLogs() {
        if (canStartOperation()) {
            showLogDialog(diagnostics.snapshot());
        }
    }

    private void showLogDialog(String logs) {
        TextView body = text(logs.isEmpty()
                ? "Noch keine Diagnoseeinträge. Starte eine Fotoanalyse mit Gemini. "
                        + "Die lokale Texterkennung erzeugt hier keinen Eintrag."
                : logs, 11, TEXT, false);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setPadding(dp(16), dp(12), dp(16), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("App-Logs")
                .setView(scroll)
                .setPositiveButton("Schließen", null);
        if (!logs.isEmpty()) {
            dialog.setNeutralButton("Kopieren", (window, which) -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("Schulbuddy-Logs", logs));
                toast("Logs kopiert.");
            });
        }
        dialog.show();
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void showNoteDetailsDialog(String presetSubject) {
        if (!canStartOperation()) {
            return;
        }
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        AutoCompleteTextView subject = new AutoCompleteTextView(this);
        subject.setHint("Unterrichtsfach, z. B. Biologie");
        subject.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        subject.setPadding(dp(10), dp(8), dp(10), dp(8));
        subject.setSingleLine(true);
        subject.setThreshold(0);
        subject.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line,
                SubjectGroups.subjectNames(noteRepository.snapshot())));
        subject.setOnClickListener(view -> subject.showDropDown());
        subject.setOnFocusChangeListener((view, focused) -> {
            if (focused) {
                subject.showDropDown();
            }
        });
        if (presetSubject != null) {
            subject.setText(presetSubject);
        }
        EditText grade = editField("Klassenstufe, z. B. 7");
        grade.setSingleLine(true);
        form.addView(subject);
        form.addView(grade);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Neuer Hefteintrag")
                .setMessage("Fach und Klassenstufe zuordnen.")
                .setView(form)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Foto auswählen", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String subjectText = subject.getText().toString().trim();
                    String gradeText = grade.getText().toString().trim();
                    if (subjectText.isEmpty() || gradeText.isEmpty()) {
                        toast("Bitte Fach und Klassenstufe eintragen.");
                        return;
                    }
                    pendingSubject = SubjectGroups.canonicalSubject(
                            noteRepository.snapshot(), subjectText);
                    pendingGrade = gradeText;
                    pendingAppendNoteId = null;
                    dialog.dismiss();
                    showPhotoSourceDialog();
                }));
        dialog.show();
    }

    private void showPhotoSourceDialog() {
        pendingCloudPhoto = false;
        new AlertDialog.Builder(this)
                .setTitle("Foto hinzufügen")
                .setItems(new String[]{"Galerie", "Kamera"}, (dialog, which) -> {
                    if (which == 0) {
                        openImagePicker();
                    } else {
                        openCamera();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .setNeutralButton("Mit Gemini", (dialog, which) -> {
                    if (getApiKeyOrPrompt()) {
                        new AlertDialog.Builder(this)
                                .setTitle("Foto für Gemini auswählen")
                                .setItems(new String[]{"Galerie", "Kamera"}, (choice, source) -> {
                                    pendingCloudPhoto = true;
                                    if (source == 0) {
                                        openImagePicker();
                                    } else {
                                        openCamera();
                                    }
                                })
                                .setNegativeButton("Abbrechen", null)
                                .show();
                    }
                })
                .show();
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(intent, PICK_IMAGE);
        } catch (ActivityNotFoundException exception) {
            showError("Auf diesem Gerät ist keine Fotoauswahl verfügbar.");
        }
    }

    private void openCamera() {
        File cameraDirectory = new File(getCacheDir(), "camera");
        if (!cameraDirectory.exists() && !cameraDirectory.mkdirs()) {
            showError("Der temporäre Kameraordner konnte nicht angelegt werden.");
            return;
        }
        final File imageFile;
        try {
            imageFile = File.createTempFile("capture-", ".jpg", cameraDirectory);
        } catch (IOException exception) {
            showError("Für die Kameraaufnahme konnte keine temporäre Datei angelegt werden.");
            return;
        }
        pendingCameraPhotoFile = imageFile;
        final Uri imageUri;
        try {
            imageUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", imageFile);
        } catch (IllegalArgumentException exception) {
            clearPendingCameraPhoto();
            showError("Die Kameraaufnahme konnte nicht sicher vorbereitet werden.");
            return;
        }
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, imageUri);
        intent.setClipData(ClipData.newRawUri("camera photo", imageUri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        pendingCameraPhotoUri = imageUri;
        cameraResultPending = true;
        try {
            startActivityForResult(intent, CAPTURE_IMAGE);
        } catch (ActivityNotFoundException exception) {
            clearPendingCameraPhoto();
            showError("Auf diesem Gerät ist keine Kamera verfügbar.");
        }
    }

    private void clearPendingCameraPhoto() {
        File imageFile = pendingCameraPhotoFile;
        pendingCameraPhotoUri = null;
        pendingCameraPhotoFile = null;
        cameraResultPending = false;
        if (!CameraPhotoFile.delete(imageFile)) {
            toast("Die temporäre Kameraaufnahme konnte nicht gelöscht werden.");
        }
    }

    private void clearPendingCameraPhoto(Uri uri) {
        if (uri != null && uri.equals(pendingCameraPhotoUri)) {
            clearPendingCameraPhoto();
        }
    }

    private void submitPhoto(Uri uri, String subject, String grade, Note target, boolean cloud) {
        try {
            String apiKey = cloud ? secureStorage.getApiKey() : null;
            if (cloud && (apiKey == null || apiKey.isEmpty())) {
                toast("Bitte zuerst in Gemini einen API-Schlüssel hinterlegen.");
                return;
            }
            File cameraFile = uri.equals(pendingCameraPhotoUri) ? pendingCameraPhotoFile : null;
            QueuedPhoto input = photoSources.retain(uri, cameraFile);
            if (cameraFile != null) {
                pendingCameraPhotoFile = null;
                pendingCameraPhotoUri = null;
                cameraResultPending = false;
            }
            worksheets.submitPhoto(input, subject, grade, target == null ? null : target.id, apiKey);
        } catch (Exception exception) {
            showError("Das Foto konnte nicht vorbereitet werden. " + usefulMessage(exception));
        } finally {
            clearPendingCameraPhoto(uri);
        }
    }

    private void showPhotoConsent(Uri uri, String subject, String grade) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Foto an Google Gemini senden?")
                .setMessage("Das Foto sowie Fach und Klassenstufe werden für Texterkennung, "
                        + "Zusammenfassung, Stichwörter und passende Quizfragen an Google "
                        + "Gemini übertragen. "
                        + "Vermeide persönliche Schülerdaten. Die Übertragung startet nur "
                        + "nach deiner Bestätigung.")
                .setNegativeButton("Abbrechen",
                        (shown, which) -> clearPendingCameraPhoto(uri))
                .setPositiveButton("Foto senden", (shown, which) -> {
                    if (getApiKeyOrPrompt()) {
                        submitPhoto(uri, subject, grade, null, true);
                    } else {
                        clearPendingCameraPhoto(uri);
                    }
                })
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
    }

    private void requestCloudPhotoText(Note note) {
        if (!canStartOperation() || !getApiKeyOrPrompt()) {
            return;
        }
        int photoCount = note.imageFiles.size();
        new AlertDialog.Builder(this)
                .setTitle(photoCount == 1 ? "Gespeichertes Foto an Gemini senden?"
                        : photoCount + " gespeicherte Fotos an Gemini senden?")
                .setMessage((photoCount == 1 ? "Das Foto sowie "
                        : "Alle " + photoCount + " Fotos dieses Hefteintrags sowie ")
                        + "Fach und Klassenstufe werden an Google Gemini "
                        + "gesendet, um den Text erneut zu erkennen. Bei geändertem Text "
                        + "werden bisherige Analyseergebnisse entfernt. Übungsgruppen bleiben "
                        + "erhalten.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton(photoCount == 1 ? "Foto senden" : "Fotos senden",
                        (dialog, which) -> startCloudPhotoText(note))
                .show();
    }

    private void startCloudPhotoText(Note note) {
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            toast("Bitte den Gemini-Schlüssel einrichten und die Funktion erneut auswählen.");
            return;
        }
        rereadPhoto(note, apiKey);
    }

    private void rereadPhoto(Note note, String apiKey) {
        worksheets.reread(note, apiKey);
    }

    private boolean getApiKeyOrPrompt() {
        try {
            String apiKey = secureStorage.getApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setTitle("Gemini einrichten")
                        .setMessage("Für diese Cloud-Funktion wird ein Gemini-API-Schlüssel "
                                + "benötigt. Nach dem Einrichten musst du die Funktion erneut "
                                + "auswählen und die Übertragung bestätigen.")
                        .setNegativeButton("Abbrechen", null)
                        .setPositiveButton("Schlüssel einrichten",
                                (dialog, which) -> showApiKeyDialog())
                        .show();
                return false;
            }
            return true;
        } catch (Exception exception) {
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return false;
        }
    }

    private void showApiKeyDialog() {
        EditText keyInput = editField("Gemini-API-Schlüssel eingeben");
        keyInput.setSingleLine(true);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        try {
            String currentKey = secureStorage.getApiKey();
            if (currentKey != null) {
                keyInput.setHint("Gespeicherter Schlüssel ist verschlüsselt hinterlegt");
            }
        } catch (Exception exception) {
            showError("Der gespeicherte API-Schlüssel ist nicht mehr lesbar. "
                    + "Er kann neu gespeichert werden. " + exception.getMessage());
        }
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(8), dp(24), 0);
        container.addView(keyInput);
        TextView explanation = text(
                "Der Schlüssel wird mit Android Keystore verschlüsselt auf diesem Gerät "
                        + "gespeichert und nur direkt für Google Gemini verwendet. Fotos und "
                        + "erkannte Texte werden ausschließlich nach deiner Bestätigung über "
                        + "das Internet gesendet. Google verarbeitet übermittelte Inhalte "
                        + "nach den geltenden Google-Regeln. Verwende "
                        + "einen für die Gemini API eingeschränkten Schlüssel. "
                        + "Gemini-Schlüssel sind für mobile Apps nicht gegen Reverse "
                        + "Engineering geschützt.",
                12, MUTED, false);
        explanation.setPadding(0, dp(12), 0, 0);
        container.addView(explanation);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Gemini API-Schlüssel")
                .setView(container)
                .setNegativeButton("Abbrechen", null)
                .setNeutralButton("Schlüssel löschen", null)
                .setPositiveButton("Verschlüsselt speichern", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                try {
                    secureStorage.setApiKey(null);
                    keyInput.setText("");
                    toast("API-Schlüssel von diesem Gerät entfernt.");
                    dialog.dismiss();
                } catch (Exception exception) {
                    showError("API-Schlüssel konnte nicht gelöscht werden. "
                            + usefulMessage(exception));
                }
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String key = keyInput.getText().toString().trim();
                if (key.isEmpty()) {
                    toast("Bitte einen Gemini-API-Schlüssel eingeben.");
                    return;
                }
                try {
                    secureStorage.setApiKey(key);
                    keyInput.setText("");
                    toast("API-Schlüssel sicher auf diesem Gerät gespeichert.");
                    dialog.dismiss();
                } catch (Exception exception) {
                    showError("API-Schlüssel konnte nicht verschlüsselt gespeichert werden. "
                            + usefulMessage(exception));
                }
            });
        });
        dialog.show();
    }

    private void generateExercises(Note note) {
        if (!canStartOperation()) {
            return;
        }
        if (!QuestionExtraction.supportsLocalModel()) {
            showExerciseModeDialog(note, QuestionModelStatus.UNAVAILABLE, null);
            return;
        }
        QuestionExtraction.checkStatus(executor, (status, error) -> postToScreen(() -> {
            localQuestionModelStatus = error == null ? status : null;
            showExerciseModeDialog(note, status, error);
        }));
    }

    private void showExerciseModeDialog(Note note, QuestionModelStatus status, Exception error) {
        String message = "Wie möchtest du die Aufgaben erstellen?";
        if (error != null) {
            message = "Der Status der lokalen KI konnte nicht geprüft werden. "
                    + usefulMessage(error);
        } else if (status == QuestionModelStatus.UNAVAILABLE) {
            message = "Lokale KI ist nicht verfügbar.";
        } else if (status == QuestionModelStatus.DOWNLOADING) {
            message = "Das lokale KI-Modell wird bereits geladen.";
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Übungsaufgaben erstellen")
                .setMessage(message)
                .setNegativeButton("Abbrechen", null)
                .setNeutralButton("Lokal", (ignored, which) -> showExerciseSettings(note, true))
                .setPositiveButton("Mit Gemini", (ignored, which) -> showExerciseSettings(note, false))
                .show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(
                status == QuestionModelStatus.AVAILABLE
                        || status == QuestionModelStatus.DOWNLOADABLE);
    }

    private void showExerciseSettings(Note note, boolean local) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(12), dp(24), dp(8));

        String questionRange = ExerciseGeneration.Settings.MIN_QUESTIONS + " bis "
                + ExerciseGeneration.Settings.MAX_QUESTIONS;
        TextView questionLabel = text("Anzahl der Fragen (" + questionRange + ")", 16, TEXT, false);
        EditText questions = editField(null);
        questions.setId(View.generateViewId());
        questions.setSingleLine(true);
        questions.setInputType(InputType.TYPE_CLASS_NUMBER);
        questions.setText(String.valueOf(ExerciseGeneration.Settings.DEFAULT_QUESTIONS));
        questions.setSelectAllOnFocus(true);
        questionLabel.setLabelFor(questions.getId());
        form.addView(questionLabel);
        form.addView(questions);

        int minOptions = ExerciseGeneration.Settings.MIN_OPTIONS;
        int defaultOptions = ExerciseGeneration.Settings.DEFAULT_OPTIONS;
        String optionLabel = "Antwortoptionen je Frage: ";
        TextView optionValue = text(optionLabel + defaultOptions, 16, TEXT, false);
        optionValue.setPadding(0, dp(12), 0, 0);
        SeekBar options = new SeekBar(this);
        options.setId(View.generateViewId());
        optionValue.setLabelFor(options.getId());
        options.setMax(ExerciseGeneration.Settings.MAX_OPTIONS - minOptions);
        options.setProgress(defaultOptions - minOptions);
        options.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                optionValue.setText(optionLabel + (minOptions + progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) { }

            @Override
            public void onStopTrackingTouch(SeekBar bar) { }
        });
        form.addView(optionValue);
        form.addView(options);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Übungsaufgaben · " + note.subject)
                .setView(scroll)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Aufgaben erstellen", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    ExerciseGeneration.Settings settings;
                    try {
                        settings = new ExerciseGeneration.Settings(
                                Integer.parseInt(questions.getText().toString().trim()),
                                minOptions + options.getProgress());
                    } catch (IllegalArgumentException exception) {
                        questions.requestFocus();
                        questions.setError("Gib eine Anzahl von " + questionRange + " ein.");
                        return;
                    }
                    dialog.dismiss();
                    if (local) {
                        startLocalExerciseGeneration(note, settings);
                    } else {
                        startExerciseGeneration(note, settings);
                    }
                }));
        dialog.show();
    }

    private void startExerciseGeneration(Note note, ExerciseGeneration.Settings settings) {
        if (!canStartOperation()) {
            return;
        }
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            showApiKeyDialog();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Lernstoff an Gemini übermitteln?")
                .setMessage("Erkannter Text, Fach, Klassenstufe und die gewählten Anzahlen ("
                        + settings.label() + ") werden für die Übungserstellung an Google Gemini "
                        + "gesendet. "
                        + "Das Foto wird nicht übertragen.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Aufgaben erstellen", (dialog, which) ->
                        worksheets.exercises(note, settings, apiKey, false))
                .show();
    }

    private void startLocalExerciseGeneration(Note note, ExerciseGeneration.Settings settings) {
        if (localQuestionModelStatus == QuestionModelStatus.DOWNLOADABLE) {
            confirmLocalModelDownload(() -> worksheets.exercises(note, settings, null, true));
        } else {
            worksheets.exercises(note, settings, null, false);
        }
    }

    private void startQuiz(Note note) {
        if (note.quizQuestions.isEmpty()) {
            showError("Für diesen Hefteintrag ist kein automatisch erzeugtes Quiz vorhanden.");
            return;
        }
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            showApiKeyDialog();
            return;
        }
        QuizSession session = new QuizSession(note.quizQuestions);
        new AlertDialog.Builder(this)
                .setTitle("Quiz starten?")
                .setMessage("Multiple-Choice-Antworten werden lokal geprüft. Für die "
                        + "Bewertung der Freitextantworten werden Frage, deine Antwort und "
                        + "Musterantwort an Google Gemini gesendet. Diese Zustimmung gilt nur "
                        + "für dieses Quiz.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Zustimmen und starten", (dialog, which) -> {
                    session.grantFreeTextConsent();
                    synchronized (retainedQuizState) {
                        retainedQuizState.exerciseScreen = null;
                        retainedQuizState.exerciseIndex = -1;
                        retainedQuizState.quizReturnsToList = true;
                        retainedQuizState.noteId = note.id;
                        retainedQuizState.session = session;
                        retainedQuizState.screen = QuizScreen.QUESTION;
                        retainedQuizState.draftResponse = "";
                        retainedQuizState.feedback = null;
                        retainedQuizState.error = null;
                    }
                    showQuizQuestion(note, session, apiKey, "");
                })
                .show();
    }

    private void restoreRetainedQuiz() {
        String noteId;
        QuizSession session;
        QuizScreen screen;
        String draftResponse;
        QuizSession.AnswerResult feedback;
        String error;
        boolean returnsToList;
        synchronized (retainedQuizState) {
            if (retainedQuizState.exerciseScreen != null) {
                restoreExerciseScreen();
                return;
            }
            noteId = retainedQuizState.noteId;
            session = retainedQuizState.session;
            screen = retainedQuizState.screen;
            draftResponse = retainedQuizState.draftResponse;
            feedback = retainedQuizState.feedback;
            error = retainedQuizState.error;
            returnsToList = retainedQuizState.quizReturnsToList;
        }
        if (noteId == null || session == null || screen == null) {
            return;
        }
        Note note = null;
        for (Note candidate : noteRepository.snapshot()) {
            if (candidate.id.equals(noteId)) {
                note = candidate;
                break;
            }
        }
        if (note == null) {
            clearRetainedQuiz();
            return;
        }
        if (returnsToList) {
            renderExerciseList(note.id);
        }
        if (screen == QuizScreen.GRADING) {
            showProgress("Antwort wird bewertet …");
            return;
        }
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            finishQuiz();
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            finishQuiz();
            showError("Der Gemini-Schlüssel fehlt. Bitte richte ihn erneut ein.");
            return;
        }
        if (screen == QuizScreen.QUESTION) {
            showQuizQuestion(note, session, apiKey, draftResponse);
        } else if (screen == QuizScreen.FEEDBACK && feedback != null) {
            showQuizFeedback(note, session, feedback, apiKey);
        } else if (screen == QuizScreen.ERROR) {
            showQuizRetryDialog(note, session, apiKey, draftResponse, error);
        }
    }

    private void showQuizQuestion(Note note, QuizSession session, String apiKey,
                                  String draftResponse) {
        if (session.isComplete()) {
            showQuizSummary(session);
            return;
        }
        synchronized (retainedQuizState) {
            retainedQuizState.noteId = note.id;
            retainedQuizState.session = session;
            retainedQuizState.screen = QuizScreen.QUESTION;
            retainedQuizState.draftResponse = draftResponse;
            retainedQuizState.feedback = null;
            retainedQuizState.error = null;
        }
        QuizQuestion question = session.currentQuestion();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(8));
        content.addView(text(question.prompt, 16, TEXT, true));

        final RadioGroup choices;
        final EditText response;
        if (question.type == QuizQuestion.Type.MULTIPLE_CHOICE) {
            choices = new RadioGroup(this);
            choices.setOrientation(LinearLayout.VERTICAL);
            for (String option : question.options) {
                RadioButton choice = new RadioButton(this);
                choice.setId(View.generateViewId());
                choice.setText(option);
                choices.addView(choice);
                if (option.equals(draftResponse)) {
                    choices.check(choice.getId());
                }
            }
            choices.setOnCheckedChangeListener((group, checkedId) -> {
                RadioButton selected = group.findViewById(checkedId);
                synchronized (retainedQuizState) {
                    retainedQuizState.draftResponse = selected == null
                            ? "" : selected.getText().toString();
                }
            });
            response = null;
            content.addView(choices);
        } else {
            choices = null;
            response = editField("Deine Antwort");
            response.setMinLines(2);
            response.setMaxLines(5);
            response.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            response.setText(draftResponse);
            response.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence value, int start, int count,
                                              int after) {
                }

                @Override
                public void onTextChanged(CharSequence value, int start, int before, int count) {
                    synchronized (retainedQuizState) {
                        retainedQuizState.draftResponse = value.toString();
                    }
                }

                @Override
                public void afterTextChanged(android.text.Editable value) {
                }
            });
            content.addView(response);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Quiz · " + note.subject)
                .setMessage("Frage " + session.currentQuestionNumber()
                        + " von " + session.questionCount())
                .setView(scroll)
                .setNegativeButton("Quiz beenden",
                        (ignored, which) -> finishQuiz())
                .setPositiveButton(question.type == QuizQuestion.Type.MULTIPLE_CHOICE
                        ? "Antwort prüfen" : "Antwort bewerten", null)
                .create();
        dialog.setOnCancelListener(ignored -> {
            if (!isChangingConfigurations()) {
                finishQuiz();
            }
        });
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    if (question.type == QuizQuestion.Type.MULTIPLE_CHOICE) {
                        int selectedId = choices.getCheckedRadioButtonId();
                        if (selectedId == View.NO_ID) {
                            toast("Bitte wähle eine Antwort aus.");
                            return;
                        }
                        RadioButton selected = choices.findViewById(selectedId);
                        QuizSession.AnswerResult result = session.answerMultipleChoice(
                                selected.getText().toString());
                        dialog.dismiss();
                        showQuizFeedback(note, session, result, apiKey);
                    } else {
                        String answer = response.getText().toString().trim();
                        if (answer.isEmpty()) {
                            toast("Bitte gib eine Antwort ein.");
                            return;
                        }
                        dialog.dismiss();
                        gradeFreeTextAnswer(note, session, apiKey, answer);
                    }
                }));
        dialog.show();
    }

    private void gradeFreeTextAnswer(Note note, QuizSession session, String apiKey,
                                     String response) {
        if (!showProgress("Antwort wird bewertet …")) {
            return;
        }
        RetainedQuizState state = retainedQuizState;
        synchronized (state) {
            state.noteId = note.id;
            state.session = session;
            state.screen = QuizScreen.GRADING;
            state.draftResponse = response;
            state.feedback = null;
            state.error = null;
        }
        state.quizExecutor.execute(() -> {
            try {
                QuizSession.AnswerResult result = session.answerFreeText(response,
                        (question, answer) ->
                                GeminiClient.gradeFreeTextAnswer(question, answer, apiKey));
                synchronized (state) {
                    state.screen = QuizScreen.FEEDBACK;
                    state.feedback = result;
                    state.draftResponse = "";
                    state.error = null;
                }
            } catch (Exception exception) {
                synchronized (state) {
                    state.screen = QuizScreen.ERROR;
                    state.feedback = null;
                    state.draftResponse = response;
                    state.error = usefulMessage(exception);
                }
            }
            dispatchQuizUiUpdate(state);
        });
    }

    private void showQuizRetryDialog(Note note, QuizSession session, String apiKey,
                                    String response, String error) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Antwort konnte nicht bewertet werden")
                .setMessage(error)
                .setNegativeButton("Quiz beenden",
                        (ignored, which) -> finishQuiz())
                .setPositiveButton("Erneut versuchen", (ignored, which) ->
                        gradeFreeTextAnswer(note, session, apiKey, response))
                .create();
        dialog.setOnCancelListener(ignored -> {
            if (!isChangingConfigurations()) {
                finishQuiz();
            }
        });
        dialog.show();
    }

    private void showQuizFeedback(Note note, QuizSession session,
                                  QuizSession.AnswerResult result, String apiKey) {
        synchronized (retainedQuizState) {
            retainedQuizState.noteId = note.id;
            retainedQuizState.session = session;
            retainedQuizState.screen = QuizScreen.FEEDBACK;
            retainedQuizState.draftResponse = "";
            retainedQuizState.feedback = result;
            retainedQuizState.error = null;
        }
        String title;
        switch (result.grade) {
            case CORRECT:
                title = "Richtig!";
                break;
            case PARTIAL:
                title = "Teilweise richtig";
                break;
            default:
                title = "Noch nicht richtig";
                break;
        }
        String message = result.feedback + "\n\nMusterantwort: " + result.question.answer;
        if (result.question.type == QuizQuestion.Type.FREE_TEXT) {
            message += "\n\nErklärung: " + result.question.explanation;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(session.hasNextQuestion()
                        ? "Nächste Frage" : "Ergebnis anzeigen", (ignored, which) -> {
                    synchronized (retainedQuizState) {
                        retainedQuizState.feedback = null;
                    }
                    session.advance();
                    if (session.isComplete()) {
                        showQuizSummary(session);
                    } else {
                        showQuizQuestion(note, session, apiKey, "");
                    }
                })
                .create();
        dialog.setOnCancelListener(ignored -> {
            if (!isChangingConfigurations()) {
                finishQuiz();
            }
        });
        dialog.show();
    }

    private void showQuizSummary(QuizSession session) {
        finishQuiz();
        StringBuilder summary = new StringBuilder()
                .append("Richtig: ")
                .append(session.correctCount())
                .append(" von ")
                .append(session.questionCount())
                .append("\nTeilweise richtig: ")
                .append(session.partialCount())
                .append("\n\n");
        List<QuizSession.AnswerResult> results = session.results();
        for (int i = 0; i < results.size(); i++) {
            QuizSession.AnswerResult result = results.get(i);
            summary.append(i + 1)
                    .append(". ")
                    .append(result.question.prompt)
                    .append("\nDeine Antwort: ")
                    .append(result.response)
                    .append("\nMusterantwort: ")
                    .append(result.question.answer)
                    .append("\n\n");
        }
        showContentDialog("Quiz abgeschlossen", summary.toString().trim());
    }

    private void finishQuiz() {
        String noteId;
        boolean returnsToList;
        synchronized (retainedQuizState) {
            noteId = retainedQuizState.noteId;
            returnsToList = retainedQuizState.quizReturnsToList;
            retainedQuizState.clearQuiz();
        }
        Note note = returnsToList ? findNote(noteId) : null;
        if (note != null) {
            showExerciseList(note);
        }
    }

    private void clearRetainedQuiz() {
        synchronized (retainedQuizState) {
            retainedQuizState.clearQuiz();
        }
    }

    private static void dispatchQuizUiUpdate(RetainedQuizState state) {
        MainActivity target;
        synchronized (state) {
            target = state.activity;
        }
        if (target == null || target.isFinishing() || target.isDestroyed()) {
            return;
        }
        target.runOnUiThread(() -> {
            synchronized (state) {
                if (state.activity != target) {
                    return;
                }
            }
            if (target.isFinishing() || target.isDestroyed()) {
                return;
            }
            target.hideProgress();
            target.restoreRetainedQuiz();
        });
    }

    private void renderNotes() {
        if (noteList == null) {
            return;
        }
        noteList.removeAllViews();
        List<Note> notes = noteRepository.snapshot();
        visibleNotes = notes;
        if (notes.isEmpty()) {
            openSubjectKey = null;
            setExerciseBackEnabled(false);
            TextView empty = text(
                    "Noch keine Hefteinträge. Füge ein Foto hinzu und ordne es "
                            + "einem Fach und einer Klassenstufe zu.",
                    14, MUTED, false);
            empty.setPadding(dp(16), dp(18), dp(16), dp(18));
            empty.setBackground(rounded(Color.WHITE, dp(14)));
            noteList.addView(empty);
            return;
        }
        if (openSubjectKey != null) {
            SubjectGroups.Group open = null;
            for (SubjectGroups.Group group : SubjectGroups.group(notes)) {
                if (group.key.equals(openSubjectKey)) {
                    open = group;
                }
            }
            if (open == null) {
                openSubjectKey = null;
            } else {
                setExerciseBackEnabled(true);
                Button back = button("← Alle Fächer", Color.WHITE, BLUE);
                back.setOnClickListener(view -> {
                    openSubjectKey = null;
                    renderNotes();
                });
                noteList.addView(back, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
                TextView heading = text(open.displayName, 22, TEXT, true);
                heading.setPadding(0, dp(14), 0, dp(10));
                noteList.addView(heading);
                for (Note note : open.notes) {
                    renderNoteCard(note);
                }
                return;
            }
        }
        setExerciseBackEnabled(false);
        for (SubjectGroups.Group group : SubjectGroups.group(notes)) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(16), dp(16), dp(16));
            card.setBackground(rounded(Color.WHITE, dp(16)));
            card.setOnClickListener(view -> {
                openSubjectKey = group.key;
                renderNotes();
            });
            card.addView(text(group.displayName, 18, TEXT, true));
            int count = group.notes.size();
            TextView countText = text(count == 1 ? "1 Hefteintrag" : count + " Hefteinträge",
                    12, MUTED, false);
            countText.setPadding(0, dp(4), 0, 0);
            card.addView(countText);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(12);
            noteList.addView(card, params);
        }
    }

    private void renderNoteCard(Note note) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackground(rounded(Color.WHITE, dp(16)));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        noteList.addView(card, cardParams);

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleArea = new LinearLayout(this);
        // Wrap-content row lets the pen sit right after short captions while long captions wrap.
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(note.caption, 18, TEXT, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageButton edit = iconButton(R.drawable.ic_edit, "Bezeichnung bearbeiten", MUTED,
                Color.TRANSPARENT);
        titleRow.addView(edit, new LinearLayout.LayoutParams(dp(36), dp(36)));
        edit.setOnClickListener(view -> showCaptionDialog(note));
        titleArea.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        heading.addView(titleArea, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageButton add = iconButton(R.drawable.ic_add, "Foto hinzufügen", BLUE,
                Color.rgb(234, 239, 250));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        addParams.setMarginStart(dp(8));
        heading.addView(add, addParams);
        add.setOnClickListener(view -> requestAppendPhoto(note));
        ImageButton delete = iconButton(R.drawable.ic_delete, "Hefteintrag löschen",
                Color.rgb(161, 52, 51), Color.rgb(249, 239, 238));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        deleteParams.setMarginStart(dp(8));
        heading.addView(delete, deleteParams);
        delete.setOnClickListener(view -> confirmDelete(note));
        card.addView(heading);

        TextView metadata = text(note.subject + " · Klasse " + note.grade + " · "
                + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.GERMANY)
                .format(new Date(note.createdAt)), 12, MUTED, false);
        metadata.setPadding(0, dp(4), 0, dp(10));
        card.addView(metadata);

        if (note.imageFiles.size() == 1) {
            card.addView(notePhoto(note.imageFiles.get(0), 1, 1), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        } else {
            HorizontalScrollView strip = new HorizontalScrollView(this);
            strip.setHorizontalScrollBarEnabled(false);
            LinearLayout photos = new LinearLayout(this);
            photos.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < note.imageFiles.size(); i++) {
                LinearLayout.LayoutParams photoParams =
                        new LinearLayout.LayoutParams(dp(200), dp(150));
                if (i > 0) {
                    photoParams.setMarginStart(dp(8));
                }
                photos.addView(notePhoto(note.imageFiles.get(i), i + 1, note.imageFiles.size()),
                        photoParams);
            }
            strip.addView(photos);
            card.addView(strip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        }

        if (!note.summary.isEmpty()) {
            TextView summary = text(note.summary, 14, TEXT, false);
            summary.setPadding(0, dp(10), 0, dp(4));
            card.addView(summary);
        }
        if (!note.keywords.isEmpty()) {
            TextView keywords = text(note.keywords, 12, BLUE, true);
            keywords.setPadding(0, dp(4), 0, dp(8));
            card.addView(keywords);
        }
        TextView showText = clickableText("Erkannten Text anzeigen",
                view -> showRecognizedText(note));
        showText.setPadding(0, dp(8), 0, 0);
        card.addView(showText);

        int groupCount = note.exercises.size() + (note.quizQuestions.isEmpty() ? 0 : 1);
        Button groups = button("Übungsgruppen ansehen · " + groupCount, BLUE, Color.WHITE);
        groups.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        groups.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams groupsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        groupsParams.topMargin = dp(14);
        card.addView(groups, groupsParams);
        groups.setOnClickListener(view -> showExerciseList(note));
        if (note.id.equals(focusedNoteId)) {
            focusedNoteId = null;
            ScrollView scroll = notesScroll;
            card.post(() -> {
                if (card.isAttachedToWindow() && visibleScroll == scroll) {
                    Rect bounds = new Rect();
                    card.getDrawingRect(bounds);
                    scroll.offsetDescendantRectToMyCoords(card, bounds);
                    scroll.scrollTo(0, bounds.top);
                    card.announceForAccessibility(note.caption);
                }
            });
        }
    }

    private View notePhoto(String imageFile, int position, int count) {
        try {
            ImageView photo = new ImageView(this);
            photo.setImageBitmap(readStoredThumbnail(imageFile));
            photo.setContentDescription(count == 1
                    ? "Verschlüsselt gespeichertes Hefteintragsfoto"
                    : "Hefteintragsfoto " + position + " von " + count);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setBackground(rounded(BACKGROUND, dp(10)));
            photo.setClipToOutline(true);
            return photo;
        } catch (Exception exception) {
            TextView missing = text("Foto konnte nicht entschlüsselt werden. "
                    + usefulMessage(exception), 12, MUTED, false);
            missing.setPadding(dp(10), dp(10), dp(10), dp(10));
            missing.setBackground(rounded(BACKGROUND, dp(10)));
            return missing;
        }
    }

    private Note findNote(String id) {
        return NoteRepository.findNote(noteRepository.snapshot(), id);
    }

    private LinearLayout exercisePage(String title, Runnable back) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(22);
        page.setPadding(padding, dp(24), padding, dp(32));
        Button backButton = button("← Zurück", Color.WHITE, BLUE);
        page.addView(backButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        backButton.setOnClickListener(view -> back.run());
        TextView heading = text(title, 24, TEXT, true);
        heading.setPadding(0, dp(20), 0, dp(16));
        page.addView(heading);
        scroll.addView(page);
        setScreen(scroll);
        setExerciseBackEnabled(true);
        return page;
    }

    private void showExerciseList(Note note) {
        synchronized (retainedQuizState) {
            retainedQuizState.clearQuiz();
            retainedQuizState.noteId = note.id;
            retainedQuizState.exerciseScreen = ExerciseScreen.LIST;
        }
        renderExerciseList(note.id);
    }

    private void renderExerciseList(String noteId) {
        List<Note> snapshot = noteRepository.snapshot();
        Note note = NoteRepository.findNote(snapshot, noteId);
        if (note == null) {
            clearRetainedQuiz();
            buildScreen();
            renderNotes();
            return;
        }
        visibleNotes = snapshot;
        LinearLayout page = exercisePage("Übungsgruppen · " + note.subject, () -> {
            clearRetainedQuiz();
            buildScreen();
            renderNotes();
        });
        if (note.exercises.isEmpty() && note.quizQuestions.isEmpty()) {
            page.addView(text("Noch keine Übungsgruppen vorhanden.", 16, MUTED, false));
        }
        if (!note.quizQuestions.isEmpty()) {
            Button quiz = button("Quiz aus der Analyse · " + note.quizQuestions.size()
                    + " Fragen", Color.WHITE, BLUE);
            LinearLayout.LayoutParams quizParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            quizParams.bottomMargin = dp(10);
            page.addView(quiz, quizParams);
            quiz.setOnClickListener(view -> startQuiz(note));
        }
        for (int i = note.exercises.size() - 1; i >= 0; i--) {
            final int index = i;
            Note.Exercise exercise = note.exercises.get(i);
            String date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                    Locale.GERMANY).format(new Date(exercise.createdAt));
            Button group = button("Lauf " + (i + 1) + " · " + date + " · " + exercise.prompt
                    + (exercise.isInteractive() ? "" : " · Text"), Color.WHITE, BLUE);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(10);
            page.addView(group, params);
            group.setOnClickListener(view -> {
                if (exercise.isInteractive()) {
                    startExerciseRun(note, exercise);
                } else {
                    showLegacyExercise(note, index);
                }
            });
        }
        Button create = button("Übungsaufgaben erstellen", BLUE, Color.WHITE);
        page.addView(create, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        create.setOnClickListener(view -> generateExercises(note));
    }

    private void showLegacyExercise(Note note, int index) {
        synchronized (retainedQuizState) {
            retainedQuizState.noteId = note.id;
            retainedQuizState.exerciseScreen = ExerciseScreen.LEGACY;
            retainedQuizState.exerciseIndex = index;
        }
        LinearLayout page = exercisePage("Übungsaufgaben · " + note.subject,
                () -> showExerciseList(note));
        page.addView(text(note.exercises.get(index).text, 16, TEXT, false));
    }

    private void startExerciseRun(Note note, Note.Exercise exercise) {
        QuizSession session = new QuizSession(exercise.quizQuestions);
        if (!session.hasFreeTextQuestions()) {
            openExerciseSession(note, session, "");
            return;
        }
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            showApiKeyDialog();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Übungsgruppe starten?")
                .setMessage("Multiple-Choice-Antworten werden lokal geprüft. Für die "
                        + "Freitextbewertung werden Frage, Musterantwort und deine Antwort "
                        + "an Google Gemini gesendet. Die Zustimmung gilt nur für diesen Lauf.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Zustimmen und starten", (dialog, which) -> {
                    session.grantFreeTextConsent();
                    openExerciseSession(note, session, apiKey);
                }).show();
    }

    private void openExerciseSession(Note note, QuizSession session, String apiKey) {
        synchronized (retainedQuizState) {
            retainedQuizState.noteId = note.id;
            retainedQuizState.session = session;
            retainedQuizState.draftResponse = "";
            retainedQuizState.exerciseScreen = ExerciseScreen.QUESTION;
        }
        showExerciseQuestion(note, session, apiKey, "");
    }

    private void showExerciseQuestion(Note note, QuizSession session, String apiKey,
                                      String draft) {
        synchronized (retainedQuizState) {
            retainedQuizState.exerciseScreen = ExerciseScreen.QUESTION;
            retainedQuizState.draftResponse = draft;
            retainedQuizState.feedback = null;
            retainedQuizState.error = null;
        }
        QuizQuestion question = session.currentQuestion();
        LinearLayout page = exercisePage("Frage " + session.currentQuestionNumber()
                + " von " + session.questionCount(), () -> showExerciseList(note));
        page.addView(text(question.prompt, 18, TEXT, true));
        final RadioGroup choices;
        final EditText response;
        if (question.type == QuizQuestion.Type.MULTIPLE_CHOICE) {
            choices = new RadioGroup(this);
            choices.setOrientation(LinearLayout.VERTICAL);
            for (String option : question.options) {
                RadioButton choice = new RadioButton(this);
                choice.setId(View.generateViewId());
                choice.setText(option);
                choices.addView(choice);
                if (option.equals(draft)) {
                    choices.check(choice.getId());
                }
            }
            choices.setOnCheckedChangeListener((group, checkedId) -> {
                RadioButton selected = group.findViewById(checkedId);
                synchronized (retainedQuizState) {
                    retainedQuizState.draftResponse = selected == null
                            ? "" : selected.getText().toString();
                }
            });
            page.addView(choices);
            response = null;
        } else {
            choices = null;
            response = editField("Deine Antwort");
            response.setMinLines(2);
            response.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            response.setText(draft);
            response.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence value, int start, int count,
                                              int after) { }
                @Override
                public void onTextChanged(CharSequence value, int start, int before, int count) {
                    synchronized (retainedQuizState) {
                        retainedQuizState.draftResponse = value.toString();
                    }
                }
                @Override
                public void afterTextChanged(android.text.Editable value) { }
            });
            page.addView(response);
        }
        Button submit = button("Antwort prüfen", BLUE, Color.WHITE);
        page.addView(submit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        submit.setOnClickListener(view -> {
            if (choices != null) {
                RadioButton selected = choices.findViewById(choices.getCheckedRadioButtonId());
                if (selected == null) {
                    toast("Bitte wähle eine Antwort aus.");
                    return;
                }
                showExerciseFeedback(note, session,
                        session.answerMultipleChoice(selected.getText().toString()), apiKey);
            } else {
                String answer = response.getText().toString().trim();
                if (answer.isEmpty()) {
                    toast("Bitte gib eine Antwort ein.");
                    return;
                }
                gradeExerciseAnswer(note, session, apiKey, answer);
            }
        });
    }

    private void gradeExerciseAnswer(Note note, QuizSession session, String apiKey, String answer) {
        RetainedQuizState state = retainedQuizState;
        synchronized (state) {
            state.exerciseScreen = ExerciseScreen.GRADING;
            state.draftResponse = answer;
        }
        showExerciseGrading(note);
        state.quizExecutor.execute(() -> {
            QuizSession.AnswerResult result = null;
            String error = null;
            try {
                result = session.answerFreeText(answer, (question, value) ->
                        GeminiClient.gradeFreeTextAnswer(question, value, apiKey));
            } catch (Exception exception) {
                error = usefulMessage(exception);
            }
            synchronized (state) {
                if (state.session != session || state.exerciseScreen != ExerciseScreen.GRADING) {
                    return;
                }
                state.feedback = result;
                state.error = error;
                state.exerciseScreen = error == null
                        ? ExerciseScreen.FEEDBACK : ExerciseScreen.ERROR;
            }
            dispatchQuizUiUpdate(state);
        });
    }

    private void showExerciseGrading(Note note) {
        LinearLayout page = exercisePage("Antwort wird bewertet …", () -> showExerciseList(note));
        page.addView(new ProgressBar(this));
    }

    private void showExerciseFeedback(Note note, QuizSession session,
                                      QuizSession.AnswerResult result, String apiKey) {
        synchronized (retainedQuizState) {
            retainedQuizState.exerciseScreen = ExerciseScreen.FEEDBACK;
            retainedQuizState.feedback = result;
        }
        String title = result.grade == QuizSession.Grade.CORRECT ? "Richtig!"
                : result.grade == QuizSession.Grade.PARTIAL ? "Teilweise richtig"
                : "Noch nicht richtig";
        LinearLayout page = exercisePage(title, () -> showExerciseList(note));
        String message = result.feedback + "\n\nMusterantwort: " + result.question.answer;
        if (result.question.type == QuizQuestion.Type.FREE_TEXT) {
            message += "\n\nErklärung: " + result.question.explanation;
        }
        page.addView(text(message, 16, TEXT, false));
        Button next = button(session.hasNextQuestion() ? "Nächste Frage" : "Ergebnis anzeigen",
                BLUE, Color.WHITE);
        page.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        next.setOnClickListener(view -> {
            session.advance();
            if (session.isComplete()) {
                showExerciseSummary(note, session);
            } else {
                showExerciseQuestion(note, session, apiKey, "");
            }
        });
    }

    private void showExerciseSummary(Note note, QuizSession session) {
        synchronized (retainedQuizState) {
            retainedQuizState.exerciseScreen = ExerciseScreen.SUMMARY;
        }
        LinearLayout page = exercisePage("Übung abgeschlossen", () -> showExerciseList(note));
        StringBuilder summary = new StringBuilder("Richtig: ").append(session.correctCount())
                .append(" von ").append(session.questionCount())
                .append("\nTeilweise richtig: ").append(session.partialCount());
        for (QuizSession.AnswerResult result : session.results()) {
            summary.append("\n\n").append(result.question.prompt)
                    .append("\nDeine Antwort: ").append(result.response)
                    .append("\nMusterantwort: ").append(result.question.answer);
        }
        page.addView(text(summary.toString(), 16, TEXT, false));
        Button back = button("Zur Gruppenliste", BLUE, Color.WHITE);
        page.addView(back);
        back.setOnClickListener(view -> showExerciseList(note));
    }

    private void restoreExerciseScreen() {
        Note note = findNote(retainedQuizState.noteId);
        ExerciseScreen screen = retainedQuizState.exerciseScreen;
        QuizSession session = retainedQuizState.session;
        if (note == null) {
            clearRetainedQuiz();
            return;
        }
        if (screen == ExerciseScreen.LIST) {
            showExerciseList(note);
        } else if (screen == ExerciseScreen.LEGACY) {
            if (retainedQuizState.exerciseIndex < 0
                    || retainedQuizState.exerciseIndex >= note.exercises.size()) {
                showExerciseList(note);
            } else {
                showLegacyExercise(note, retainedQuizState.exerciseIndex);
            }
        } else if (screen == ExerciseScreen.GRADING) {
            showExerciseGrading(note);
        } else if (session == null) {
            showExerciseList(note);
        } else if (screen == ExerciseScreen.SUMMARY) {
            showExerciseSummary(note, session);
        } else {
            final String apiKey;
            try {
                apiKey = session.hasFreeTextQuestions() ? secureStorage.getApiKey() : "";
            } catch (Exception exception) {
                showExerciseList(note);
                showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                        + usefulMessage(exception));
                return;
            }
            if (session.hasFreeTextQuestions() && (apiKey == null || apiKey.isEmpty())) {
                showExerciseList(note);
                showError("Der Gemini-Schlüssel fehlt. Bitte richte ihn erneut ein.");
            } else if (screen == ExerciseScreen.QUESTION) {
                showExerciseQuestion(note, session, apiKey, retainedQuizState.draftResponse);
            } else if (screen == ExerciseScreen.FEEDBACK) {
                showExerciseFeedback(note, session, retainedQuizState.feedback, apiKey);
            } else if (screen == ExerciseScreen.ERROR) {
                LinearLayout page = exercisePage("Bewertung fehlgeschlagen",
                        () -> showExerciseList(note));
                page.addView(text(retainedQuizState.error, 16, TEXT, false));
                String response = retainedQuizState.draftResponse;
                Button retry = button("Erneut versuchen", BLUE, Color.WHITE);
                page.addView(retry);
                retry.setOnClickListener(view -> gradeExerciseAnswer(note, session, apiKey,
                        response));
            }
        }
    }

    private String questionStatusText(Note note) {
        if (note.hasCompletedQuestionExtraction()) {
            if (note.questions.isEmpty()) {
                return "Keine Fragen oder Arbeitsaufträge gefunden · "
                        + questionSourceLabel(note.questionExtractionSource);
            }
            return note.questions.size() + " Fragen oder Arbeitsaufträge · "
                    + questionSourceLabel(note.questionExtractionSource);
        }
        if (Note.QUESTION_STATUS_ERROR.equals(note.questionExtractionStatus)) {
            return "Die letzte Fragenextraktion ist fehlgeschlagen.";
        }
        return "Noch keine Fragen oder Arbeitsaufträge extrahiert.";
    }

    private String questionSourceLabel(String source) {
        return "cloud".equals(source) ? "Google Gemini" : "lokal";
    }

    private String localQuestionModelReadiness() {
        if (!QuestionExtraction.supportsLocalModel()) {
            return "Für lokale Fragenextraktion benötigst du die Nano-App.";
        }
        if (localQuestionModelStatus == QuestionModelStatus.DOWNLOADABLE) {
            return "Das lokale KI-Modell muss noch geladen werden.";
        }
        if (localQuestionModelStatus == QuestionModelStatus.DOWNLOADING) {
            return "Das lokale KI-Modell wird bereits geladen.";
        }
        if (localQuestionModelStatus == QuestionModelStatus.UNAVAILABLE) {
            return "Lokale KI ist auf diesem Gerät nicht verfügbar.";
        }
        return null;
    }

    private void confirmLocalModelDownload(Runnable onReady) {
        new AlertDialog.Builder(this)
                .setTitle("Lokale KI laden?")
                .setMessage("Das Gemini-Nano-Modell wird von Google auf dieses "
                        + "Gerät geladen. Dafür werden keine Fotos oder "
                        + "Hefteinträge übertragen.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Modell laden", (dialog, which) -> onReady.run())
                .show();
    }

    private void showCaptionDialog(Note note) {
        if (!canStartOperation()) {
            return;
        }
        EditText field = editField("Bezeichnung");
        field.setText(note.caption);
        field.setSelection(field.getText().length());
        field.setSingleLine(true);
        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), dp(8), dp(20), 0);
        container.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Bezeichnung bearbeiten")
                .setView(container)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", (dialog, which) -> {
                    String caption = field.getText().toString();
                    if (caption.trim().isEmpty()) {
                        toast("Die Bezeichnung darf nicht leer sein. Die bisherige bleibt "
                                + "erhalten.");
                        return;
                    }
                    saveCaption(note, caption);
                })
                .show();
    }

    private void saveCaption(Note note, String caption) {
        if (!showProgress("Bezeichnung wird gespeichert …")) {
            return;
        }
        executor.execute(() -> {
            try {
                noteRepository.update(note.id, null, null,
                        target -> target.renameAndSave(caption, () -> {}));
                postToScreen(() -> {
                    hideProgress();
                    renderNotes();
                });
            } catch (Exception exception) {
                postToScreen(() -> {
                    hideProgress();
                    showError("Die Bezeichnung konnte nicht gespeichert werden. "
                            + usefulMessage(exception));
                });
            }
        });
    }

    private void requestAppendPhoto(Note note) {
        if (!canStartOperation()) {
            return;
        }
        pendingAppendNoteId = note.id;
        pendingSubject = null;
        pendingGrade = null;
        showPhotoSourceDialog();
    }

    private void showAppendPhotoConsent(Uri uri, Note note) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Foto an Google Gemini senden?")
                .setMessage("Das neue Foto sowie Fach und Klassenstufe werden zur "
                        + "Texterkennung an Google Gemini übertragen. Vermeide persönliche "
                        + "Schülerdaten. Die Übertragung startet nur nach deiner Bestätigung.")
                .setNegativeButton("Abbrechen",
                        (shown, which) -> clearPendingCameraPhoto(uri))
                .setPositiveButton("Foto senden", (shown, which) -> {
                    if (getApiKeyOrPrompt()) {
                        submitPhoto(uri, null, null, note, true);
                    } else {
                        clearPendingCameraPhoto(uri);
                    }
                })
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
    }

    private void confirmDelete(Note note) {
        if (!canStartOperation()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Hefteintrag löschen?")
                .setMessage((note.imageFiles.size() == 1 ? "Foto" : "Alle "
                        + note.imageFiles.size() + " Fotos")
                        + ", erkannter Text und Übungsaufgaben werden von diesem "
                        + "Gerät gelöscht.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Löschen", (dialog, which) -> deleteNote(note))
                .show();
    }

    private void deleteNote(Note note) {
        if (!showProgress("Hefteintrag wird gelöscht …")) {
            return;
        }
        executor.execute(() -> {
            Note removed;
            try {
                removed = noteRepository.remove(note.id);
            } catch (Exception exception) {
                postToScreen(() -> {
                    hideProgress();
                    showError("Hefteintrag konnte nicht zuverlässig gelöscht werden. "
                            + usefulMessage(exception));
                });
                return;
            }
            boolean removedAll = true;
            for (String imageFile : removed.imageFiles) {
                File image = new File(new File(getFilesDir(), "notes"), imageFile);
                if (image.exists() && !image.delete()) {
                    removedAll = false;
                }
            }
            boolean imageRemoved = removedAll;
            postToScreen(() -> {
                hideProgress();
                renderNotes();
                if (!imageRemoved) {
                    toast("Der Hefteintrag wurde gelöscht, aber die verschlüsselte "
                            + "Bilddatei konnte nicht entfernt werden.");
                }
            });
        });
    }

    private Bitmap readStoredThumbnail(String imageFile) throws Exception {
        byte[] jpeg = readStoredImage(imageFile);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 3;
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        if (bitmap == null) {
            throw new IllegalStateException("Das Foto ist beschädigt.");
        }
        return bitmap;
    }

    private byte[] readStoredImage(String imageFile) throws Exception {
        File file = new File(new File(getFilesDir(), "notes"), imageFile);
        return new EncryptedFile(file, secureStorage).read();
    }

    private void showContentDialog(String title, String content) {
        contentDialog(title, content).show();
    }

    private void showRecognizedText(Note note) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(14), dp(20), dp(16));
        body.addView(text(note.recognizedText, 15, TEXT, false));
        TextView questionHeading = text("FRAGEN UND ARBEITSAUFTRÄGE", 12, MUTED, true);
        questionHeading.setPadding(0, dp(18), 0, dp(4));
        body.addView(questionHeading);
        TextView questionStatus = text(questionStatusText(note), 13, MUTED, false);
        questionStatus.setPadding(0, 0, 0, dp(6));
        body.addView(questionStatus);
        String modelReadiness = localQuestionModelReadiness();
        if (modelReadiness != null) {
            body.addView(text(modelReadiness, 13, MUTED, false));
        }
        for (Note.Question question : note.questions) {
            TextView questionText = text(question.text, 14, TEXT, true);
            questionText.setPadding(0, dp(6), 0, dp(2));
            body.addView(questionText);
            TextView sourceText = text("Quelle: " + question.sourceText, 12, MUTED, false);
            sourceText.setPadding(dp(8), 0, 0, dp(6));
            body.addView(sourceText);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        new AlertDialog.Builder(this)
                .setTitle("Erkannter Hefteintrag")
                .setView(scroll)
                .setPositiveButton("Schließen", null)
                .setNeutralButton("Text erneut analysieren",
                        (dialog, which) -> showPhotoTextModeDialog(note))
                .show();
    }

    private void showPhotoTextModeDialog(Note note) {
        new AlertDialog.Builder(this)
                .setTitle("Text erneut analysieren")
                .setMessage(note.imageFiles.size() == 1
                        ? "Das gespeicherte Foto wird erneut ausgelesen."
                        : "Die " + note.imageFiles.size()
                                + " gespeicherten Fotos werden erneut ausgelesen.")
                .setNegativeButton("Abbrechen", (dialog, which) -> showRecognizedText(note))
                .setNeutralButton("Lokal", (dialog, which) -> rereadPhoto(note, null))
                .setPositiveButton("Mit Gemini", (dialog, which) -> requestCloudPhotoText(note))
                .show();
    }

    private AlertDialog.Builder contentDialog(String title, String content) {
        TextView body = text(content, 15, TEXT, false);
        body.setPadding(dp(20), dp(14), dp(20), dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        return new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton("Schließen", null);
    }

    private boolean canStartOperation() {
        return progressDialog == null && !isFinishing() && !isDestroyed();
    }

    private boolean showProgress(String message) {
        if (!canStartOperation()) {
            return false;
        }
        ProgressBar spinner = new ProgressBar(this);
        LinearLayout content = new LinearLayout(this);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(36), dp(22), dp(36), dp(22));
        content.addView(spinner, new LinearLayout.LayoutParams(dp(42), dp(42)));
        progressDialog = new AlertDialog.Builder(this)
                .setTitle("Schulbuddy")
                .setMessage(message)
                .setView(content)
                .create();
        progressDialog.setCancelable(false);
        progressDialog.setCanceledOnTouchOutside(false);
        progressDialog.show();
        return true;
    }

    private void hideProgress() {
        if (progressDialog != null) {
            progressDialog.dismiss();
            progressDialog = null;
        }
    }

    private void postToScreen(Runnable action) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                action.run();
            }
        });
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Schulbuddy")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return "Bitte prüfe deine Verbindung und den Gemini-API-Schlüssel.";
        }
        return message.length() > 400 ? message.substring(0, 400) + "…" : message;
    }

    private TextView clickableText(String value, View.OnClickListener onClick) {
        TextView view = text(value, 13, BLUE, true);
        view.setClickable(true);
        view.setOnClickListener(onClick);
        return view;
    }

    private EditText editField(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        field.setPadding(dp(10), dp(8), dp(10), dp(8));
        return field;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return view;
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        button.setTextColor(foreground);
        button.setAllCaps(false);
        button.setBackground(rounded(background, dp(12)));
        return button;
    }

    private ImageButton iconButton(int drawable, String description, int tint, int background) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(drawable);
        button.setColorFilter(tint);
        button.setContentDescription(description);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setBackground(rounded(background, dp(12)));
        return button;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private enum QuizScreen {
        QUESTION,
        GRADING,
        FEEDBACK,
        ERROR
    }

    private enum ExerciseScreen {
        LIST, LEGACY, QUESTION, GRADING, FEEDBACK, ERROR, SUMMARY
    }

    private static final class RetainedQuizState {
        final ExecutorService quizExecutor = Executors.newSingleThreadExecutor();
        MainActivity activity;
        String noteId;
        QuizSession session;
        QuizScreen screen;
        String draftResponse = "";
        QuizSession.AnswerResult feedback;
        String error;
        ExerciseScreen exerciseScreen;
        int exerciseIndex;
        boolean quizReturnsToList;

        void clearQuiz() {
            quizReturnsToList = false;
            noteId = null;
            session = null;
            screen = null;
            draftResponse = "";
            feedback = null;
            error = null;
            exerciseScreen = null;
            exerciseIndex = -1;
        }
    }
}
