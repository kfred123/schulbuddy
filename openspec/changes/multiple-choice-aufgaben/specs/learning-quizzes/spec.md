# Spec Delta

## MODIFIED Requirements

### Requirement: Freie Übungsaufgaben bleiben verfügbar
Das System SHALL die separate Erstellung zusätzlicher Übungsaufgaben weiterhin anbieten. Diese Erstellung MUST ausschließlich Multiple-Choice-Fragen mit den gewählten Anzahlen erzeugen. Das automatisch bei der Lernstoffanalyse erzeugte Quiz bleibt davon unabhängig.

#### Scenario: Zusätzliche Übungsaufgaben konfigurieren
- **WHEN** Lernende für einen Hefteintrag zusätzliche Übungsaufgaben anfordern
- **THEN** können sie die Anzahl der Fragen und die Anzahl der Antwortoptionen je Frage ohne Freitexteingabe auswählen und die daraus erzeugten Aufgaben ansehen
- **AND** ein vorhandenes automatisch erzeugtes Quiz bleibt unverändert
