# Design

## Context

`MainActivity` erfasst Fach und Klassenstufe, öffnet danach `ACTION_OPEN_DOCUMENT` und startet bei einer zurückgegebenen URI die lokale OCR. Die Aktivität verwendet `startActivityForResult`; `pendingSubject` und `pendingGrade` halten die Zuordnung bis zum Ergebnis. Erfolgreich erkannte Fotos werden bereits verschlüsselt gespeichert. Der App-Mindeststand ist API 23.

## Goals / Non-Goals

**Goals:**
- Galerie und Kamera über eine klare Auswahl nach der Eingabe der Zuordnungsdaten anbieten.
- Beide Quellen an den vorhandenen lokalen OCR-, Fehler- und Speicherablauf anbinden.
- Aufnahmen nur temporär ablegen und den temporären Inhalt nach Abschluss des Import-/Zustimmungsablaufs bereinigen.

**Non-Goals:**
- Keine eigene Kamera-Vorschau oder -Bedienoberfläche.
- Keine Änderung am OCR-Verfahren, am Notizformat oder an der bestehenden Galerieauswahl.
- Keine automatische Übertragung eines aufgenommenen Fotos an einen externen Dienst.

## Decisions

1. **Systemdialog mit zwei Quellen.** Nach erfolgreicher Eingabe von Fach und Klassenstufe zeigt Schulbuddy Aktionen für Galerie und Kamera. Die Galerieaktion ruft den bisherigen `ACTION_OPEN_DOCUMENT`-Pfad auf. Ein eigener Kamera-Bildschirm mit CameraX würde zusätzliche Berechtigungs- und UI-Arbeit einführen, ohne für die geforderte Aufnahme nötig zu sein.
2. **Systemkamera mit privater temporärer Ausgabedatei.** Schulbuddy startet `ACTION_IMAGE_CAPTURE` mit einer Ausgabedatei im App-internen Cache und übergibt sie über `androidx.core.content.FileProvider` als URI samt Schreib-/Lesefreigabe. Der Provider wird auf den Aufnahmeordner begrenzt und nicht exportiert. So erhält die Kamera eine beschränkte Dateifreigabe; eine eigene `CAMERA`-Berechtigung ist für diesen delegierten Systemkamera-Aufruf nicht erforderlich. Falls `androidx.core` nicht bereits direkt verfügbar ist, wird es explizit als Abhängigkeit deklariert.
3. **Kamerarückgabe über die vorhandene Pipeline.** Ein eigener Rückgabecode unterscheidet die Aufnahme vom Galerieergebnis. Bei bestätigter Aufnahme wird die vorbereitete URI verwendet, auch wenn die Kamera keine URI in `Intent.data` zurückgibt. Die vorhandenen Fach-/Klassenstufenwerte werden zusammen mit dieser URI an die lokale OCR übergeben; ein abgebrochenes Ergebnis erzeugt keinen Hefteintrag.
4. **Temporäre Datei zuverlässig bereinigen.** Der Datei-URI bleibt verfügbar, solange der lokale OCR-Fehlerdialog eine ausdrücklich bestätigte Gemini-Ausweichaktion noch anbieten kann. Nach erfolgreicher Speicherung, endgültigem Abbruch oder Ende der bestätigten Ausweichanalyse wird die unverschlüsselte Zwischendatei entfernt. Fehler beim Starten der Kamera und ein nicht verfügbares Kameraangebot melden einen verständlichen Fehler und hinterlassen keinen Eintrag.

## Risks / Trade-offs

- **Kamera-Apps liefern unterschiedliche Rückgabe-Intents:** Die Ausgabe wird über die vorab angelegte URI statt über ein Thumbnail aus `Intent.data` gelesen; Rückgabepfade mit und ohne `data` prüfen.
- **Temporäre Fotos könnten bei Abbruch zurückbleiben:** Bereinigung für Abbruch, Startfehler, OCR-Erfolg und alle OCR-/Gemini-Abschlusswege abdecken; zusätzlich alte Aufnahmedateien beim nächsten Start entfernen.
- **Kamera-App nicht installiert oder URI nicht zugreifbar:** `ActivityNotFoundException` und Datei-/Lesefehler sichtbar behandeln; die Galerieoption bleibt unabhängig nutzbar.

## Migration Plan

Keine Datenmigration. Den Fotoquellen-Dialog ergänzen, den Systemkamera-Aufruf mit beschränktem `FileProvider`-Zugriff hinzufügen und die Rückgabe mit der bestehenden OCR- und verschlüsselten Speicherung verbinden. Die Galerie bleibt unverändert. Bei Rollback können Dialog und Kamera-Provider entfernt werden; bestehende Notizen und deren Format bleiben unberührt.
