# Proposal

## Why

Die Hefteintragskarte auf der Hefterseite ist überladen: Quiz-Button, Übungserstellung, die Rubrik „Fragen und Arbeitsaufträge“ und ein breiter Löschen-Button verdrängen den eigentlichen Einstieg zu den Übungsgruppen. Zudem lässt sich ein Hefteintrag nicht benennen und besteht immer aus genau einem Foto, obwohl Hefteinträge häufig mehrere Seiten umfassen.

## What Changes

- Auf der Hefteintragskarte entfallen die Buttons „Quiz starten“ und „(Weitere) Übungsaufgaben erstellen“ sowie die Rubrik „Fragen und Arbeitsaufträge“.
- „Übungsgruppen ansehen“ wird zum prominenten Haupteinstieg der Karte (Button statt Textlink). Die Übungserstellung ist weiterhin über die Übungsgruppen-Seite erreichbar.
- Das Analyse-Quiz erscheint auf der Übungsgruppen-Seite als eigene, startbare Übungsgruppe.
- Extrahierte Fragen und Arbeitsaufträge werden statt auf der Karte im Dialog „Erkannten Text anzeigen“ mit ihren Quellen angezeigt.
- Der Löschen-Button wird nur noch als Icon (Papierkorb) dargestellt; daneben erscheint ein Plus-Icon-Button.
- Jeder Hefteintrag erhält eine eigene, editierbare Caption als Titel der Karte. Sie wird zunächst aus der KI-Analyse vorbelegt (Gemini-Zusammenfassung gekürzt; sonst lokale KI, falls verfügbar; sonst Fach und Datum). Ein Stift-Icon rechts neben dem Titel öffnet die Bearbeitung. Eine manuell bearbeitete Caption wird von späteren Analysen nicht überschrieben.
- Über den Plus-Button lassen sich einem Hefteintrag weitere Fotos (Galerie oder Kamera) zuordnen. Danach startet die Analyse automatisch erneut über den gesamten Hefteintrag – lokal zuerst, Gemini nur nach ausdrücklicher Zustimmung wie beim Erstimport.
- Das Datenmodell eines Hefteintrags speichert eine Liste von Fotos sowie Caption und deren Herkunft. Bestehende Einträge mit einem Foto werden ohne Datenverlust weiter geladen.

## Capabilities

### New Capabilities

- `note-entry-card`: Aufbau und Aktionen der Hefteintragskarte auf der Hefterseite, einschließlich editierbarer Caption, Icon-Aktionen und Einstieg zu den Übungsgruppen.
- `note-entry-photos`: Mehrere Fotos je Hefteintrag, das nachträgliche Hinzufügen von Fotos und die daraus folgende automatische erneute Analyse.

### Modified Capabilities

- `local-exercise-generation`: Der zentrale Einstieg zur Übungserstellung liegt nicht mehr auf der Hefteintragskarte, sondern auf der Übungsgruppen-Seite.
- `source-question-extraction`: Extrahierte Fragen werden nicht mehr auf der Karte, sondern im Dialog des erkannten Texts angezeigt; bei Textänderung durch hinzugefügte Fotos werden sie neu ermittelt.

## Impact

- Android: `MainActivity` (`renderNoteCard`, `showExerciseList`, `showRecognizedText`, Foto-Import-, Analyse- und Löschabläufe), `Note` (Fotoliste, Caption, JSON-Migration), `GeminiClient` (Caption-Feld in der Analyse), `QuestionExtraction` in den Flavors `base` und `nano` (lokale Caption-Erzeugung).
- Tests: `NoteTest` (Migration, Caption-Logik), `GeminiClientTest`/`GeminiClientRequestTest` (Analyseantwort mit Caption).
- Die nicht archivierten Changes `generate-quiz-during-analysis` (Quiz „ohne zusätzliche Aufgabenbeschreibung startbar“) und `uebungsaufgaben-pro-lauf` (Übungsgruppenliste) werden berührt: Das Quiz bleibt startbar, jedoch über die Übungsgruppenliste statt über einen Karten-Button.
- Keine neuen Abhängigkeiten; Icons werden aus Android-Systemressourcen bzw. als Vektor-Drawables bereitgestellt.
