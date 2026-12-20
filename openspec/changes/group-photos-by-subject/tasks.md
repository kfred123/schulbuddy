# Tasks

## 1. Gruppierungslogik

- [x] 1.1 Paketprivate Klasse `SubjectGroups` anlegen (Normalisierung, Gruppen sortiert nach Anzeigename, kanonische Schreibweise zu einer Eingabe); JUnit-Tests prüfen Groß-/Kleinschreibung, Leerzeichen, Sortierung, leeren Bestand und Neufach.

## 2. Kombinierte Fachauswahl

- [x] 2.1 `showNoteDetailsDialog` auf `AutoCompleteTextView` mit Liste bestehender Fächer umstellen, optional mit vorbelegtem Fach; manuell prüfen: Freitext, Auswahl aus Liste, Dropdown bei Antippen, leere Liste ohne Fehler.
- [x] 2.2 Eingegebenes Fach beim Speichern auf die kanonische Schreibweise abbilden; Test bzw. manueller Check mit „geographie“ → „Geographie“ und leerem Fach (Ablehnung wie bisher).

## 3. Kategorieansicht

- [x] 3.1 `renderNotes` auf Kategorieliste (Fach, Anzahl) umstellen und bestehende Karten in eine Methode für die Einträge einer Kategorie auslagern; prüfen: Leerhinweis, mehrere Kategorien, bestehende Daten ohne Migration.
- [x] 3.2 Geöffnete Kategorie mit Rücknavigation (Button und System-Zurück) und „＋ Foto hinzufügen“ mit vorausgewähltem Fach; prüfen, dass der neue Eintrag in derselben Kategorie landet und Rotation/Zurück funktionieren.
- [x] 3.3 Löschen des letzten Eintrags einer Kategorie führt zur Startansicht; manuell prüfen, ebenso dass Quiz, Fragen und Übungsaufgaben aus der Kategorie weiterhin funktionieren und zurückführen.

## 4. Abschluss

- [ ] 4.1 `./gradlew testDebugUnitTest` und `./gradlew assembleDebug` ausführen; beide müssen fehlerfrei durchlaufen.
