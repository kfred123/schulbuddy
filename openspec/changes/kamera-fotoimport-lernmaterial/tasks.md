# Tasks

## 1. Sichere Kameraübergabe vorbereiten

- [x] 1.1 Einen nicht exportierten `FileProvider` mit ausschließlich dem temporären Aufnahmeordner konfigurieren und `androidx.core` nur bei fehlender direkter Verfügbarkeit ergänzen; verifizieren, dass beide App-Varianten bauen und der Provider keine anderen App-Dateien freigibt.

## 2. Galerie- und Kameraimport integrieren

- [x] 2.1 Nach gültiger Eingabe von Fach und Klassenstufe die Auswahl Galerie/Kamera anbieten, die bestehende Galerieauswahl beibehalten und für die Kamera eine temporäre Ausgabedatei samt URI vorbereiten; verifizieren, dass beide Aktionen den passenden Weg starten.
- [x] 2.2 Kameraergebnis über die gespeicherte Ausgabe-URI in denselben lokalen OCR- und Speicherablauf leiten sowie Abbruch, fehlende Kamera und Fehlerpfade ohne unvollständigen Eintrag behandeln; verifizieren, dass nur erfolgreiche OCR-Einträge entstehen und kein Foto ohne ausdrückliche Zustimmung übertragen wird.
- [x] 2.3 Temporäre Aufnahmen nach Erfolg, Abbruch, Start-/OCR-Fehler und Abschluss einer bestätigten Gemini-Ausweichanalyse bereinigen; fokussierte Tests für Ergebniszuordnung, Abbruch und Bereinigung ergänzen und die Testsuite ausführen.

## 3. Variantenübergreifend integrieren

- [x] 3.1 Galerieimport, Kameraaufnahme, Abbruch und Speicherung auf einem Gerät oder Emulator für die unterstützten App-Varianten durchspielen; verifizieren, dass Galerie und vorhandene Hefteinträge unverändert funktionieren.
