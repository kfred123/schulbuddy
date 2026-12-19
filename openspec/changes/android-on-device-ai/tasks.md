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

## 5. Lokale Übungserstellung und Auswahl

- [x] 5.1 Strukturierte lokale Übungserstellung in der Nano-Variante ergänzen, Ausgaben mit denselben Quizregeln validieren und als eigene Übungsgruppen speichern; Parser- und Übungstests sowie `assembleNanoRelease` müssen erfolgreich sein.
- [x] 5.2 Die vier separaten KI-Aktionen auf der Hefteintragskarte durch einen nativen Auswahlbutton für lokale oder Gemini-Übungserstellung ersetzen; Modellstatus und Download müssen bei Erfolg automatisch in die lokale Erstellung übergehen, während die Basisvariante lokale Nichtverfügbarkeit meldet. Beide Varianten bauen und Auswahl-/Abbruchpfade prüfen.
- [x] 5.3 Gemini-Übungserstellung über den zentralen Einstieg mit ausdrücklicher Datenzustimmung absichern und Datenschutz-/Hilfetexte anpassen; Request-Tests müssen lokale Übertragungsfreiheit und Gemini-Datenumfang abdecken.

## 6. Erneutes Auslesen gespeicherter Fotos

- [x] 6.1 Gemini-OCR für ein gespeichertes Foto ohne Nebenanalysen ergänzen und den Request prüfen; der Upload darf ausschließlich nach Bestätigung starten.
- [x] 6.2 Im Dialog für erkannten Text „Text erneut analysieren“ mit lokaler oder Gemini-Auswahl ergänzen; bei unverändertem Text Analyseergebnisse bewahren, bei geändertem Text Fragen, Quizfragen, Zusammenfassung und Stichwörter löschen und Übungsgruppen behalten. Fehler-/Rollback- und Textänderungsfälle testen.
- [x] 6.3 Datenschutz- und Nutzertexte für erneute lokale OCR und bestätigten Gemini-Foto-Upload aktualisieren; die dokumentierten Datenflüsse mit den Requests abgleichen.

## 7. Geräteintegration

- [ ] 7.1 Auf unterstütztem und nicht unterstütztem Gerät Modellverfügbarkeit, Download mit anschließendem automatischem Erstellen, lokale Übungsgruppen, Gemini-Zustimmung sowie lokales und bestätigtes erneutes Fotoauslesen mit unverändertem und geändertem Text prüfen.
