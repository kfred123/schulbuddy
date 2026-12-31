# Proposal

## Why

Längere Fotoanalysen und die Übungserstellung blockieren Schulbuddy heute mit einem modalen Fortschrittsdialog. Lernende sollen währenddessen weiterarbeiten und später sehen können, welche Aufträge noch laufen und welche Ergebnisse vorliegen.

## What Changes

- Lokale und Gemini-Analysen von Arbeitsblättern sowie die separate lokale und Gemini-Übungserstellung laufen als Hintergrundaufträge statt in einem Fortschrittsdialog. Eingabe- und Einwilligungsdialoge bleiben bestehen.
- Ein kleines Overlay am unteren Bildschirmrand zeigt nur die Anzahl erledigter und offener Analysen. Antippen öffnet die vollständige Auftragsliste; Antippen eines Eintrags führt zum zugehörigen Hefteintrag. Erledigte Einträge lassen sich nach rechts aus der Liste wischen, ohne Ergebnisse zu löschen.
- Die Auftragsliste bleibt nach einem App-Neustart erhalten. Unterbrochene Arbeit wird erkennbar, statt als laufend oder erfolgreich angezeigt zu werden.
- Gemini erhält für Hintergrundanalysen und Übungserstellung fünf Minuten Antwort-Timeout; die Bewertung einzelner Freitextantworten und ihr Timeout bleiben unverändert.

## Capabilities

### New Capabilities

- `background-analysis-tasks`: Persistente Auftragsliste mit nicht blockierender Ausführung, Statusübersicht, Navigation und Entfernen abgeschlossener Aufträge.

### Modified Capabilities

## Impact

Betroffen sind die Android-Oberfläche und die Ausführung der Analysepfade in `MainActivity`, lokale OCR und Gemini Nano, die Gemini-Aufrufprofile sowie die verschlüsselte Speicherung von Aufträgen und Ergebnissen. Bestehende Regeln zur Cloud-Einwilligung und Ergebnisverarbeitung bleiben gültig. Nicht im Umfang sind Antwortbewertungen, eigenständige Modellverwaltung und iOS.
