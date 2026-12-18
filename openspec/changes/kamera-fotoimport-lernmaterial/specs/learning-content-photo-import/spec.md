# Spec Delta

## Purpose

Ermöglicht das Erstellen eines Hefteintrags aus einem vorhandenen Galeriefoto oder einem direkt in der App aufgenommenen Foto. Beide Wege verwenden denselben lokalen Importablauf.

## ADDED Requirements

### Requirement: Fotoquelle für einen Hefteintrag wählen
Schulbuddy MUST nach Eingabe von Fach und Klassenstufe die Wahl zwischen einem vorhandenen Foto und einer neuen Kameraaufnahme anbieten.

#### Scenario: Vorhandenes Foto auswählen
- **WHEN** der Nutzer die Fotoquelle für einen neuen Hefteintrag auswählt und Galerie wählt
- **THEN** öffnet Schulbuddy die vorhandene Fotoauswahl und verarbeitet ein gewähltes Foto wie bisher

#### Scenario: Neues Foto aufnehmen
- **WHEN** der Nutzer die Fotoquelle für einen neuen Hefteintrag auswählt und Kamera wählt
- **THEN** startet Schulbuddy die Kamera zur Aufnahme eines neuen Fotos

### Requirement: Kameraaufnahme lokal importieren
Schulbuddy MUST ein erfolgreich aufgenommenes Foto mit dem ausgewählten Fach und der Klassenstufe in denselben lokalen OCR- und Speicherablauf wie ein Galeriefoto übergeben.

#### Scenario: Erfolgreiche Kameraaufnahme
- **WHEN** der Nutzer ein Foto mit der gestarteten Kamera aufnimmt und bestätigt
- **THEN** liest Schulbuddy den Text lokal aus und speichert den erfolgreichen Hefteintrag samt Foto verschlüsselt, ohne das Foto automatisch an einen externen Dienst zu übertragen

### Requirement: Abbruch und nicht verfügbare Fotoquelle behandeln
Schulbuddy MUST einen abgebrochenen Fotoauswahl- oder Kameraablauf ohne Speichern eines unvollständigen Hefteintrags beenden und eine nicht verfügbare gewählte Quelle kenntlich machen.

#### Scenario: Kameraaufnahme abbrechen
- **WHEN** der Nutzer die Kamera ohne bestätigte Aufnahme schließt
- **THEN** bleibt die App ohne neuen Hefteintrag und ermöglicht eine erneute Fotoquellenwahl

#### Scenario: Kamera nicht verfügbar
- **WHEN** auf dem Gerät keine Kamera-App für die Aufnahme verfügbar ist
- **THEN** informiert Schulbuddy den Nutzer und speichert keinen unvollständigen Hefteintrag
