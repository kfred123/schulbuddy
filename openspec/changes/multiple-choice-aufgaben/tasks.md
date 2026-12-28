# Tasks

## 1. Generierungsvertrag

- [x] 1.1 Gemeinsame typisierte Einstellungen und den Multiple-Choice-Prompt in `ExerciseGeneration` einführen. In `GeminiClientRequestTest` prüfen, dass der Gemini-Request den Lernstoff und die gewählten Anzahlen enthält, aber weder Freitextwunsch noch Foto.
- [x] 1.2 Übungsausgaben unabhängig vom Analyse-Quiz validieren. In `GeminiClientTest` gültige Ausgaben an den Auswahlgrenzen sowie Freitextfragen, abweichende Frage- und Optionsanzahlen und ungültige Optionen oder Lösungen prüfen. Sicherstellen, dass der Analyse-Parser weiterhin beide Fragetypen verlangt.

## 2. Dialog und Speicherung

- [x] 2.1 Freitextfeld in `MainActivity` durch ein beschriftetes Zahlenfeld und einen Schieberegler mit Wertanzeige ersetzen und die Einstellungen bis zu Gemini beziehungsweise über die lokale Modellbereitschaft und einen eventuellen Download weiterreichen. Defaults, Grenzwerte, ungültige Fragenanzahl und Dialogabbruch prüfen; für die lokale Variante zusätzlich prüfen, dass ein Modelldownload die Auswahl beibehält.
- [x] 2.2 Gemini-Zustimmung und README auf die beiden Anzahlen umstellen. Prüfen, dass der Dialog Empfänger und Daten korrekt nennt und Abbruch, fehlender Schlüssel sowie lokale Fehler keinen Gemini-Aufruf auslösen.
- [x] 2.3 Nur vollständige gültige Gruppen mit einer Kurzbeschreibung aus den Anzahlen speichern, ohne das Format zu ändern. Mit `NoteTest` und `QuizFlowTest` prüfen, dass neue Gruppen wieder geladen und lokal bewertet werden, ungültige Ergebnisse und Speicherfehler keine Teilgruppe hinterlassen und bestehende gemischte Gruppen sowie reine Textläufe weiterhin geöffnet werden können.

## Workflow follow-up

- Vor der Synchronisierung oder Archivierung dieses Changes die Hauptspezifikationen für `exercise-runs` und `learning-quizzes` aus den abgeschlossenen Vorgänger-Changes übernehmen.
