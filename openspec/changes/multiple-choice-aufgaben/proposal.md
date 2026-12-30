# Proposal

## Why

Wer zusätzliche Übungsaufgaben erstellt, muss bisher einen eigenen Aufgabenwunsch formulieren und erhält trotzdem einen vorgegebenen Mix aus Multiple-Choice- und Freitextfragen. Zwei feste Auswahlen machen die Erstellung einfacher und geben Lernenden Kontrolle über den Umfang der Übung.

## What Changes

- Der Einstellungsdialog für zusätzliche Übungsaufgaben bietet ein Zahlenfeld für 1 bis 30 Fragen und einen Schieberegler für 2 bis 8 Antwortoptionen je Frage mit Standardwert 4. Lernstoff und Thema stammen aus dem Hefteintrag.
- **BREAKING:** Neue Übungsgruppen aus diesem Dialog enthalten ausschließlich Multiple-Choice-Fragen mit genau den gewählten Anzahlen. Ein eigener Aufgabenwunsch und neue Freitextfragen entfallen.
- Die separate Auswahl zwischen lokaler Erstellung und Gemini sowie die ausdrückliche Zustimmung für Gemini bleiben erhalten. Bestehende Übungsgruppen und automatisch bei der Fotoanalyse erzeugte Quizze bleiben unverändert nutzbar.

## Capabilities

### New Capabilities

Keine.

### Modified Capabilities

- `local-exercise-generation`: Zwei feste Einstellungen statt Aufgabenwunsch und ausschließlich Multiple Choice bei der lokalen Erstellung.
- `consented-cloud-fallback`: Die Gemini-Zustimmung nennt die beiden Anzahlen statt eines Aufgabenwunschs.
- `exercise-runs`: Neue separate Übungsgruppen entsprechen exakt den gewählten Anzahlen, ohne das Format vorhandener Gruppen zu ändern.
- `learning-quizzes`: Der separate Übungsablauf bleibt verfügbar, aber nicht mehr mit Freitextvorgabe; das automatische Analyse-Quiz selbst ändert sich nicht.

## Impact

Betroffen sind der Android-Dialog, beide Generierungspfade einschließlich Antwortvalidierung, die Anzeige neuer Übungsgruppen und die README. Keine neue Abhängigkeit oder Datenmigration. `exercise-runs` und `learning-quizzes` liegen derzeit als Deltas abgeschlossener, nicht archivierter Änderungen vor; diese müssen vor der Synchronisierung der beiden Folgedeltas in die Hauptspezifikationen übernommen werden.
