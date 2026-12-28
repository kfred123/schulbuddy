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
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.AtomicFile;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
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

import androidx.exifinterface.media.ExifInterface;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static AppDiagnostics diagnostics;
    private static final int PICK_IMAGE = 21;
    private static final int CAPTURE_IMAGE = 22;
    private static final String STATE_PENDING_SUBJECT = "pendingSubject";
    private static final String STATE_PENDING_GRADE = "pendingGrade";
    private static final String STATE_PENDING_CAMERA_FILE = "pendingCameraFile";
    private static final String STATE_CAMERA_RESULT_PENDING = "cameraResultPending";
    private static final String STATE_PENDING_APPEND_NOTE = "pendingAppendNote";
    private static final int BACKGROUND = Color.rgb(245, 247, 252);
    private static final int TEXT = Color.rgb(30, 40, 61);
    private static final int MUTED = Color.rgb(91, 103, 125);
    private static final int BLUE = Color.rgb(52, 94, 195);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Note> notes = new ArrayList<>();
    private RetainedQuizState retainedQuizState;
    private SecureStorage secureStorage;
    private File notesFile;
    private LinearLayout noteList;
    private String pendingSubject;
    private String openSubjectKey;
    private String pendingGrade;
    private String pendingAppendNoteId;
    private Uri pendingCameraPhotoUri;
    private File pendingCameraPhotoFile;
    private boolean cameraResultPending;
    private AlertDialog progressDialog;
    private QuestionModelStatus localQuestionModelStatus;
    private OnBackInvokedCallback exerciseBackCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (diagnostics == null) {
            diagnostics = new AppDiagnostics(getSharedPreferences("photo_diagnostics", MODE_PRIVATE));
        }
        Object retainedState = getLastNonConfigurationInstance();
        retainedQuizState = retainedState instanceof RetainedQuizState
                ? (RetainedQuizState) retainedState : new RetainedQuizState();
        secureStorage = new SecureStorage(this);
        buildScreen();
        restorePendingCameraPhoto(savedInstanceState);
        cleanupStaleCameraPhotos();
        File imageDirectory = new File(getFilesDir(), "notes");
        if (!imageDirectory.exists() && !imageDirectory.mkdirs()) {
            showError("Der geschützte Speicher konnte nicht angelegt werden.");
            return;
        }
        notesFile = new File(getFilesDir(), "notes.enc");
        try {
            loadNotes();
        } catch (Exception exception) {
            showError("Deine lokal verschlüsselten Inhalte konnten nicht gelesen werden. "
                    + "Sie wurden nicht überschrieben. " + exception.getMessage());
        }
        renderNotes();
        synchronized (retainedQuizState) {
            retainedQuizState.activity = this;
        }
        restoreRetainedQuiz();
    }

    private void restorePendingCameraPhoto(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }
        pendingSubject = savedInstanceState.getString(STATE_PENDING_SUBJECT);
        pendingGrade = savedInstanceState.getString(STATE_PENDING_GRADE);
        pendingAppendNoteId = savedInstanceState.getString(STATE_PENDING_APPEND_NOTE);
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
            if (appendTarget != null) {
                startAppendOcr(uri, appendTarget);
            } else {
                startLocalOcr(uri, subject, grade);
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
                startAppendOcr(uri, appendTarget);
                return;
            }
            String subject = pendingSubject;
            String grade = pendingGrade;
            if (subject == null || grade == null) {
                return;
            }
            startLocalOcr(uri, subject, grade);
        }
    }

    @Override
    protected void onDestroy() {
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
        if (Build.VERSION.SDK_INT >= 35) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                page.setPadding(sidePadding, dp(24) + insets.getSystemWindowInsetTop(),
                        sidePadding, dp(32) + insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
        setContentView(scroll);
    }

    private String currentSubjectName() {
        if (openSubjectKey == null) {
            return null;
        }
        for (SubjectGroups.Group group : SubjectGroups.group(notes)) {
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
                SubjectGroups.subjectNames(notes)));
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
                    pendingSubject = SubjectGroups.canonicalSubject(notes, subjectText);
                    pendingGrade = gradeText;
                    pendingAppendNoteId = null;
                    dialog.dismiss();
                    showPhotoSourceDialog();
                }));
        dialog.show();
    }

    private void showPhotoSourceDialog() {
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

    private void startLocalOcr(Uri uri, String subject, String grade) {
        if (!showProgress("Foto wird lokal ausgelesen …")) {
            clearPendingCameraPhoto(uri);
            return;
        }
        executor.execute(() -> {
            try {
                byte[] image = readAndResizeImage(uri);
                String recognizedText = LocalOcr.recognize(image);
                if (recognizedText.isEmpty()) {
                    throw new IllegalStateException("Auf dem Foto wurde kein Text erkannt.");
                }
                Note note = createNote(image, subject, grade, recognizedText, "", "");
                postToScreen(() -> {
                    hideProgress();
                    clearPendingCameraPhoto(uri);
                    renderNotes();
                    toast("Foto lokal ausgelesen und verschlüsselt gespeichert.");
                    checkLocalQuestionModel(note);
                });
            } catch (Exception exception) {
                postToScreen(() -> {
                    hideProgress();
                    showOcrFailure(uri, subject, grade, exception);
                });
            }
        });
    }

    private void showOcrFailure(Uri uri, String subject, String grade, Exception exception) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Foto konnte lokal nicht ausgelesen werden")
                .setMessage(usefulMessage(exception)
                        + "\n\nDu kannst ein anderes Foto wählen oder das Foto nach "
                        + "separater Zustimmung an Google Gemini senden.")
                .setNegativeButton("Schließen",
                        (shown, which) -> clearPendingCameraPhoto(uri))
                .setNeutralButton("Anderes Foto", (shown, which) -> {
                    clearPendingCameraPhoto(uri);
                    showPhotoSourceDialog();
                })
                .setPositiveButton("Foto mit Gemini auslesen", (shown, which) ->
                        showPhotoConsent(uri, subject, grade))
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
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
                        startImageAnalysis(uri, subject, grade);
                    } else {
                        clearPendingCameraPhoto(uri);
                    }
                })
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
    }

    private void startImageAnalysis(Uri uri, String subject, String grade) {
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            clearPendingCameraPhoto(uri);
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + exception.getMessage());
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            clearPendingCameraPhoto(uri);
            toast("Bitte zuerst in Gemini einen API-Schlüssel hinterlegen.");
            return;
        }
        if (!showProgress("Foto lesen und Inhalte indizieren …")) {
            clearPendingCameraPhoto(uri);
            return;
        }
        executor.execute(() -> {
            diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (neues Foto)");
            try {
                byte[] image = readAndResizeImage(uri);
                JSONObject analysis = GeminiClient.analyze(image, apiKey, subject, grade);
                String recognizedText = requiredAnalysisText(analysis, "recognizedText");
                String summary = requiredAnalysisText(analysis, "summary");
                String keywords = requiredAnalysisText(analysis, "keywords");
                List<QuizQuestion> quizQuestions = GeminiClient.parseQuizQuestions(analysis);
                Note note = createNote(image, subject, grade, recognizedText, summary,
                        keywords, quizQuestions, GeminiClient.analysisCaption(analysis));
                postToScreen(() -> {
                    hideProgress();
                    clearPendingCameraPhoto(uri);
                    renderNotes();
                    toast("Analyse und Quiz-Erstellung abgeschlossen.");
                    checkLocalQuestionModel(note);
                });
            } catch (Exception exception) {
                String entry = logPhotoFailure("Neue Fotoanalyse fehlgeschlagen", exception);
                postToScreen(() -> {
                    hideProgress();
                    clearPendingCameraPhoto(uri);
                    showPhotoError("Das Foto konnte nicht verarbeitet werden. Deine Auswahl "
                            + "wurde nicht gespeichert. " + usefulMessage(exception), entry);
                });
            }
        });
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
        if (!showProgress(apiKey == null ? "Foto wird lokal erneut ausgelesen …"
                : "Foto wird an Gemini gesendet …")) {
            return;
        }
        executor.execute(() -> {
            if (apiKey != null) {
                diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (gespeichertes Foto)");
            }
            try {
                StringBuilder text = new StringBuilder();
                int pageCount = note.imageFiles.size();
                for (int page = 0; page < pageCount; page++) {
                    byte[] image = readStoredImage(note.imageFiles.get(page));
                    String pageText = apiKey == null ? LocalOcr.recognize(image)
                            : GeminiClient.recognizePhotoText(image, apiKey, note.subject,
                                    note.grade);
                    if (pageText == null || pageText.trim().isEmpty()) {
                        throw new IllegalStateException("Auf Foto " + (page + 1) + " von "
                                + pageCount + " wurde kein Text erkannt.");
                    }
                    if (text.length() > 0) {
                        text.append("\n\n");
                    }
                    text.append(pageText.trim());
                }
                String recognizedText = text.toString();
                boolean changed = note.replaceRecognizedTextAndSave(recognizedText, this::saveNotes);
                postToScreen(() -> {
                    hideProgress();
                    renderNotes();
                    showRecognizedText(note);
                    toast(changed ? "Erkannter Text wurde aktualisiert."
                            : "Der erkannte Text ist unverändert.");
                });
            } catch (Exception exception) {
                String entry = apiKey == null ? null
                        : logPhotoFailure("Analyse eines gespeicherten Fotos fehlgeschlagen",
                                exception);
                postToScreen(() -> {
                    hideProgress();
                    String message = "Das Foto konnte nicht erneut ausgelesen werden. "
                            + "Der bisherige Text bleibt erhalten. "
                            + usefulMessage(exception);
                    if (entry == null) {
                        showError(message);
                    } else {
                        showPhotoError(message, entry);
                    }
                });
            }
        });
    }

    private Note createNote(byte[] image, String subject, String grade,
                            String recognizedText, String summary, String keywords)
            throws Exception {
        return createNote(image, subject, grade, recognizedText, summary, keywords,
                new ArrayList<>(), "");
    }

    private Note createNote(byte[] image, String subject, String grade,
                            String recognizedText, String summary, String keywords,
                            List<QuizQuestion> quizQuestions, String suggestedCaption)
            throws Exception {
        String id = UUID.randomUUID().toString();
        String imageFile = id + ".enc";
        File imageDirectory = new File(getFilesDir(), "notes");
        File encryptedImage = new File(imageDirectory, imageFile);
        writeEncrypted(encryptedImage, image);
        long createdAt = System.currentTimeMillis();
        String caption = Note.shortenCaption(suggestedCaption);
        if (caption.isEmpty()) {
            caption = Note.defaultCaption(subject, createdAt, summary);
        }
        Note note = new Note(id, subject, grade, createdAt,
                Collections.singletonList(imageFile), recognizedText, summary, keywords,
                new ArrayList<>(), new ArrayList<>(), Note.QUESTION_STATUS_NOT_RUN, "",
                quizQuestions, caption, false);
        notes.add(0, note);
        try {
            saveNotes();
        } catch (Exception exception) {
            notes.remove(note);
            if (encryptedImage.exists() && !encryptedImage.delete()) {
                exception.addSuppressed(new IllegalStateException(
                        "Das verschlüsselte Foto konnte nach einem Speicherfehler "
                                + "nicht entfernt werden."));
            }
            throw exception;
        }
        return note;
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
        checkLocalModel((status, error) -> {
            hideProgress();
            showExerciseModeDialog(note, status, error);
        });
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
                .setPositiveButton("Aufgaben erstellen", (dialog, which) -> {
                    if (!showProgress("Übungsaufgaben werden erstellt …")) {
                        return;
                    }
                    executor.execute(() -> {
                        try {
                            List<QuizQuestion> result =
                                    GeminiClient.generateExercises(note, settings, apiKey);
                            saveGeneratedExercises(note, settings, result);
                        } catch (Exception exception) {
                            postToScreen(() -> {
                                hideProgress();
                                showError("Übungsaufgaben konnten nicht erstellt werden. "
                                        + usefulMessage(exception));
                            });
                        }
                    });
                })
                .show();
    }

    private void startLocalExerciseGeneration(Note note, ExerciseGeneration.Settings settings) {
        Runnable generate = () -> generateLocalExercises(note, settings);
        checkLocalModel((status, error) -> {
            if (error != null) {
                showLocalModelStatusError(error);
                return;
            }
            if (status == QuestionModelStatus.AVAILABLE) {
                generate.run();
                return;
            }
            hideProgress();
            if (status == QuestionModelStatus.DOWNLOADABLE) {
                confirmLocalModelDownload(generate);
            } else {
                renderNotes();
                showError(localQuestionModelReadiness());
            }
        });
    }

    private void generateLocalExercises(Note note, ExerciseGeneration.Settings settings) {
        progressDialog.setMessage("Übungsaufgaben werden lokal erstellt …");
        QuestionExtraction.generateExercises(note, settings, executor,
                (result, error) -> {
                    try {
                        if (error != null) {
                            throw error;
                        }
                        saveGeneratedExercises(note, settings, result);
                    } catch (Exception exception) {
                        postToScreen(() -> {
                            hideProgress();
                            showError("Übungsaufgaben konnten nicht lokal erstellt werden. "
                                    + usefulMessage(exception));
                        });
                    }
                });
    }

    private void saveGeneratedExercises(Note note, ExerciseGeneration.Settings settings,
                                        List<QuizQuestion> questions)
            throws Exception {
        note.addExerciseAndSave(new Note.Exercise(
                settings.label(), questions, System.currentTimeMillis()), this::saveNotes);
        postToScreen(() -> {
            hideProgress();
            if (retainedQuizState.exerciseScreen == ExerciseScreen.LIST
                    && note.id.equals(retainedQuizState.noteId)) {
                showExerciseList(note);
            } else {
                renderNotes();
            }
            toast("Übungsaufgaben wurden erstellt.");
        });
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
        for (Note candidate : notes) {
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
            renderExerciseList(note);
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
        for (Note note : notes) {
            if (note.id.equals(id)) {
                return note;
            }
        }
        return null;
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
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                page.setPadding(padding, dp(24) + insets.getSystemWindowInsetTop(),
                        padding, dp(32) + insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
        setContentView(scroll);
        setExerciseBackEnabled(true);
        return page;
    }

    private void showExerciseList(Note note) {
        synchronized (retainedQuizState) {
            retainedQuizState.clearQuiz();
            retainedQuizState.noteId = note.id;
            retainedQuizState.exerciseScreen = ExerciseScreen.LIST;
        }
        renderExerciseList(note);
    }

    private void renderExerciseList(Note note) {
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

    private void checkLocalQuestionModel(Note note) {
        checkLocalQuestionModel(note, false);
    }

    // regenerateCaption: the text changed after the initial analysis (photo appended), so an
    // unedited caption is regenerated locally even if it came from Gemini.
    private void checkLocalQuestionModel(Note note, boolean regenerateCaption) {
        if (!QuestionExtraction.supportsLocalModel()
                || note.hasCompletedQuestionExtraction()) {
            return;
        }
        checkLocalModel((status, error) -> {
            if (error != null) {
                showLocalModelStatusError(error);
                return;
            }
            if (status == QuestionModelStatus.AVAILABLE) {
                startLocalQuestionExtraction(note, regenerateCaption);
                return;
            }
            hideProgress();
            renderNotes();
            if (status == QuestionModelStatus.DOWNLOADABLE) {
                confirmLocalModelDownload(
                        () -> startLocalQuestionExtraction(note, regenerateCaption));
            }
        });
    }

    private void showLocalModelStatusError(Exception error) {
        hideProgress();
        renderNotes();
        showError("Der Status der lokalen KI konnte nicht geprüft werden. "
                + usefulMessage(error));
    }

    private void checkLocalModel(QuestionExtractionCallbacks.Status callback) {
        if (!showProgress("Lokale KI wird geprüft …")) {
            return;
        }
        QuestionExtraction.checkStatus(executor, (status, error) -> postToScreen(() -> {
            localQuestionModelStatus = error == null ? status : null;
            callback.onResult(localQuestionModelStatus, error);
        }));
    }

    private void confirmLocalModelDownload(Runnable onReady) {
        new AlertDialog.Builder(this)
                .setTitle("Lokale KI laden?")
                .setMessage("Das Gemini-Nano-Modell wird von Google auf dieses "
                        + "Gerät geladen. Dafür werden keine Fotos oder "
                        + "Hefteinträge übertragen.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Modell laden",
                        (dialog, which) -> downloadLocalModel(onReady))
                .show();
    }

    private void downloadLocalModel(Runnable onReady) {
        if (!showProgress("Lokales KI-Modell wird geladen …")) {
            return;
        }
        localQuestionModelStatus = QuestionModelStatus.DOWNLOADING;
        QuestionExtraction.download(executor, error -> postToScreen(() -> {
            if (error == null) {
                localQuestionModelStatus = QuestionModelStatus.AVAILABLE;
                onReady.run();
                return;
            }
            localQuestionModelStatus = null;
            hideProgress();
            renderNotes();
            showError("Das lokale KI-Modell konnte nicht geladen werden. "
                    + usefulMessage(error));
        }));
    }

    private void startLocalQuestionExtraction(Note note, boolean regenerateCaption) {
        progressDialog.setMessage("Fragen werden lokal erkannt …");
        QuestionExtraction.extract(note.recognizedText, executor, (questions, error) -> {
            if (error != null) {
                persistQuestionStatus(note, Note.QUESTION_STATUS_ERROR);
                suggestLocalCaption(note, regenerateCaption, () -> {
                    hideProgress();
                    renderNotes();
                    showError("Fragen konnten lokal nicht extrahiert werden. "
                            + usefulMessage(error));
                });
                return;
            }
            try {
                saveQuestionResults(note, questions, "local");
            } catch (Exception exception) {
                postToScreen(() -> {
                    hideProgress();
                    showError("Die Fragen konnten nicht verschlüsselt gespeichert werden. "
                            + usefulMessage(exception));
                });
                return;
            }
            suggestLocalCaption(note, regenerateCaption, () -> {
                hideProgress();
                renderNotes();
                toast(questions.isEmpty()
                        ? "Keine Fragen oder Arbeitsaufträge gefunden."
                        : questions.size() + " Fragen oder Arbeitsaufträge lokal erkannt.");
            });
        });
    }

    // Runs on a background thread; manual captions are always kept. The initial Gemini caption
    // (entry with a summary) is kept unless the text changed afterwards (regenerateCaption).
    private void suggestLocalCaption(Note note, boolean regenerateCaption,
                                     Runnable onScreenDone) {
        if (note.captionEdited || (!regenerateCaption && !note.summary.isEmpty())) {
            postToScreen(onScreenDone);
            return;
        }
        postToScreen(() -> {
            if (progressDialog != null) {
                progressDialog.setMessage("Titel wird lokal erstellt …");
            }
        });
        QuestionExtraction.suggestCaption(note.recognizedText, executor, (caption, error) -> {
            if (error == null) {
                try {
                    note.applySuggestedCaptionAndSave(caption, this::saveNotes);
                } catch (Exception exception) {
                    diagnostics.recordEvent("Lokaler Titel konnte nicht gespeichert werden");
                }
            }
            postToScreen(onScreenDone);
        });
    }

    private void saveQuestionResults(Note note, List<Note.Question> questions, String source)
            throws Exception {
        List<Note.Question> previousQuestions = new ArrayList<>(note.questions);
        String previousStatus = note.questionExtractionStatus;
        String previousSource = note.questionExtractionSource;
        note.questions.clear();
        note.questions.addAll(questions);
        note.questionExtractionStatus = Note.QUESTION_STATUS_COMPLETE;
        note.questionExtractionSource = source;
        try {
            saveNotes();
        } catch (Exception exception) {
            note.questions.clear();
            note.questions.addAll(previousQuestions);
            note.questionExtractionStatus = previousStatus;
            note.questionExtractionSource = previousSource;
            throw exception;
        }
    }

    private void persistQuestionStatus(Note note, String status) {
        if (note.hasCompletedQuestionExtraction()) {
            return;
        }
        String previousStatus = note.questionExtractionStatus;
        note.questionExtractionStatus = status;
        try {
            saveNotes();
        } catch (Exception exception) {
            note.questionExtractionStatus = previousStatus;
            postToScreen(() -> showError("Der Status der Fragenextraktion konnte nicht "
                    + "gespeichert werden. " + usefulMessage(exception)));
        }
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
                note.renameAndSave(caption, this::saveNotes);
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

    private void startAppendOcr(Uri uri, Note note) {
        if (!showProgress("Foto wird lokal ausgelesen …")) {
            clearPendingCameraPhoto(uri);
            return;
        }
        executor.execute(() -> {
            byte[] image;
            String recognizedText;
            try {
                image = readAndResizeImage(uri);
                recognizedText = LocalOcr.recognize(image);
                if (recognizedText.trim().isEmpty()) {
                    throw new IllegalStateException("Auf dem Foto wurde kein Text erkannt.");
                }
            } catch (Exception exception) {
                postToScreen(() -> {
                    hideProgress();
                    showAppendOcrFailure(uri, note, exception);
                });
                return;
            }
            finishAppendPhoto(uri, note, image, recognizedText);
        });
    }

    // Runs on the executor; persists the photo and restarts the local analysis on success.
    private void finishAppendPhoto(Uri uri, Note note, byte[] image, String recognizedText) {
        try {
            appendPhoto(note, image, recognizedText);
        } catch (Exception exception) {
            postToScreen(() -> {
                hideProgress();
                clearPendingCameraPhoto(uri);
                showError("Das Foto konnte nicht hinzugefügt werden. Der Hefteintrag "
                        + "bleibt unverändert. " + usefulMessage(exception));
            });
            return;
        }
        postToScreen(() -> {
            hideProgress();
            clearPendingCameraPhoto(uri);
            renderNotes();
            toast("Foto hinzugefügt. Die Analyse wird erneut gestartet.");
            checkLocalQuestionModel(note, true);
        });
    }

    private void appendPhoto(Note note, byte[] image, String recognizedText) throws Exception {
        String imageFile = UUID.randomUUID() + ".enc";
        File encryptedImage = new File(new File(getFilesDir(), "notes"), imageFile);
        writeEncrypted(encryptedImage, image);
        try {
            note.appendPhotoAndSave(imageFile, recognizedText, this::saveNotes);
        } catch (Exception exception) {
            if (encryptedImage.exists() && !encryptedImage.delete()) {
                exception.addSuppressed(new IllegalStateException(
                        "Das verschlüsselte Foto konnte nach einem Speicherfehler "
                                + "nicht entfernt werden."));
            }
            throw exception;
        }
    }

    private void showAppendOcrFailure(Uri uri, Note note, Exception exception) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Foto konnte lokal nicht ausgelesen werden")
                .setMessage(usefulMessage(exception)
                        + "\n\nDu kannst ein anderes Foto wählen oder das Foto nach "
                        + "separater Zustimmung an Google Gemini senden. Der Hefteintrag "
                        + "bleibt bis dahin unverändert.")
                .setNegativeButton("Schließen",
                        (shown, which) -> clearPendingCameraPhoto(uri))
                .setNeutralButton("Anderes Foto", (shown, which) -> {
                    clearPendingCameraPhoto(uri);
                    requestAppendPhoto(note);
                })
                .setPositiveButton("Foto mit Gemini auslesen", (shown, which) ->
                        showAppendPhotoConsent(uri, note))
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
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
                        startAppendGemini(uri, note);
                    } else {
                        clearPendingCameraPhoto(uri);
                    }
                })
                .create();
        dialog.setOnCancelListener(ignored -> clearPendingCameraPhoto(uri));
        dialog.show();
    }

    private void startAppendGemini(Uri uri, Note note) {
        final String apiKey;
        try {
            apiKey = secureStorage.getApiKey();
        } catch (Exception exception) {
            clearPendingCameraPhoto(uri);
            showError("Der verschlüsselte API-Schlüssel konnte nicht gelesen werden. "
                    + usefulMessage(exception));
            return;
        }
        if (apiKey == null || apiKey.isEmpty()) {
            clearPendingCameraPhoto(uri);
            toast("Bitte zuerst in Gemini einen API-Schlüssel hinterlegen.");
            return;
        }
        if (!showProgress("Foto wird an Gemini gesendet …")) {
            clearPendingCameraPhoto(uri);
            return;
        }
        executor.execute(() -> {
            diagnostics.recordEvent("Gemini-Fotoanalyse gestartet (Foto hinzufügen)");
            byte[] image;
            String recognizedText;
            try {
                image = readAndResizeImage(uri);
                recognizedText = GeminiClient.recognizePhotoText(image, apiKey, note.subject,
                        note.grade);
            } catch (Exception exception) {
                String entry = logPhotoFailure("Hinzugefügtes Foto konnte nicht analysiert "
                        + "werden", exception);
                postToScreen(() -> {
                    hideProgress();
                    clearPendingCameraPhoto(uri);
                    showPhotoError("Das Foto konnte nicht verarbeitet werden. Der Hefteintrag "
                            + "bleibt unverändert. " + usefulMessage(exception), entry);
                });
                return;
            }
            finishAppendPhoto(uri, note, image, recognizedText);
        });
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
            int position = notes.indexOf(note);
            if (position < 0) {
                postToScreen(this::hideProgress);
                return;
            }
            notes.remove(position);
            try {
                saveNotes();
            } catch (Exception exception) {
                notes.add(position, note);
                postToScreen(() -> {
                    hideProgress();
                    showError("Hefteintrag konnte nicht zuverlässig gelöscht werden. "
                            + usefulMessage(exception));
                });
                return;
            }
            boolean removedAll = true;
            for (String imageFile : note.imageFiles) {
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

    private byte[] readAndResizeImage(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Das Foto kann nicht geöffnet werden.");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth < 1 || bounds.outHeight < 1
                || (long) bounds.outWidth * bounds.outHeight > 200_000_000L) {
            throw new IllegalArgumentException("Dieses Foto ist beschädigt oder zu groß.");
        }
        int rotationDegrees;
        boolean flipped;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Die Fotoausrichtung konnte nicht gelesen werden.");
            }
            ExifInterface exif = new ExifInterface(input);
            rotationDegrees = exif.getRotationDegrees();
            flipped = exif.isFlipped();
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > 1440
                || bounds.outHeight / options.inSampleSize > 1440) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Das Foto kann nicht erneut geöffnet werden.");
            }
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) {
            throw new IllegalArgumentException("Dieses Fotoformat kann nicht gelesen werden.");
        }
        try {
            if (flipped || rotationDegrees != 0) {
                Matrix orientation = new Matrix();
                if (flipped) {
                    orientation.setScale(-1, 1);
                }
                orientation.postRotate(rotationDegrees);
                Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(),
                        bitmap.getHeight(), orientation, true);
                if (rotated != bitmap) {
                    bitmap.recycle();
                    bitmap = rotated;
                }
            }
            int maxDimension = Math.max(bitmap.getWidth(), bitmap.getHeight());
            if (maxDimension > 1440) {
                float scale = 1440f / maxDimension;
                int width = Math.max(1, Math.round(bitmap.getWidth() * scale));
                int height = Math.max(1, Math.round(bitmap.getHeight() * scale));
                Bitmap resized = Bitmap.createScaledBitmap(bitmap, width, height, true);
                if (resized != bitmap) {
                    bitmap.recycle();
                    bitmap = resized;
                }
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output);
            byte[] bytes = output.toByteArray();
            if (bytes.length > 4_000_000) {
                throw new IllegalArgumentException("Das Foto ist auch nach der Verkleinerung "
                        + "zu groß. Bitte ein kleineres Foto auswählen.");
            }
            return bytes;
        } finally {
            bitmap.recycle();
        }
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
        byte[] encrypted;
        try (InputStream input = new AtomicFile(file).openRead()) {
            encrypted = readLocalFile(input);
        }
        return secureStorage.decryptContent(encrypted);
    }

    private void loadNotes() throws Exception {
        if (!notesFile.exists()) {
            return;
        }
        byte[] encrypted;
        try (InputStream input = new AtomicFile(notesFile).openRead()) {
            encrypted = readLocalFile(input);
        }
        byte[] plaintext = secureStorage.decryptContent(encrypted);
        JSONObject document = new JSONObject(new String(plaintext, StandardCharsets.UTF_8));
        JSONArray entries = document.getJSONArray("notes");
        List<Note> loaded = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            loaded.add(Note.fromJson(entries.getJSONObject(i)));
        }
        notes.clear();
        notes.addAll(loaded);
    }

    private void saveNotes() throws Exception {
        JSONArray entries = new JSONArray();
        for (Note note : notes) {
            entries.put(note.toJson());
        }
        byte[] plaintext = new JSONObject()
                .put("version", 1)
                .put("notes", entries)
                .toString()
                .getBytes(StandardCharsets.UTF_8);
        writeEncrypted(notesFile, plaintext);
    }

    private void writeEncrypted(File destination, byte[] plaintext) throws Exception {
        byte[] encrypted = secureStorage.encryptContent(plaintext);
        AtomicFile atomicFile = new AtomicFile(destination);
        FileOutputStream output = atomicFile.startWrite();
        try {
            output.write(encrypted);
            atomicFile.finishWrite(output);
        } catch (Exception exception) {
            atomicFile.failWrite(output);
            throw exception;
        }
    }

    private byte[] readLocalFile(InputStream input) throws Exception {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int offset = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                offset += count;
                if (offset > 8_000_000) {
                    throw new IllegalStateException("Die lokal gespeicherte Datei ist "
                            + "zu groß oder beschädigt.");
                }
                output.write(buffer, 0, count);
            }
            if (offset == 0) {
                throw new IllegalStateException("Die lokal gespeicherte Datei ist beschädigt.");
            }
            return output.toByteArray();
        }
    }

    private static String requiredAnalysisText(JSONObject analysis, String name)
            throws Exception {
        String value = analysis.optString(name, "").trim();
        if (value.isEmpty()) {
            throw new IllegalStateException("Gemini hat das Feld „" + name
                    + "“ nicht ausgefüllt. Das Foto wurde nicht gespeichert.");
        }
        return value;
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

    private static String logPhotoFailure(String operation, Throwable failure) {
        String entry = diagnostics.recordFailure(operation, failure);
        Log.e(AppDiagnostics.TAG, entry);
        return entry;
    }

    private void showPhotoError(String message, String entry) {
        new AlertDialog.Builder(this)
                .setTitle("Schulbuddy")
                .setMessage(message)
                .setNeutralButton("Diagnose anzeigen", (dialog, which) -> showLogDialog(entry))
                .setPositiveButton("OK", null)
                .show();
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
