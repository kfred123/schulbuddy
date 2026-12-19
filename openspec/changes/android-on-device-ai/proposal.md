# Proposal

## Why

Vier getrennte KI-Aktionen auf einer Hefteintragskarte sind unübersichtlich, und lokale KI kann bisher keine neuen Übungsaufgaben erstellen. Nutzer sollen Übungsaufgaben über eine klare Auswahl lokal oder mit Gemini erzeugen sowie ein gespeichertes Foto gezielt erneut auslesen können.

## What Changes

- Die vier getrennten KI-Aktionen auf der Hefteintragskarte durch einen Button zur Übungsaufgabenerstellung ersetzen, der lokal oder Gemini anbietet. Lokale Übungserstellung nutzt das Nano-Modell, sofern verfügbar; falls es geladen werden muss, startet die Erstellung nach dem Download.
- Im Dialog für erkannten Text einen erneuten Fotoauslese-Ablauf mit lokaler OCR oder Gemini anbieten. Gemini erhält das Foto nur nach ausdrücklicher Zustimmung.
- Bei geändertem OCR-Text abhängige Analyseergebnisse wie Fragen, Quizfragen, Zusammenfassung und Stichwörter verwerfen; gespeicherte Übungsgruppen als Verlauf behalten.
- Die separate Gemini-Fragenextraktion als Kartenaktion entfernen; lokale Erkennung vorhandener Aufgaben nach dem Fotoimport bleibt erhalten.
- Die bestehende Gemini-Übungserstellung als Alternative beibehalten; keine Anbindung anderer KI-Apps.

## Capabilities

### New Capabilities

- `offline-note-ocr`: Fotos standardmäßig lokal lesen und nutzbare Hefteinträge offline speichern.
- `source-question-extraction`: Vorhandene Fragen und Arbeitsaufträge lokal erkennen und ihren Status anzeigen.
- `consented-cloud-fallback`: Cloud-Alternativen nur nach ausdrücklicher, datenspezifischer Zustimmung ausführen.
- `local-exercise-generation`: Neue Übungsaufgaben mit lokaler KI erzeugen, wenn das Gerät das Modell unterstützt.

### Modified Capabilities

Keine; es gibt noch keine archivierten OpenSpec-Spezifikationen.

## Impact

Betroffen sind der Android-Import- und Reanalysefluss, die Hefteintragsansicht, die bestehende Nano-Variante, lokale und Gemini-Übungserstellung sowie Tests und Datenschutztexte. Die Android-Mindestversion für OCR und bestehende Hefteinträge bleiben erhalten.
