# Spec Delta

## MODIFIED Requirements

### Requirement: Strukturierte Übungsgruppen erzeugen
Das System SHALL zusätzliche Übungsaufgaben als eigenständige Gruppe beim zugehörigen Hefteintrag speichern. Neue Gruppen MUST genau die gewählte Anzahl an Multiple-Choice-Fragen enthalten. Jede Frage MUST genau die gewählte Anzahl unterschiedlicher Antwortoptionen, genau eine richtige Option und eine Erklärung enthalten. Gespeicherte Gruppen früherer Versionen bleiben unverändert nutzbar.

#### Scenario: Erfolgreiche Erzeugung
- **WHEN** Lernende etwa 4 Fragen mit je 3 Antwortoptionen lokal oder nach Bestätigung der Übertragung erzeugen
- **THEN** wird genau eine neue Gruppe mit 4 Multiple-Choice-Fragen mit je 3 Antwortoptionen gespeichert und bestehende Gruppen bleiben unverändert
- **AND** beim Bearbeiten der neuen Gruppe erscheinen nur auswählbare Antworten, die ohne Cloud-Aufruf bewertet werden

#### Scenario: Ungültige Antwort oder Speicherfehler
- **WHEN** die Erzeugung eine Freitextfrage, abweichende Anzahlen oder andere ungültige Fragen liefert oder das Speichern fehlschlägt
- **THEN** wird der Fehler angezeigt und keine unvollständige neue Gruppe als erfolgreich gespeichert dargestellt

#### Scenario: Vorhandene gemischte Gruppe öffnen
- **WHEN** Lernende eine früher gespeicherte Gruppe mit Multiple-Choice- und Freitextfragen öffnen
- **THEN** bleibt sie mit beiden Fragetypen und dem bestehenden Zustimmungsablauf für die Freitextbewertung bearbeitbar
