# Tasks

## 1. Datenmodell: mehrere Fotos und Caption

- [x] 1.1 `Note`: `imageFile` durch `imageFiles` (Liste, ≥ 1) ersetzen, Felder `caption` und `captionEdited` ergänzen; `toJson` schreibt `imageFiles`, `caption`, `captionEdited` und zusätzlich `imageFile` (erstes Foto) für Downgrades; `fromJson` überführt Legacy-`imageFile` und berechnet fehlende Caption – verifiziert durch neue Fälle in `NoteTest` (Legacy-JSON mit/ohne Zusammenfassung, Round-Trip mit mehreren Fotos)
- [x] 1.2 `Note.shortenCaption` und `Note.defaultCaption` (Satzanfang, max. 60 Zeichen an Wortgrenze mit „…“, Fallback „Fach · Datum“) implementieren – verifiziert durch `NoteTest`-Fälle für lange, kurze, mehrzeilige und leere Eingaben
- [x] 1.3 `renameAndSave`, `applySuggestedCaptionAndSave` (nur bei `captionEdited=false`) und `appendPhotoAndSave` (Text mit Leerzeile anhängen, Fragen/Status zurücksetzen, Zusammenfassung/Stichwörter/Quiz/Übungen behalten) mit Rollback bei Speicherfehler – verifiziert durch `NoteTest`-Fälle inkl. fehlschlagender `SaveAction`
- [x] 1.4 Alle Verwendungen von `note.imageFile` in `MainActivity` auf `imageFiles` umstellen (Thumbnail = erstes Foto, Löschen entfernt alle Dateien, „Text erneut analysieren“ liest alle Fotos und verkettet den Text) – verifiziert durch `.\gradlew.bat testBaseDebugUnitTest testNanoDebugUnitTest assembleBaseDebug assembleNanoDebug`

## 2. Caption-Vorbelegung

- [x] 2.1 `GeminiClient.analyze`: Prompt um Feld `caption` (höchstens sechs Wörter) erweitern; fehlendes Feld nicht als Fehler werten – verifiziert durch Fälle in `GeminiClientTest`/`GeminiClientRequestTest` (mit und ohne `caption`)
- [x] 2.2 `startImageAnalysis`/`createNote`: Caption aus Gemini-`caption` bzw. gekürzter `summary` setzen, sonst `defaultCaption` – verifiziert durch manuellen Import mit Gemini und lokal (Karte zeigt passende Caption)
- [x] 2.3 `QuestionExtraction.suggestCaption(text, executor, callback)` in `nano` (Prompt-API, Ergebnis über `shortenCaption`) und `base` (sofortiger Fehler) ergänzen – verifiziert durch `assembleBaseDebug assembleNanoDebug`
- [x] 2.4 Nach lokaler Fragenextraktion bzw. bei nicht verfügbarem Modell `applySuggestedCaptionAndSave` anstoßen; Fehler fallen still auf die bestehende Caption zurück, ohne zusätzlichen Download-Dialog – verifiziert auf einem Nano-Gerät/Emulator und in der Base-Variante (Caption „Fach · Datum“)

## 3. Kartenlayout und Navigation

- [x] 3.1 Vektor-Drawables `ic_edit`, `ic_add`, `ic_delete` in `app/src/main/res/drawable` anlegen und Helfer für 40-dp-`ImageButton` mit `contentDescription` ergänzen – verifiziert durch erfolgreichen Build
- [x] 3.2 `renderNoteCard` umbauen: Kopfzeile Caption + Stift, rechts Plus und Papierkorb; Metadaten „Fach · Klasse · Datum“; Foto-Vorschau (ein Foto 150 dp, mehrere als horizontaler Streifen); Zusammenfassung, Stichwörter, „Erkannten Text anzeigen“; vollbreiter primärer Button „Übungsgruppen ansehen · N“; Quiz-Button, Übungserstellungs-Button und Fragenrubrik entfernen – verifiziert durch manuelle Sichtprüfung und TalkBack-Ansage der Icons
- [x] 3.3 Stift-Dialog zum Bearbeiten der Caption (vorbefüllt, leere Eingabe abgelehnt mit Hinweis) über `renameAndSave` – verifiziert manuell: Änderung bleibt nach App-Neustart erhalten
- [x] 3.4 `showExerciseList`: Analyse-Quiz als eigenen Eintrag „Quiz aus der Analyse · N Fragen“ oben anzeigen und `startQuiz` aufrufen; Button „Übungsaufgaben erstellen“ bleibt – verifiziert manuell: Quiz startet und Zurück führt zur Liste/Hefterseite
- [x] 3.5 `showRecognizedText`: Fragenstatus, Modellhinweis und extrahierte Fragen mit Quelle unter dem Text anzeigen – verifiziert manuell an einem Eintrag mit extrahierten Fragen
- [x] 3.6 Nicht mehr verwendete Hilfsfunktionen/Strings der Karte entfernen und README-Abschnitte zur Bedienung der Hefterseite aktualisieren – verifiziert durch Build ohne Warnungen zu ungenutztem Code und Durchsicht der README

## 4. Fotos zu einem Hefteintrag hinzufügen

- [x] 4.1 Plus-Button öffnet `showPhotoSourceDialog` für den Ziel-Eintrag; `pendingAppendNoteId` setzen, in `onSaveInstanceState`/Wiederherstellung sichern und in `onActivityResult` (Galerie/Kamera, inkl. Abbruch) auswerten – verifiziert manuell: Abbruch lässt Eintrag unverändert, Kamera nach Activity-Neuerstellung ordnet korrekt zu
- [x] 4.2 Anhänge-Ablauf: Bild lesen/verkleinern, lokale OCR, verschlüsseltes Foto schreiben, `appendPhotoAndSave`, bei Fehler Fotodatei löschen; danach automatisch `checkLocalQuestionModel` (Extraktion + Caption) – verifiziert manuell: Eintrag zeigt zwei Fotos, Text enthält beide Teile, Fragen neu extrahiert, manuelle Caption unverändert
- [x] 4.3 OCR-Fehler beim Anhängen: Dialog mit „Anderes Foto“ und „Foto mit Gemini auslesen“ (Zustimmung, `GeminiClient.recognizePhotoText` nur für das neue Foto), dann derselbe Anhänge-Pfad; ohne Zustimmung keine Übertragung – verifiziert manuell mit einem Foto ohne Text
- [x] 4.4 Zustimmungstext für „Text erneut analysieren“ mit Gemini nennt bei mehreren Fotos deren Anzahl – verifiziert manuell

## 5. Integration

- [x] 5.1 Gesamtprüfung: `.\gradlew.bat testBaseDebugUnitTest testNanoDebugUnitTest assembleBaseDebug assembleNanoDebug` grün; Upgrade-Test mit vorhandenen Daten einer älteren Version (Einträge laden, Caption vorbelegt, Foto anhängen, löschen entfernt alle Dateien)
