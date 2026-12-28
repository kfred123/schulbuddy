# Design

## Context

Siehe proposal.md – Why. Die Hefterseite wird vollständig programmatisch in `MainActivity` aufgebaut (keine XML-Layouts); `renderNoteCard` erzeugt die Karte. Ein `Note` speichert genau ein `imageFile` und wird als JSON verschlüsselt persistiert (`Note.toJson`/`fromJson`). Die lokale KI (`QuestionExtraction`) existiert in den Flavors `nano` (ML Kit GenAI Prompt API) und `base` (Stub ohne KI). Gemini-Analysen laufen nur nach Zustimmung über `GeminiClient`. Für die geforderten Anforderungen siehe `specs/`.

## Goals / Non-Goals

**Goals:**
- Datenmodell für mehrere Fotos und Caption, abwärtskompatibel zu gespeicherten Einträgen.
- Wiederverwendung bestehender Abläufe (Foto-Auswahl, lokale OCR, Gemini-Fallback mit Zustimmung, Fragenextraktion, Quiz-Ablauf).

**Non-Goals:**
- Einzelne Fotos eines Eintrags entfernen oder umsortieren.
- Zusammenfassung, Stichwörter oder Analyse-Quiz beim Hinzufügen eines Fotos neu erzeugen.
- Neugestaltung der Fach-Übersicht oder der Übungsgruppen-Seite über den Quiz-Eintrag hinaus.

## Decisions

### Datenmodell `Note`
- `imageFile` (String) wird durch `imageFiles` (`List<String>`, mindestens ein Element) ersetzt. JSON schreibt `imageFiles` als Array; beim Laden wird ein vorhandenes Legacy-Feld `imageFile` in eine einelementige Liste überführt. Alternative „zusätzliche Notes je Foto verknüpfen“ verworfen – Übungsgruppen, Quiz und Text gehören zum Eintrag, nicht zum Foto.
- Neue Felder `caption` (String) und `captionEdited` (boolean). Fehlen sie im JSON, wird `caption` beim Laden per `Note.defaultCaption(...)` aus der Zusammenfassung (gekürzt) bzw. „Fach · Datum“ berechnet und `captionEdited=false` gesetzt.
- Neue Methoden nach dem bestehenden Muster „ändern, speichern, bei Fehler zurückrollen“ (vgl. `replaceRecognizedTextAndSave`): `renameAndSave(caption, save)` setzt `captionEdited=true`; `applySuggestedCaptionAndSave(caption, save)` greift nur bei `captionEdited=false`; `appendPhotoAndSave(imageFile, text, save)` hängt Foto und Text an (Trenner: Leerzeile), setzt Fragenliste und Extraktionsstatus zurück, lässt Zusammenfassung, Stichwörter, Quiz und Übungen unberührt.
- Caption-Kürzung (`Note.shortenCaption`): Whitespace normalisieren, erster Satz, max. 60 Zeichen an Wortgrenze mit „…“. Reine Logik, unit-testbar.

### Caption-Quellen
- Gemini: Analyse-Prompt und Validierung (`GeminiClient.analyze`/`parseAnalysisResponse`) um ein Feld `caption` („höchstens sechs Wörter“) erweitern. Fehlt es (robust), wird aus `summary` gekürzt – keine Ablehnung der Analyse.
- Lokal: neue Methode `QuestionExtraction.suggestCaption(text, executor, callback)` in beiden Flavors; `nano` nutzt dasselbe `run`/`generateContent`-Muster mit einem Prompt für einen kurzen Titel, `base` liefert sofort einen Fehler. Ergebnis wird mit `shortenCaption` begrenzt; bei Fehler/Leerantwort bleibt die Fallback-Caption „Fach · Datum“.
- Ablauf: Nach lokaler Fragenextraktion (`startLocalQuestionExtraction`) bzw. bei nicht verfügbarem Modell wird die Caption-Vorbelegung angestoßen, damit nur eine Modellprüfung/ein Download-Dialog nötig ist. Ein Modell-Download wird nicht allein für die Caption angefragt. Beim Erstimport bleibt eine Gemini-Caption erhalten; nach dem Anhängen eines Fotos wird eine nicht bearbeitete Caption lokal neu erzeugt (auch wenn sie von Gemini stammt). Ist die lokale KI dann nicht verfügbar, bleibt die bisherige Caption bestehen.

