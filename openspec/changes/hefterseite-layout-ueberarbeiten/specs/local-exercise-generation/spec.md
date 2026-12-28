# Spec Delta

## MODIFIED Requirements

### Requirement: Übungsaufgaben zentral erstellen
Schulbuddy MUST auf der Übungsgruppen-Seite eines Hefteintrags einen zentralen Einstieg zur Übungserstellung anbieten, über den Nutzer zwischen lokaler Erstellung und Gemini wählen können. Die Hefteintragskarte enthält keinen eigenen Button zur Übungserstellung; separate KI-Aktionen zum Erkennen vorhandener Fragen oder erneuten Auslesen des Fotos erscheinen nicht als weitere Aktionen auf der Karte.

#### Scenario: Lokale oder Gemini-Erstellung wählen
- **WHEN** der Nutzer die Übungserstellung auf der Übungsgruppen-Seite eines Hefteintrags startet
- **THEN** kann er eine verfügbare lokale Erstellung oder Gemini auswählen
- **AND** vorhandene Fragen und Arbeitsaufträge bleiben von neu erstellten Übungsgruppen getrennt

#### Scenario: Keine Übungserstellung auf der Karte
- **WHEN** die Hefterseite eine Hefteintragskarte anzeigt
- **THEN** enthält die Karte keinen Button „Übungsaufgaben erstellen“ oder „Weitere Übungsaufgaben erstellen“
