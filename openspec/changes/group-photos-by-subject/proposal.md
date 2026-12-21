# Proposal

## Why

Hefteinträge erscheinen auf dem Startbildschirm bisher als flache Liste einzelner Fotos. Wer mehrere Fotos zum selben Fach hat (z. B. zweimal Geographie), verliert schnell den Überblick. Zudem muss das Fach bei jedem neuen Foto vollständig neu getippt werden, was zu Schreibvarianten führt.

## What Changes

- Die Startansicht gruppiert Hefteinträge nach Fach: Jedes Fach erscheint einmal als Kategorie mit Anzahl der Einträge. Fächer mit gleichem Namen (ohne Beachtung von Groß-/Kleinschreibung und umgebender Leerzeichen) bilden dieselbe Kategorie.
- Eine Kategorie lässt sich öffnen und zeigt die zugehörigen Hefteinträge mit den bisherigen Funktionen (Quiz, Fragen, Übungsaufgaben, Löschen). Aus der geöffneten Kategorie lässt sich direkt ein neues Foto mit vorausgewähltem Fach hinzufügen.
- Das Feld „Fach“ im Dialog „Neuer Hefteintrag“ wird zu einer kombinierten Auswahlbox: Freitext ist möglich, bestehende Fächer werden als Liste zur Auswahl angeboten.
- Bestehende gespeicherte Hefteinträge bleiben unverändert und werden automatisch gruppiert; es ist keine Datenmigration nötig. Die Klassenstufe bleibt je Hefteintrag erfasst.

## Capabilities

### New Capabilities

- `subject-grouping`: Gruppierung von Hefteinträgen nach Fach auf der Startansicht und Fachauswahl (Freitext oder bestehende Fächer) beim Hinzufügen von Fotos.

### Modified Capabilities

Keine.

## Impact

- Android: `MainActivity` (Startansicht `renderNotes`, Dialog `showNoteDetailsDialog`, neue Kategorie-Ansicht mit Rückwärtsnavigation).
- `Note` bzw. eine kleine Hilfsklasse für die Gruppierungs- und Fachnamenslogik (testbar ohne UI).
- Kein Eingriff in Speicherformat, Verschlüsselung, Gemini-Aufrufe oder Quiz-/Übungslogik.
