# Spec Delta

## Purpose

Zusätzliche Übungsaufgaben werden je Erzeugungslauf gesammelt, wiedergefunden und interaktiv bearbeitet.

## ADDED Requirements

### Requirement: Strukturierte Übungsgruppen erzeugen
Das System SHALL zusätzliche Übungsaufgaben anhand der eigenen Aufgabenbeschreibung als eigenständige Gruppe beim zugehörigen Hefteintrag speichern. Neue Gruppen MUST Multiple-Choice- und Freitextfragen mit Musterantworten und Erklärungen enthalten.

#### Scenario: Erfolgreiche Erzeugung
- **WHEN** Lernende nach Bestätigung der Übertragung zusätzliche Aufgaben erzeugen
- **THEN** wird genau eine neue Gruppe mit den erzeugten Fragen gespeichert und bestehende Gruppen bleiben unverändert

#### Scenario: Ungültige Antwort oder Speicherfehler
- **WHEN** die Erzeugung keine gültigen strukturierten Fragen liefert oder das Speichern fehlschlägt
- **THEN** wird der Fehler angezeigt und keine unvollständige neue Gruppe als erfolgreich gespeichert dargestellt

### Requirement: Übungsgruppen auflisten
Das System SHALL die gespeicherten Gruppen eines Hefteintrags in einer auswählbaren Liste anzeigen und die Gruppen anhand ihrer Erzeugungsinformationen unterscheidbar machen.

#### Scenario: Mehrere Erzeugungsläufe
- **WHEN** ein Hefteintrag mehrere Übungsgruppen besitzt
- **THEN** erscheint jeder Lauf als eigener auswählbarer Listeneintrag

#### Scenario: Gruppe öffnen
- **WHEN** Lernende eine interaktive Gruppe auswählen
- **THEN** navigiert das System zur ersten Frage dieser Gruppe

#### Scenario: Keine Gruppen vorhanden
- **WHEN** für einen Hefteintrag noch keine Übungsgruppe existiert
- **THEN** wird ein verständlicher Leerzustand angezeigt und die Erzeugung neuer Aufgaben bleibt möglich

### Requirement: Fragen schrittweise bearbeiten
Das System SHALL genau eine Frage mit den zugehörigen Antwortmöglichkeiten oder einem Freitextfeld anzeigen. Frage und Antwortmöglichkeiten MUST vollständig lesbar und bei Bedarf scrollbar sein; die Musterantwort bleibt bis zur Abgabe verborgen.

#### Scenario: Lange Frage
- **WHEN** eine Frage oder ihre Antwortmöglichkeiten nicht auf den Bildschirm passen
- **THEN** können Lernende den vollständigen Inhalt durch Scrollen erreichen

#### Scenario: Antwort abgeben
- **WHEN** eine gültige Antwort abgegeben und bewertet wurde
- **THEN** zeigt das System vor dem Wechsel zur nächsten Frage die Bewertung und eine verständliche Erklärung samt Musterantwort an

#### Scenario: Antwort fehlt
- **WHEN** Lernende ohne Auswahl oder ohne ausgefüllten Freitext antworten möchten
- **THEN** bleibt die aktuelle Frage geöffnet und ein Hinweis fordert zur Eingabe auf

#### Scenario: Letzte Frage beantwortet
- **WHEN** nach der Rückmeldung zur letzten Frage fortgefahren wird
- **THEN** wird eine Ergebnisübersicht angezeigt und die Rückkehr zur Gruppenliste ermöglicht

### Requirement: Antworten sicher bewerten
Das System MUST Multiple-Choice-Antworten lokal bewerten. Freitextantworten SHALL nur nach ausdrücklicher Zustimmung zur Übertragung der Frage, Musterantwort und Schülerantwort an Gemini bewertet werden.

#### Scenario: Multiple Choice bewerten
- **WHEN** eine Antwortoption ausgewählt und abgegeben wird
- **THEN** wird sie ohne Übertragung der Antwort anhand der gespeicherten Lösung als richtig oder falsch bewertet

#### Scenario: Zustimmung zu Freitext verweigert
- **WHEN** Lernende die Zustimmung zur Freitextbewertung nicht erteilen
- **THEN** wird keine Freitextantwort übertragen und der Lauf kann verlassen werden

#### Scenario: Freitextbewertung erfolgreich
- **WHEN** Lernende zustimmen und eine Freitextantwort abgeben
- **THEN** wird die Antwort als richtig, teilweise richtig oder falsch mit erklärender Rückmeldung angezeigt

#### Scenario: Freitextbewertung fehlgeschlagen
- **WHEN** die Bewertung nicht verfügbar ist oder ein ungültiges Ergebnis liefert
- **THEN** wird der Fehler angezeigt und die Eingabe kann erneut versucht werden, ohne die Frage als beantwortet abzuschließen

### Requirement: Fortschritt nur während der Bearbeitung
Das System SHALL Antworten und Fortschritt einer Bearbeitung beim Verlassen des Laufs verwerfen; die gespeicherte Übungsgruppe bleibt erhalten.

#### Scenario: Lauf erneut öffnen
- **WHEN** Lernende einen zuvor verlassenen Lauf erneut auswählen
- **THEN** beginnt die Bearbeitung wieder bei der ersten Frage ohne vorherige Antworten

### Requirement: Frühere Textläufe erhalten
Das System MUST bestehende gespeicherte Übungsläufe im bisherigen Textformat ohne Datenverlust laden und als vollständig lesbaren Text zugänglich machen.

#### Scenario: Alten Lauf auswählen
- **WHEN** Lernende einen vor dieser Änderung gespeicherten Textlauf auswählen
- **THEN** wird der vollständige ursprüngliche Text scrollbar angezeigt, ohne ihn als interaktiven Lauf auszugeben
