# Design

## Context

`Note.Exercise` speichert je Lauf Aufgabenwunsch, Zeitstempel und einen unstrukturierten Text. `MainActivity` zeigt diese Texte in Dialogen; `GeminiClient.generateExercises` fordert nummerierten Freitext an. Das getrennte Analyse-Quiz verwendet bereits validierte `QuizQuestion`-Objekte, `QuizSession`, lokale Multiple-Choice-Bewertung und Gemini-Freitextbewertung mit Zustimmung. Die Motivation steht im Proposal; der noch offene Change `generate-quiz-during-analysis` bleibt unverändert.

## Goals / Non-Goals

**Goals:**
- Neue strukturierte Gruppen dauerhaft speichern, Altbestände ohne Datenverlust laden und beide Formate eindeutig unterscheiden.
- Die bestehende Quizlogik soweit passend wiederverwenden, ohne das Analyse-Quiz zu verändern.
- Lange Inhalte und Bedienung auch bei begrenztem Platz zugänglich machen.

**Non-Goals:**
- Alte Freitextläufe automatisch interpretieren oder in interaktive Fragen umwandeln.
- Antworten oder Bearbeitungsstände dauerhaft speichern.
- iOS oder zusätzliche externe Dienste einführen.

## Decisions

1. **Datenmodell:** `Note.Exercise` erhält eine explizit unterscheidbare strukturierte Variante mit Fragenliste, während das bisherige `text`-Format weiterhin lesbar bleibt. Aufgabenwunsch und Zeitstempel bleiben als Laufmetadaten erhalten. Neue Einträge müssen vollständig validiert sein, bevor sie gespeichert werden; fehlerhafte strukturierte Daten dürfen nicht still als Alttext gelten. Eine automatische Konvertierung bestehender Texte wäre unzuverlässig und ist ausgeschlossen.
2. **Erzeugung:** Gemini erhält weiterhin Hefteintrag und eigenen Aufgabenwunsch nach der bestehenden Bestätigung, liefert aber strukturiertes JSON mit Multiple-Choice- und Freitextfragen. Das bestehende Fragenmodell und seine Validierung werden wiederverwendet; die bestehende Größenordnung von drei bis fünf Fragen bleibt erhalten. Ungültige Antworten und Speicherfehler werden sichtbar gemeldet, ohne eine Teilgruppe anzulegen. Freitext nachträglich anhand von Nummerierung zu zerlegen wäre nicht robust.
3. **Navigation:** Die Hefteintragsansicht führt in eine separate Liste der zugehörigen Läufe. Datum und Aufgabenwunsch unterscheiden Einträge auch bei gleichem Datum. Die Auswahl öffnet einen bildschirmfüllenden, scrollbar aufgebauten Bearbeitungsablauf; alte Läufe öffnen eine ebenfalls vollständig scrollbar lesbare Textansicht. Eine bloße Vergrößerung des bisherigen Ergebnisdialogs löst weder Navigation noch Bearbeitung.
4. **Bearbeitung und Datenschutz:** Eine neue `QuizSession` pro Start verwaltet Fortschritt und Bewertungen im Speicher; Anzeige und Navigation werden mit der vorhandenen Quizlogik geteilt oder daraus gezielt wiederverwendet. Multiple Choice wird lokal bewertet. Vor der ersten möglichen Freitextübertragung wird für den aktuellen Lauf über die übertragenen Daten informiert und explizite Zustimmung eingeholt. Fehler bei der Onlinebewertung erlauben erneutes Versuchen ohne Fortschritt. Die Ergebnisübersicht führt zurück zur Liste.
5. **Lebenszyklus:** Konfigurationswechsel während einer aktiven Bearbeitung sollen laufende Eingaben, Rückmeldung und gegebenenfalls laufende Bewertung erhalten; explizites Verlassen verwirft den temporären Zustand und ein erneuter Start beginnt bei Frage eins. Prozessende erfordert keine Wiederherstellung. Eine dauerhafte Fortschrittsspeicherung ist nicht vorgesehen.

## Risks / Trade-offs

- [Modellantwort ist ungültig oder unvollständig] → Strukturiertes Ergebnis vollständig prüfen, Fehler anzeigen und nichts teilweise speichern.
- [Ältere App-Versionen kennen das neue Laufmodell nicht] → Alttexte unverändert erhalten und vor einem Rollback Datensicherung empfehlen; keine verlustfreie Rückwärtskompatibilität für neu erzeugte strukturierte Läufe behaupten.
- [Lange Texte oder Tastatur verdecken Inhalte] → Scrollbare Inhalte und sichtbare Navigation auf kleinen Displays und bei großer Schrift prüfen.
- [Unterbrechung einer laufenden Bewertung] → Zustandszuordnung an den aktuellen Lauf und Fehler-/Retry-Pfad prüfen; beim Verlassen keine verspätete Rückmeldung in einen anderen Lauf übernehmen.

## Migration Plan

Beim Laden werden bisherige Einträge anhand ihres vorhandenen Textformats als Altbestand behandelt; sie bleiben beim erneuten Speichern erhalten. Neue Läufe werden im strukturierten Format abgelegt. Bei Rückkehr zu einer älteren App-Version ist eine Sicherung der Daten erforderlich, da diese das neue Format nicht unterstützt.
