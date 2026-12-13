# Tasks

## 1. Datenmodell und Erzeugung

- [x] 1.1 `Note.Exercise` um eine eindeutig unterscheidbare strukturierte Fragenliste erweitern; Serialisierungstests prüfen neue Läufe, unveränderte Alttexte, gemischte Bestände und ungültige strukturierte Daten.
- [x] 1.2 `GeminiClient.generateExercises` auf strukturiertes JSON mit beiden Fragetypen und drei bis fünf validierten Fragen umstellen; Tests prüfen gültige und ungültige Antworten sowie die Berücksichtigung der eigenen Aufgabenbeschreibung.
- [x] 1.3 Erzeugung und Speichern in `MainActivity` auf das neue Modell umstellen; Tests oder gezielte Fehlerprüfungen zeigen, dass bei ungültiger Antwort und Speicherfehler keine Teilgruppe bestehen bleibt und frühere Läufe unverändert sind.

## 2. Gruppenliste und Altbestände

- [x] 2.1 Vom Hefteintrag zu einer Liste der zugehörigen Läufe navigieren und Datum sowie Aufgabenwunsch anzeigen; mit mehreren, am selben Tag erzeugten Läufen und leerem Bestand prüfen.
- [x] 2.2 Alte Textläufe in einer vollständig scrollbar lesbaren Ansicht öffnen; mit langem Alttext und erneut geladenen Daten prüfen, dass der ursprüngliche Inhalt erhalten bleibt.

## 3. Interaktive Bearbeitung

- [x] 3.1 Für einen ausgewählten strukturierten Lauf eine neue `QuizSession` starten und Fragen einzeln in einer scrollbaren bildschirmfüllenden Ansicht anzeigen; lange Fragen, Antwortoptionen, große Schrift und Tastatur auf engem Bildschirm prüfen.
- [x] 3.2 Lokale Multiple-Choice-Bewertung und Gemini-Freitextbewertung mit laufbezogener Zustimmung anbinden; Tests prüfen richtige, falsche und teilweise richtige Antworten, verweigerte Zustimmung, fehlende Eingaben sowie Bewertungsfehler mit erneutem Versuch.
- [x] 3.3 Rückmeldung mit Musterantwort vor dem Weitergehen und eine Ergebnisübersicht mit Rückkehr zur Liste darstellen; einen vollständigen Lauf mit beiden Fragetypen durchspielen.
- [x] 3.4 Temporären Zustand bei Konfigurationswechsel erhalten und beim Verlassen verwerfen; Rotation während Eingabe, Rückmeldung und Bewertung sowie Neustart bei Frage eins und verspätete Bewertung nach Verlassen prüfen.

## 4. Integration

- [x] 4.1 Bestehendes Analyse-Quiz und zusätzliche Übungsläufe gemeinsam prüfen: getrennte Daten, unveränderte Zustimmung und Bewertung sowie bestehende eigene Aufgabenbeschreibung.
