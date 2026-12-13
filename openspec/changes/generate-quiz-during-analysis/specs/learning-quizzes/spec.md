# Spec Delta

## Purpose

Erzeugt aus analysiertem Unterrichtsmaterial gespeicherte Quizze, mit denen Lernende ihren Wissensstand interaktiv überprüfen und Rückmeldung zu ihren Antworten erhalten können.

## ADDED Requirements

### Requirement: Quiz bei der Lernstoffanalyse erzeugen
Die Analyse SHALL ein strukturiertes Quiz aus dem erkannten Unterrichtsstoff erzeugen und mit dem zugehörigen Hefteintrag speichern. Fragen und Musterantworten MUST auf dem erkannten Lernstoff beruhen und dürfen keine unbelegten Fakten voraussetzen.

#### Scenario: Erfolgreiche Analyse stellt ein Quiz bereit
- **WHEN** ein Foto erfolgreich analysiert und als Hefteintrag gespeichert wird
- **THEN** ist ein daraus erzeugtes Quiz mit dem Hefteintrag gespeichert und ohne zusätzliche Aufgabenbeschreibung startbar

#### Scenario: Quiz kann nicht erzeugt werden
- **WHEN** die Analyse keine gültigen Quizfragen liefert
- **THEN** wird der Fehler sichtbar gemeldet und der Hefteintrag nicht als vollständig analysiert gespeichert

### Requirement: Quiz interaktiv bearbeiten
Das System SHALL ein gespeichertes Quiz Frage für Frage anzeigen, ohne die Musterantwort vor der Antwort offenzulegen. Jedes Quiz MUST Multiple-Choice- und kurze Freitextfragen enthalten.

#### Scenario: Quiz startet
- **WHEN** Lernende ein gespeichertes Quiz starten
- **THEN** sehen sie die erste Frage mit den Antwortmöglichkeiten oder einem Freitextfeld für genau diese Frage

#### Scenario: Antwort wird abgegeben
- **WHEN** Lernende eine Antwort auf die angezeigte Frage abgeben
- **THEN** wird die Antwort bewertet und verständliche Rückmeldung mit der Musterantwort angezeigt, bevor die nächste Frage erscheint

#### Scenario: Quiz ist beendet
- **WHEN** alle Quizfragen beantwortet wurden
- **THEN** zeigt das System eine Zusammenfassung des Ergebnisses und der Antworten an

### Requirement: Multiple-Choice-Antworten lokal bewerten
Das System SHALL Multiple-Choice-Antworten auf dem Gerät anhand des gespeicherten Lösungsschlüssels bewerten und dabei keine Antwort an einen externen Dienst senden.

#### Scenario: Auswahl entspricht dem Lösungsschlüssel
- **WHEN** eine ausgewählte Antwort korrekt ist
- **THEN** meldet das System die Antwort als richtig und zeigt die zugehörige Erklärung an

#### Scenario: Auswahl entspricht nicht dem Lösungsschlüssel
- **WHEN** eine ausgewählte Antwort nicht korrekt ist
- **THEN** meldet das System die Antwort als falsch und zeigt die Musterantwort mit Erklärung an

### Requirement: Freitextantworten mit Zustimmung bewerten
Das System MUST vor der ersten Freitextbewertung eines Quiz über die Übertragung an Gemini informieren und einmalig die Zustimmung einholen. Ohne Zustimmung darf keine Freitextantwort übertragen werden; nach Zustimmung werden die Antworten dieses Quiz bewertet.

#### Scenario: Zustimmung vor der ersten Freitextbewertung
- **WHEN** eine Freitextantwort erstmals in einem Quiz bewertet werden soll
- **THEN** erklärt das System, dass die Antwort zur Bewertung an Gemini gesendet wird, und fragt nach Zustimmung

#### Scenario: Zustimmung wird verweigert
- **WHEN** Lernende die Übertragung ablehnen
- **THEN** sendet das System keine Freitextantwort und ermöglicht den Abbruch des Quiz ohne Übertragung

#### Scenario: Zustimmung wird erteilt
- **WHEN** Lernende der Übertragung zustimmen
- **THEN** sendet das System die jeweilige Antwort mit der zugehörigen Frage und Musterantwort zur Bewertung an Gemini und zeigt dessen Rückmeldung an

### Requirement: Vorhandene Hefteinträge erhalten
Das System MUST vorhandene Hefteinträge ohne gespeicherte Quizdaten weiterhin laden und anzeigen können.

#### Scenario: Hefteintrag aus einer älteren App-Version
- **WHEN** ein gespeicherter Hefteintrag keine Quizdaten enthält
- **THEN** wird der Hefteintrag ohne Datenverlust angezeigt und das fehlende Quiz als nicht vorhanden behandelt

### Requirement: Freie Übungsaufgaben bleiben verfügbar
Das System SHALL die bestehende separate Erstellung zusätzlicher Übungsaufgaben mit eigener Freitextvorgabe weiterhin anbieten.

#### Scenario: Eigene Aufgabenbeschreibung verwenden
- **WHEN** Lernende für einen Hefteintrag zusätzliche Übungsaufgaben anfordern
- **THEN** können sie weiterhin eine eigene Aufgabenbeschreibung eingeben und die daraus erzeugten Aufgaben ansehen
