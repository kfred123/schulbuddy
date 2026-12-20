# local-exercise-generation Specification

## Purpose

Ermöglicht das Erstellen neuer Übungsaufgaben aus einem Hefteintrag direkt auf unterstützten Geräten und bündelt die Modellauswahl in einem klaren Einstieg.

## Requirements

### Requirement: Übungsaufgaben zentral erstellen
Schulbuddy MUST auf der Hefteintragskarte einen zentralen Einstieg zur Übungserstellung anbieten, über den Nutzer zwischen lokaler Erstellung und Gemini wählen können. Separate KI-Aktionen zum Erkennen vorhandener Fragen oder erneuten Auslesen des Fotos erscheinen nicht als weitere Aktionen auf dieser Karte.

#### Scenario: Lokale oder Gemini-Erstellung wählen
- **WHEN** der Nutzer die Übungserstellung auf einer Hefteintragskarte startet
- **THEN** kann er eine verfügbare lokale Erstellung oder Gemini auswählen
- **AND** vorhandene Fragen und Arbeitsaufträge bleiben von neu erstellten Übungsgruppen getrennt

### Requirement: Übungsaufgaben lokal erstellen
Auf unterstützten Geräten MUST Schulbuddy neue, zum Hefteintrag und zum Nutzerwunsch passende Übungsaufgaben lokal erstellen und als eigene Übungsgruppe speichern. Foto und Notiztext MUST für diesen lokalen Ablauf auf dem Gerät bleiben.

#### Scenario: Lokale Erstellung mit verfügbarem Modell
- **WHEN** der Nutzer lokale Übungserstellung auswählt und ein Aufgabenwunsch sowie ein verfügbares lokales Modell vorliegen
- **THEN** erstellt Schulbuddy neue Aufgaben aus dem erkannten Lernstoff und speichert sie als Übungsgruppe, ohne Foto oder Notiztext zu übertragen

#### Scenario: Lokales Modell muss geladen werden
- **WHEN** der Nutzer lokale Übungserstellung auswählt und das Modell heruntergeladen werden kann, aber noch nicht bereit ist
- **THEN** fragt Schulbuddy, ob das Modell geladen werden soll
- **AND** nach erfolgreichem Download startet die Übungserstellung automatisch

#### Scenario: Lokale KI wird nicht unterstützt
- **WHEN** das Gerät oder die gewählte App-Variante kein lokales Modell unterstützt
- **THEN** kennzeichnet Schulbuddy die lokale Erstellung als nicht verfügbar und lässt die Gemini-Auswahl unberührt

#### Scenario: Lokale Erstellung schlägt fehl
- **WHEN** das lokale Modell keine gültigen Übungsaufgaben erzeugt
- **THEN** meldet Schulbuddy den Fehler und speichert keine unvollständige Übungsgruppe
