# Offline-OCR für Hefteinträge

## Purpose

Hefteintragsfotos lassen sich ohne Internet oder API-Schlüssel als Text erfassen, ohne das Foto an einen externen Dienst zu senden.

## ADDED Requirements

### Requirement: Offline-Fotoimport als Standard
Schulbuddy MUST Fotos standardmäßig auf dem Gerät auslesen. Die lokale OCR MUST ab Android API 23 unmittelbar nach der App-Installation ohne Modell-Download, Internetverbindung oder Gemini-API-Schlüssel nutzbar sein.

#### Scenario: Erster Import ohne Internet
- **WHEN** der Nutzer im Flugmodus und ohne API-Schlüssel ein lesbares Foto eines deutschsprachigen Hefteintrags importiert
- **THEN** zeigt Schulbuddy den erkannten Text an, ohne einen externen Dienst aufzurufen

### Requirement: Hefteintrag unabhängig von KI-Ausgaben speichern
Schulbuddy MUST einen erfolgreich erkannten Text samt Foto verschlüsselt speichern können, auch wenn Fragenextraktion, Zusammenfassung oder Stichwörter fehlen. Vorhandene Hefteinträge MUST weiterhin mit ihren bisherigen Daten geöffnet werden können.

#### Scenario: Speichern ohne generative KI
- **WHEN** die OCR Text liefert, aber keine weiteren KI-Ergebnisse verfügbar sind
- **THEN** kann der Nutzer den Hefteintrag speichern und nach einem App-Neustart mit Foto und OCR-Text wieder öffnen

#### Scenario: Bestehende Daten nach einem Update
- **WHEN** ein früher gespeicherter Hefteintrag geöffnet wird
- **THEN** bleiben Foto, Text, Zusammenfassung, Stichwörter und vorhandene Übungen zugänglich

### Requirement: Fehlgeschlagene OCR kenntlich machen
Schulbuddy MUST einen fehlgeschlagenen oder leeren OCR-Lauf kenntlich machen und eine erneute Bildauswahl erlauben. Die App MUST den Lauf weder als erfolgreich speichern noch automatisch in die Cloud wechseln.

#### Scenario: Kein Text erkennbar
- **WHEN** ein leeres oder unlesbares Bild keinen OCR-Text liefert
- **THEN** meldet Schulbuddy, dass kein Text erkannt wurde, und bietet eine erneute Bildauswahl an
- **AND** es entsteht kein als erfolgreich ausgewiesener OCR-Eintrag und es werden keine Bilddaten übertragen

### Requirement: Gespeichertes Foto erneut lokal auslesen
Schulbuddy MUST im Dialog für erkannten Text eine Aktion „Text erneut analysieren“ anbieten, über die der Nutzer lokale OCR oder Gemini wählen kann. Bei lokaler Wahl MUST Schulbuddy das verschlüsselt gespeicherte Foto erneut auslesen und den erkannten Text nur nach erfolgreicher OCR aktualisieren.

#### Scenario: Erneute lokale OCR liefert denselben Text
- **WHEN** der Nutzer die erneute lokale Analyse auswählt und die OCR denselben Text erkennt
- **THEN** bleibt der gespeicherte Text unverändert und vorhandene Analyseergebnisse sowie Übungsgruppen bleiben erhalten

#### Scenario: Erneute Analysemodus wählen
- **WHEN** der Nutzer im Textdialog „Text erneut analysieren“ auswählt
- **THEN** kann er lokale OCR oder Gemini als Analyseweg wählen
- **AND** eine Gemini-Übertragung startet nur nach der Zustimmung gemäß der Cloud-Anforderungen

#### Scenario: Erneute lokale OCR liefert geänderten Text
- **WHEN** die erneute lokale OCR einen anderen Text erkennt
- **THEN** ersetzt Schulbuddy den gespeicherten Text und verwirft dazugehörige Fragen, Quizfragen, Zusammenfassung und Stichwörter
- **AND** gespeicherte Übungsgruppen bleiben als Verlauf erhalten

#### Scenario: Erneute lokale OCR schlägt fehl
- **WHEN** die erneute lokale OCR keinen Text erkennt oder fehlschlägt
- **THEN** bleibt der bisher gespeicherte Text und dessen Analysezustand unverändert
