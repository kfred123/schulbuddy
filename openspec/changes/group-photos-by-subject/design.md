# Design

## Context

`MainActivity.renderNotes()` rendert pro `Note` eine Karte in einer flachen Liste; das Fach ist ein freier String in `Note.subject`. Der Dialog `showNoteDetailsDialog()` nutzt dafür ein einfaches `EditText`. Die App baut ihre UI programmatisch (kein Layout-XML) und nutzt für Unterseiten `exercisePage(...)` mit Rückwärtsnavigation. Siehe proposal.md für die Motivation.

## Goals / Non-Goals

**Goals:**
- Gruppierung und Fachnormalisierung als reine, unit-testbare Logik.
- Kategorie-Ansicht wiederverwendet die bestehende Kartendarstellung.

**Non-Goals:**
- Kein neues Speicherformat, kein Umbenennen oder Zusammenführen von Fächern nachträglich.
- Keine Gruppierung nach Klassenstufe.

## Decisions

- **Gruppierung abgeleitet statt gespeichert:** Kategorien werden zur Laufzeit aus `notes` berechnet (Schlüssel = `trim().toLowerCase(Locale.GERMANY)`, Anzeigename = Schreibweise des ältesten Eintrags). Alternative: eigene Fachliste persistieren – verworfen, da Migration und Synchronisationsfehler drohen.
- **Hilfsklasse `SubjectGroups`** (paketprivat) liefert sortierte Gruppen und die kanonische Schreibweise zu einer Eingabe; wird von der Startansicht und vom Dialog genutzt und per JUnit getestet.
- **Kombinierte Auswahlbox über `AutoCompleteTextView`** mit `ArrayAdapter` und `setThreshold(0)`; Dropdown wird beim Fokus/Antippen mit `showDropDown()` geöffnet. Alternativ `Spinner` plus Freitext – verworfen, da zwei Controls unhandlicher sind.
- **Kategorie-Ansicht als eigener Zustand in `MainActivity`** (`openSubjectKey`): `renderNotes()` zeigt entweder Kategorieliste oder Einträge der offenen Kategorie mit „← Alle Fächer“ und „＋ Foto hinzufügen“; der System-Zurück-Button verlässt die Kategorie vor dem Beenden. Nach Löschen des letzten Eintrags wird `openSubjectKey` zurückgesetzt. Bestehende Zurück-Logik für Übungsseiten bleibt unverändert.
- Beim Speichern wird `Note.subject` auf die kanonische Schreibweise der bestehenden Kategorie gesetzt, damit künftige Einträge einheitlich sind; bestehende Einträge werden nicht umgeschrieben.

## Risks / Trade-offs

- [Unterschiedliche Schreibweisen im Bestand, z. B. „Mathe“ vs. „Mathematik“] → werden nicht zusammengeführt; Nutzer sehen sie als getrennte Kategorien und können künftig die Auswahlliste nutzen.
- [Zurück-Navigation kollidiert mit vorhandenem Back-Handling] → `onBackPressed`/Callback prüfen und mit Rotationstest absichern; `openSubjectKey` bleibt bei Konfigurationswechsel erhalten oder fällt sicher auf die Startansicht zurück.
