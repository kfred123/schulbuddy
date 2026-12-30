# Spec Delta

## ADDED Requirements

### Requirement: Umfang zusätzlicher Übungsaufgaben einstellen
Der Einstellungsdialog für zusätzliche Übungsaufgaben MUST für lokale und Gemini-Erstellung ausschließlich zwei Einstellungen anbieten: die Anzahl der Fragen und die Anzahl der Antwortoptionen, die für jede Frage gilt. Der Dialog MUST ohne Freitexteingabe auskommen.

#### Scenario: Anzahlen auswählen
- **WHEN** Lernende nach der Wahl des Erstellungswegs den Einstellungsdialog öffnen
- **THEN** können sie eine ganze Zahl von 1 bis 30 in das Fragenfeld eingeben und am Schieberegler 2 bis 8 Antwortoptionen je Frage einstellen
- **AND** der eingestellte Reglerwert wird angezeigt
- **AND** ohne Änderung sind 3 Fragen mit jeweils 4 Antwortoptionen vorausgewählt

#### Scenario: Ungültige Fragenanzahl
- **WHEN** Lernende mit leerer oder ungültiger Fragenanzahl bestätigen
- **THEN** bleibt der Einstellungsdialog mit einem Hinweis auf den gültigen Bereich geöffnet und die Generierung startet nicht

#### Scenario: Einstellungen abbrechen
- **WHEN** Lernende den Einstellungsdialog abbrechen
- **THEN** startet keine Generierung und es wird keine neue Übungsgruppe gespeichert

## MODIFIED Requirements

### Requirement: Übungsaufgaben lokal erstellen
Auf unterstützten Geräten MUST Schulbuddy neue Multiple-Choice-Aufgaben aus dem Lernstoff des Hefteintrags mit den gewählten Anzahlen lokal erstellen und als eigene Übungsgruppe speichern. Foto und Notiztext MUST für diesen lokalen Ablauf auf dem Gerät bleiben.

#### Scenario: Lokale Erstellung mit verfügbarem Modell
- **WHEN** der Nutzer die Anzahlen für die lokale Übungserstellung bestätigt und ein verfügbares lokales Modell vorliegt
- **THEN** erstellt Schulbuddy die gewählte Anzahl an Multiple-Choice-Fragen mit der gewählten Anzahl an Antwortoptionen je Frage aus dem erkannten Lernstoff und speichert sie als Übungsgruppe, ohne Foto oder Notiztext zu übertragen

#### Scenario: Lokales Modell muss geladen werden
- **WHEN** der Nutzer die Anzahlen für die lokale Übungserstellung bestätigt und das Modell heruntergeladen werden kann, aber noch nicht bereit ist
- **THEN** fragt Schulbuddy, ob das Modell geladen werden soll
- **AND** nach erfolgreichem Download startet die Übungserstellung mit den zuvor bestätigten Anzahlen automatisch

#### Scenario: Lokale KI wird nicht unterstützt
- **WHEN** das Gerät oder die gewählte App-Variante kein lokales Modell unterstützt
- **THEN** kennzeichnet Schulbuddy die lokale Erstellung als nicht verfügbar und lässt die Gemini-Auswahl unberührt

#### Scenario: Lokale Erstellung schlägt fehl
- **WHEN** das lokale Modell keine gültigen Übungsaufgaben mit den gewählten Anzahlen erzeugt
- **THEN** meldet Schulbuddy den Fehler und speichert keine unvollständige Übungsgruppe
