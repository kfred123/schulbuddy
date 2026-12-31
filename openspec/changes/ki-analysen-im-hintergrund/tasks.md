# Tasks

## 1. Auftragsmodell und Speicherung

- [x] 1.1 App-weiten Koordinator mit serieller, nicht blockierender Callback-Kette und beobachtbaren Zuständen einführen. Mit verzögerten Testaufträgen prüfen, dass neue Aufträge angenommen werden und jeder nur einmal startet.
- [x] 1.2 Auftragsdaten verschlüsselt, atomar und ohne Backup speichern. Wiederherstellungstests decken offene, abgeschlossene und entfernte Aufträge sowie Neustart unmittelbar nach einem endgültigen Ergebnis-Commit ab; kein gespeicherter Auftrag wird automatisch neu gestartet.
- [x] 1.3 Ergebnis-Commits mit Änderungen und Löschungen am Hefteintrag abstimmen. Tests mit geänderter Textrevision, manueller Bezeichnung, gelöschtem Eintrag und Speicherfehler prüfen die sichere Zuordnung und den Abschlussstatus.

## 2. Analysepfade umstellen

- [x] 2.1 Erstimport, zusätzliche Fotos und erneutes Auslesen lokal und mit Gemini einreihen, flüchtige Fotoquellen übernehmen und lokale Folgeanalysen im selben Auftrag ausführen. Pfade mit verzögerter OCR, leerem Text, ungeändertem und geändertem Text sowie Modellstatus prüfen; nutzbaren OCR-Text und vorhandene Ergebnisse nach den bestehenden Regeln erhalten.
- [x] 2.2 Lokale und Gemini-Übungserstellung einschließlich bestätigtem Modell-Download in den Koordinator verlagern. Prüfen, dass ein erfolgreicher Auftrag genau eine Übungsgruppe speichert, Fehler keine unvollständige Gruppe erzeugen und abgelehnte Cloud-Zustimmung keine Anfrage startet.
- [x] 2.3 In `GeminiClient` für Fotoanalyse, Texterkennung und Übungserstellung jedes Umfangs das Antwort-Timeout von `300_000` ms setzen. Mit kontrollierter Anfrage bzw. simulierter Zeitüberschreitung Timeout-Wert, Fehlerstatus und unveränderte Profile für Verbindungsaufbau und Freitextbewertung prüfen.

## 3. Overlay und Auftragsliste

- [x] 3.1 Gemeinsames unteres Overlay mit Zählern und System-Inset in die Android-Ansichten einbauen. Zählertest für null, einen und mehrere Aufträge sowie für Statuswechsel; auf kleinen Bildschirmen prüfen, dass Bedienelemente erreichbar bleiben.
- [x] 3.2 Vollständige Liste mit Auftragstyp, Status und Fehleraktionen bereitstellen. Direkte Navigation anhand der Hefteintrags-ID aus einem anderen Fach, Rücknavigation und fehlende Ziele prüfen.
- [x] 3.3 Rechtswischen und zugängliche Entfernen-Aktion auf erledigte Aufträge begrenzen. Prüfen, dass der Eintrag auch nach Neustart fehlt und Hefteintrag sowie Übungsgruppen erhalten bleiben.
- [x] 3.4 Die neuen Abläufe in der `README.md` dokumentieren, insbesondere Overlay, Neustartverhalten, Diagnosezugang und unveränderte Cloud-Einwilligung; Beschreibungen mit den sichtbaren Bedienelementen abgleichen.

## 4. Integrierte Android-Abläufe

- [ ] 4.1 In Basis- und Nano-Variante die betroffenen Pfade zusammen prüfen: Während einer verzögerten Analyse navigieren, weitere Arbeit einreihen, die App drehen und minimieren, vom Overlay zum richtigen Hefteintrag springen und nach Prozessende den unterbrochenen Status ohne erneute Datenübertragung sehen.
