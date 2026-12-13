# Proposal

## Why

Zusätzliche Übungsaufgaben werden bisher als zusammenhängender Text in einem Dialog angezeigt und sind dort teilweise abgeschnitten. Eine übersichtliche Sammlung je Erzeugungslauf und ein schrittweiser Bearbeitungsablauf machen die Aufgaben zugänglich und direkt überprüfbar.

## What Changes

- Jeder neue Erzeugungslauf speichert seine strukturierten Multiple-Choice- und Freitextfragen als eigene Gruppe beim zugehörigen Hefteintrag.
- Eine Liste der Übungsgruppen ermöglicht die Auswahl eines Laufs und die Navigation in dessen Aufgaben.
- Lernende beantworten jeweils eine vollständig lesbare Frage und erhalten vor der nächsten Frage eine Rückmeldung zur Antwort.
- Bereits gespeicherte Textläufe bleiben lesbar; ihr Text wird nicht automatisch in Fragen umgewandelt.
- Der Bearbeitungsfortschritt wird beim Verlassen verworfen. Die bestehende Freitextvorgabe für zusätzliche Aufgaben bleibt erhalten.

## Capabilities

### New Capabilities

- `exercise-runs`: Speicherung, Auflistung und interaktive Bearbeitung zusätzlicher Übungsaufgaben je Erzeugungslauf einschließlich Altbeständen.

### Modified Capabilities

Keine.

## Impact

- Android: Darstellung und Navigation in `MainActivity`, Datenmodell und Persistenz in `Note` sowie Aufgabenerzeugung und Bewertung über `GeminiClient`.
- Die vorhandenen Klassen `QuizQuestion` und `QuizSession` sowie die Einwilligung und Bewertung des Analyse-Quiz sind wiederzuverwenden, ohne dessen Verhalten zu verändern.
- Der noch nicht archivierte Change `generate-quiz-during-analysis` verlangt weiterhin eine eigene Aufgabenbeschreibung für zusätzliche Übungsaufgaben; diese Fähigkeit bleibt bestehen.
