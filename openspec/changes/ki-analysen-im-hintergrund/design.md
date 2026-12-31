# Design

## Context

`MainActivity` führt Foto- und KI-Arbeit bereits über einen einzelnen Executor aus. Die Activity besitzt aber den Executor und den Fortschrittsdialog; `onDestroy()` beendet den Executor, und mehrere Erfolgs- und Fehlerpfade koppeln Speichern oder Folgeschritte an UI-Callbacks. Die Hefteinträge haben stabile UUIDs und werden verschlüsselt über `AtomicFile` gespeichert. `GeminiClient` nutzt derzeit Antwort-Timeouts von 60 und 120 Sekunden sowie einen separaten Verbindungs-Timeout.

## Goals / Non-Goals

**Goals:** Ausführung und Speichern von der Lebensdauer einer Activity trennen. Aufgabenstatus und gespeicherte Ergebnisse konsistent halten, ohne bestehende Regeln für OCR, Modellstatus, Titel, Quizze und Übungsgruppen zu verändern.

**Non-Goals:** Kein garantierter Weiterlauf nach Android-Prozessende, keine automatische Wiederholung, keine Änderung der interaktiven Freitextbewertung oder der Datenübertragung für lokale Vorgänge.

## Decisions

1. **App-weiter Koordinator, serielle Ausführung.** Ein vom Anwendungskontext gehaltener Koordinator übernimmt die Auftragswarteschlange und ruft die vorhandenen OCR-, Gemini- und Nano-Pfade auf. Die Activity beobachtet ihren Zustand und hält nur die Nutzereingaben und Einwilligungen. Nano-Callbacks bilden eine Kette, die den Auftrag bis zum Abschluss besitzt; der Einzel-Executor darf dabei nicht auf einen Callback blockierend warten, der denselben Executor benötigt. Gegenüber parallelen Jobs vermeidet dies Konflikte bei Foto- und Textrevisionen und zusätzliche gleichzeitige Modellaufrufe. WorkManager bzw. ein Foreground Service wären für garantierte Wiederaufnahme nötig, die hier nicht vorgesehen ist.
2. **Stabile Referenzen und verschlüsselte Persistenz.** Für neue Importe vor Arbeitsbeginn eine Hefteintrags-ID reservieren und flüchtige Kamera- oder Galerie-URIs zugriffssicher übernehmen; bis zum erfolgreichen Import bleibt die ID ohne navigierbares Ziel. Aufträge speichern nur notwendige Metadaten wie IDs, Typ, Status und Ergebnisreferenz, keine Lerntexte oder API-Schlüssel. Die verschlüsselte, atomare Ablage nutzt die bestehenden Speichermuster und bleibt von Backups ausgeschlossen. Vor einem Ergebnis-Commit Ziel und relevante Foto-/Textrevision prüfen; neue, manuell gesetzte Bezeichnungen erhalten. Nach Prozessende offene Aufträge beim Laden als unterbrochen abschließen. Für einen schon gespeicherten Ergebnis-Commit dient die Auftrags-ID im Ergebnis als Abgleich, damit ein Neustart zwischen Ergebnis- und Statusspeicherung keinen zweiten Lauf oder falschen Abschluss erzeugt. Eine reine Activity- oder ViewModel-Liste würde die Wiederherstellung nicht abdecken.
3. **Dauerhafte UI am Bildschirmrand.** Gemeinsamen Root-Container für die Bildschirmansichten mit Platz für den Zähler und System-Inset verwenden, statt das Overlay pro Seite zu duplizieren. Die vollständige Liste liest dieselbe Zustandsquelle. Beim Antippen anhand der ID die bestehende Fachansicht öffnen und direkt zur passenden Karte scrollen; keine neue Einzelansicht einführen. Die bestehende Zurück-Navigation bleibt erhalten. Rechtswischen und eine zugängliche Entfernen-Aktion werden nur für terminale Aufträge angeboten. Hintergrundabschlüsse lösen weder globale Fehlerdialoge noch einen automatischen Bildschirmwechsel aus; Hinweise und bestehende Fehleraktionen liegen am Auftrag.
4. **Gezieltes Gemini-Timeout.** Ein gemeinsames Antwort-Timeout von `300_000` ms für `analyze`, `recognizePhotoText` und `generateExercises` setzen. Die 20 Sekunden für den Verbindungsaufbau und die 60 Sekunden für Freitextbewertung bleiben separat. Die bestehende Verbindungsdiagnostik erfasst die Timeout-Phase weiter. Das Antwort-Timeout ist das Lese-Timeout der Anfrage, keine globale Fünf-Minuten-Grenze einschließlich Wartezeit in der Queue oder lokaler Verarbeitung.

## Risks / Trade-offs

- **Ergebnis liegt vor, ein Folgeschritt schlägt fehl** → Bestehende Teilergebnisse wie erfolgreich gespeicherte OCR erhalten; den konkreten Modell- oder Fehlerstatus in der Auftragsliste ausweisen und den Auftrag nicht als vollständig erfolgreich markieren.
- **Ziel wird während der Ausführung bearbeitet oder gelöscht** → Alle Speicherpfade, auch Bearbeiten und Löschen, mit dem Ergebnis-Commit koordinieren; vor Cloud-Ausführung prüfen, ob die freigegebenen Eingaben noch gelten. Späte Ergebnisse verwerfen und gestaffelte Importdateien freigeben.
- **Lokaler Fotoimport schlägt fehl** → Das Foto nicht für einen späteren Versuch behalten. Die Liste bietet eine erneute Bildauswahl an; Gemini bleibt eine separate, ausdrücklich zu bestätigende Auswahl.
- **Foto ist schon gespeichert, lokale Folgeanalyse scheitert** → Die verschlüsselte Fotoreferenz identifiziert den ursprünglichen Auftrag. Eine manuell gestartete Folgeanalyse arbeitet mit dem gespeicherten Text und übernimmt die Entscheidung zur Bezeichnung, ohne das Foto erneut anzuhängen.
- **Android beendet den Prozess zwischen zwei Speicherschritten** → Auftrags- und Ergebnis-ID beim Laden abgleichen, offene Aufträge als unterbrochen ausweisen und keine Cloud-Einwilligung für einen späteren Aufruf wiederverwenden.

## Migration Plan

Die neue Auftragsablage beim ersten Start leer anlegen. Bestehende Hefteinträge unverändert laden; zusätzliche Zuordnungsdaten optional lesen. Bei Rückkehr zu einer älteren App-Version bleiben bestehende Hefteintragsdaten lesbar, allerdings ohne Anzeige der neuen Auftragsliste.