### Kartenlayout
- Kopfzeile: Caption (fett, flexibel) + Stift-`ImageButton` direkt rechts daneben; rechtsbündig Plus- und Papierkorb-`ImageButton` (40 dp, `contentDescription` „Foto hinzufügen“/„Hefteintrag löschen“). Icons als Vektor-Drawables in `res/drawable` (Material-Symbole „edit“, „add“, „delete“), da Android-Systemicons nicht einheitlich verfügbar sind.
- Metadatenzeile bleibt „Fach · Klasse · Datum“ (Fach rückt aus dem Titel in die Metadaten).
- Fotos: bei einem Foto wie bisher 150 dp; bei mehreren ein horizontal scrollbarer Streifen mit Thumbnails.
- „Übungsgruppen ansehen · N“ wird ein vollbreiter primärer Button (BLUE), N = Übungsgruppen + 1 falls Analyse-Quiz vorhanden.
- Entfernt: Quiz-Button, Übungserstellungs-Button, Fragenrubrik inkl. `localQuestionModelReadiness`-Hinweis auf der Karte.

### Übungsgruppen-Seite und Text-Dialog
- `showExerciseList` zeigt oben einen Eintrag „Quiz aus der Analyse · N Fragen“, der `startQuiz(note)` aufruft; Rücksprung aus dem Quiz bleibt wie bisher.
- `showRecognizedText` ergänzt unter dem Text Status (`questionStatusText`), ggf. Modellhinweis und die extrahierten Fragen mit Quelle.

### Foto hinzufügen
- Plus-Button → `showPhotoSourceDialog` mit Ziel-Eintrag. Ein Feld `pendingAppendNoteId` (analog `pendingCameraPhotoUri`, auch in `onSaveInstanceState` gesichert) unterscheidet in `onActivityResult` zwischen Neuanlage und Anhängen.
- Anhängen: Bild lesen/verkleinern → lokale OCR → neues verschlüsseltes Foto schreiben → `appendPhotoAndSave`; bei Speicherfehler Fotodatei wieder löschen. Danach `checkLocalQuestionModel(note)` (Extraktion + Caption).
- OCR-Fehler: Dialog analog `showOcrFailure` mit „Anderes Foto“ und „Foto mit Gemini auslesen“ → Zustimmung → `GeminiClient.recognizePhotoText` nur für das neue Foto, dann derselbe Anhänge-Pfad.
- Löschen entfernt alle Dateien aus `imageFiles`; „Text erneut analysieren“ liest alle Fotos nacheinander und verkettet den Text.

## Risks / Trade-offs

- [Zusammenfassung/Stichwörter/Quiz beschreiben nach dem Anhängen nur die alten Fotos] → bewusst akzeptiert (Nutzerentscheidung „lokal zuerst“); Gemini-Neuanalyse bleibt über „Text erneut analysieren“ möglich.
- [Gemini-Erneutauslesen mehrerer Fotos überträgt mehr Daten] → Zustimmungstext nennt die Anzahl der Fotos.
- [Downgrade auf ältere App-Version kann `imageFiles` nicht lesen] → `imageFile` zusätzlich mit dem ersten Foto weiter schreiben.
- [Lokale Caption-Erzeugung kann unpassend sein] → jederzeit über Stift korrigierbar, danach nicht mehr überschrieben.

## Migration Plan

Keine separate Migration: Das Laden normalisiert Legacy-JSON (`imageFile` → `imageFiles`, fehlende Caption → berechnet); beim nächsten Speichern wird das neue Format geschrieben. Rollback: Ältere Versionen lesen das weiterhin geschriebene `imageFile` (erstes Foto) und ignorieren unbekannte Felder.
