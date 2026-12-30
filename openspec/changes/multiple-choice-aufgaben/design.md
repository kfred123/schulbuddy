# Design

## Context

`MainActivity` wählt zuerst den Erstellungsweg und übernimmt danach einen Freitextwunsch. `ExerciseGeneration` baut daraus den gemeinsamen Prompt und nutzt `GeminiClient.parseQuizQuestions` auch für lokale Modellausgaben. Dieser Parser erzwingt drei bis fünf Fragen und beide Fragetypen, was für das automatische Analyse-Quiz weiterhin richtig ist. `Note.Exercise` speichert den Wunsch als Beschriftung sowie strukturierte Fragen oder älteren Lauftext.

## Goals / Non-Goals

**Goals:** Dieselben Einstellungen und dieselbe Ergebnisprüfung für lokale Erstellung und Gemini; bestehende Speicher- und Fehlerpfade weiterverwenden.

**Non-Goals:** Das Analyse-Quiz, die Quellfragen-Erkennung, die Freitextbewertung bestehender Gruppen oder das Speicherformat umstellen.

## Decisions

1. **Zahlenfeld, Schieberegler und gemeinsame Einstellungen.** Die Fragenanzahl wird im Zahlenfeld direkt eingegeben (1 bis 30, Startwert 3); ungültige Eingaben bleiben zur Korrektur im Dialog. Der Schieberegler zeigt die aktuelle Optionsanzahl an und erlaubt nur ganze Werte von 2 bis 8 (Startwert 4). Ein typisierter Einstellungswert begleitet die Anfrage bis zur Validierung, auch über einen lokalen Modell-Download hinweg.
2. **Getrennte Regeln für Analyse und Übungsgruppen.** `ExerciseGeneration` formuliert aus Lernstoff und Einstellungen den gemeinsamen Multiple-Choice-Prompt. Für Übungsgruppen prüft die Antwortverarbeitung zusätzlich zur gemeinsamen Fragenvalidierung (`QuizQuestion.fromJson`) den Typ und beide exakten Anzahlen. Die Analyse behält ihre eigene Prüfung auf den Fragetypmix. Eine reine Prompt-Änderung würde falsche Modellausgaben nicht abfangen; Fragen abzuschneiden oder zu ergänzen würde fehlerhafte Ausgaben verdecken.
3. **Kompatible Speicherung.** Neue Läufe speichern im bisherigen Beschriftungsfeld eine Kurzbeschreibung aus den Anzahlen statt eines Aufgabenwunschs. So bleiben Laufzeitpunkt und Umfang in der Liste erkennbar, ohne das Speicherformat zu ändern. Die bisherige Anzeige und Bewertung für gemischte Gruppen und reine Textläufe bleibt erhalten.
4. **Unveränderte Grenzen für die Übertragung.** Die separate Gemini-Zustimmung listet die Einstellungen statt des Aufgabenwunschs. Der lokale Pfad überträgt weiterhin keine Lerninhalte, und bei einem lokalen Fehler wird nicht automatisch auf Gemini gewechselt.

## Risks / Trade-offs

- [Das Modell ignoriert eine Anzahl, liefert einen gemischten Lauf oder bricht die Ausgabe ab] → Ergebnis vollständig ablehnen, verständlichen Fehler anzeigen und keine Gruppe speichern.
- [Lange strukturierte Antworten überschreiten die Modellausgabe] → Gemini erhält für große Gruppen ein höheres Ausgabebudget. Die lokale Erstellung erzeugt größere Gruppen in Blöcken von höchstens fünf Fragen und speichert erst nach erfolgreicher Prüfung aller Blöcke.
- [Der bestehende Analyse-Parser wird versehentlich gelockert] → Regressionstest für die Ablehnung eines rein aus Multiple-Choice-Fragen bestehenden Analyse-Quiz.

## Migration Plan

Keine Datenmigration. Vor dem Synchronisieren der Folgedeltas `exercise-runs` und `learning-quizzes` deren abgeschlossene Vorgänger in die Hauptspezifikationen übernehmen; das Layout-Delta für `local-exercise-generation` berührt eine andere Anforderung und bleibt erhalten.
