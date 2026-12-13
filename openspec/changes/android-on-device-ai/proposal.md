# Proposal

## Why

Schulbuddy benötigt heute einen Gemini-API-Schlüssel und eine Internetverbindung, um ein Hefteintragsfoto auszulesen. Ein lokaler Erkennungsweg soll Schulmaterial ohne Übertragung verarbeiten und vorhandene Fragen dort extrahieren, wo das Gerät lokale KI unterstützt.

## What Changes

- Fotos standardmäßig offline auslesen und Hefteinträge auch ohne Schlüssel oder generierte Metadaten speichern.
- Vorhandene Fragen und Arbeitsaufträge aus dem OCR-Text lokal erkennen, mit ihrer Textquelle anzeigen und getrennt von neu erzeugten Übungen speichern.
- Die Cloud bewusst auswählbar halten: Für Fragen nur OCR-Text senden, für die bestehende Cloud-Fotoanalyse das Foto nur nach gesonderter Bestätigung.
- Keine Anbindung anderer KI-Apps und keine Änderung der bestehenden Übungserstellung.

## Capabilities

### New Capabilities

- `offline-note-ocr`: Fotos standardmäßig lokal lesen und nutzbare Hefteinträge offline speichern.
- `source-question-extraction`: Vorhandene Fragen und Arbeitsaufträge lokal erkennen und ihren Status anzeigen.
- `consented-cloud-fallback`: Cloud-Alternativen nur nach ausdrücklicher, datenspezifischer Zustimmung ausführen.

### Modified Capabilities

Keine; es gibt noch keine archivierten OpenSpec-Spezifikationen.

## Impact

Betroffen sind der Android-Importfluss, die Hefteintragsansicht, das verschlüsselte Notizformat und die Gemini-Anbindung. Die bestehende Android-Mindestversion für OCR und die bestehenden Hefteinträge bleiben erhalten.
