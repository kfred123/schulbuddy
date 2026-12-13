# Tasks

## 1. Offline-OCR

- [x] 1.1 Gebündelte ML-Kit-OCR in den Fotoimport integrieren und `assembleBaseRelease` mit Android API 23 als Mindestversion erfolgreich bauen.
- [x] 1.2 OCR-Einträge ohne generierte Metadaten verschlüsselt speichern; `NoteTest` für alte Notizen und den Fragenstatus ausführen. Die Geräteprüfung nach Neustart bleibt Teil von 4.1.

## 2. Lokale Fragenextraktion

- [x] 2.1 Die Java Prompt API in einer Nano-Variante ab API 26 anbinden und `assembleBaseRelease` sowie `assembleNanoRelease` erfolgreich bauen.
- [x] 2.2 Modellstatus, ausdrücklichen Download und lokale Verarbeitung integrieren und beide Varianten kompilieren; unterstützte und nicht unterstützte Geräte bleiben Teil der Ende-zu-Ende-Prüfung 4.1.
- [x] 2.3 Quellbelege validieren und Ergebnisse getrennt von Übungen speichern; `QuestionParserTest` mit belegten, mehrzeiligen, ungültigen und leeren Treffern ausführen.

## 3. Cloud-Alternativen

- [x] 3.1 Textbasierte Cloud-Fragenextraktion und Fotoanalyse getrennt und bestätigungspflichtig integrieren; `GeminiClientRequestTest` prüft, dass der Fragenrequest nur den OCR-Text enthält.
- [x] 3.2 README und Datenschutzhinweise aktualisieren und die angegebenen Datenumfänge mit den Request-Pfaden abgleichen.

## 4. Ende-zu-Ende-Prüfung

- [ ] 4.1 Auf Android-Geräten mit und ohne Nano einen anonymisierten deutschen Hefteintrag importieren, extrahierte Ergebnisse nach Neustart öffnen und die getrennte Cloud-Übungserstellung prüfen. Unterschiede bei Druckschrift und Handschrift festhalten.
