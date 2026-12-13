# Cloud-Alternativen mit Zustimmung

## Purpose

Schulbuddy bleibt bei Bedarf mit der bestehenden Gemini-Cloud nutzbar, ohne dass lokale Fehler oder fehlende Modelle unbemerkt eine Datenübertragung auslösen.

## ADDED Requirements

### Requirement: Aktive Zustimmung pro Cloud-Aufruf
Schulbuddy MUST eine Cloud-Analyse nur nach aktiver Auswahl und ausdrücklicher Bestätigung für den konkreten Aufruf ausführen. Die Bestätigung MUST Empfänger und zu übertragende Inhalte nennen. Nichtverfügbarkeit, Fehler, Ablehnung oder Abbruch MUST keine Übertragung auslösen.

#### Scenario: Lokales Modell fehlt und Cloud wird abgelehnt
- **WHEN** das lokale Modell nicht verfügbar ist und der Nutzer die angebotene Cloud-Analyse ablehnt
- **THEN** sendet Schulbuddy weder Foto noch OCR-Text an Google Gemini
- **AND** der bereits erkannte Text bleibt nutzbar

#### Scenario: Erneuter Aufruf nach Zustimmung
- **WHEN** der Nutzer für dieselbe Notiz später erneut eine Cloud-Analyse auswählt
- **THEN** fragt Schulbuddy erneut um Zustimmung, bevor Daten übertragen werden

### Requirement: Cloud-Fragenextraktion auf Text begrenzen
Schulbuddy MUST für die ausdrücklich gewählte Cloud-Fragenextraktion als Notizinhalt ausschließlich den OCR-Text übermitteln. Ergebnisse der Cloud MUST dieselben Anforderungen an Quellenbezug und Darstellung erfüllen wie lokale Ergebnisse.

#### Scenario: Cloud-Fallback mit vorhandenem OCR-Text
- **WHEN** der Nutzer der textbasierten Fragenextraktion über Google Gemini zustimmt und ein API-Schlüssel verfügbar ist
- **THEN** überträgt Schulbuddy für diese Analyse den erkannten Text, aber weder Foto noch andere Notizdaten

### Requirement: Cloud-Fotoanalyse gesondert bestätigen
Schulbuddy MUST die bestehende Cloud-Fotoanalyse als gesonderte Auswahl anbieten. Vor dem Senden des Fotos MUST die App ausdrücklich darauf hinweisen, dass Foto, Fach und Klassenstufe an Google Gemini übertragen werden.

#### Scenario: Lokale OCR liefert keinen Text
- **WHEN** die lokale OCR keinen Text liefert und der Nutzer anschließend die Cloud-Fotoanalyse ausdrücklich auswählt und bestätigt
- **THEN** darf Schulbuddy bei vorhandenem API-Schlüssel das Foto mit Fach und Klassenstufe an Google Gemini senden
- **AND** diese Bestätigung löst keine separate Cloud-Fragenextraktion aus

#### Scenario: Kein Cloud-Schlüssel vorhanden
- **WHEN** der Nutzer eine Cloud-Option ohne hinterlegten API-Schlüssel auswählt
- **THEN** erklärt Schulbuddy, dass hierfür ein Schlüssel nötig ist, und sendet keine Notizinhalte
- **AND** das Einrichten eines Schlüssels löst die Analyse nicht automatisch aus
