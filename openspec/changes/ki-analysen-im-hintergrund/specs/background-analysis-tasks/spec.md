# Spec Delta

## Purpose

Lernende können Schulbuddy während einer Analyse weiterverwenden und später nachvollziehen, welche Aufträge offen oder abgeschlossen sind und zu welchem Hefteintrag sie gehören.

## ADDED Requirements

### Requirement: Analysen im Hintergrund ausführen
Schulbuddy MUST Fotoimport, Fotoerweiterung, erneute Texterkennung, lokale Fragenextraktion und Bezeichnungsvorschläge sowie zusätzliche Übungserstellung ohne modalen Fortschrittsdialog ausführen. Zusammengehörige automatische Analyseschritte SHALL als ein Auftrag erscheinen. Eingaben, Modellfreigaben und ausdrückliche Cloud-Einwilligungen bleiben erforderlich.

#### Scenario: Lokaler Fotoimport mit Folgeanalyse
- **WHEN** Lernende einen Fotoimport starten und darauf eine lokale Fragenextraktion und ein Bezeichnungsvorschlag folgen
- **THEN** können sie sofort weiter navigieren und sehen für den Ablauf nur einen Auftrag
- **AND** die Auswertung läuft beim Minimieren und bei einer Bildschirmdrehung weiter, solange der App-Prozess lebt

#### Scenario: Weitere Analysen und Übungen starten
- **WHEN** während einer laufenden Analyse ein weiteres Foto hinzugefügt, Text erneut analysiert oder zusätzliche Übungen angefordert werden
- **THEN** lässt sich der neue Auftrag unabhängig vom laufenden Auftrag einstellen und erscheint als offen
- **AND** für Gemini erfolgt keine Übertragung ohne Einwilligung für den konkreten Aufruf

#### Scenario: Lokales Modell wird benötigt
- **WHEN** das lokale Modell für eine ausdrücklich gewählte Übungserstellung erst nach Zustimmung geladen werden muss
- **THEN** startet die Übungserstellung nach erfolgreichem Download ohne blockierenden Fortschrittsdialog für diesen Auftrag

### Requirement: Status am unteren Rand zusammenfassen
Schulbuddy MUST bei vorhandenen Aufträgen ein kleines, nicht blockierendes Overlay am unteren Bildschirmrand anzeigen. Es SHALL ausschließlich die Anzahl erledigter und offener Analysen zeigen. Wartende und laufende Aufträge gelten als offen; erfolgreiche, fehlgeschlagene und unterbrochene Aufträge gelten als erledigt.

#### Scenario: Mehrere Aufträge mit unterschiedlichen Zuständen
- **WHEN** drei Aufträge abgeschlossen sind und vier warten oder laufen
- **THEN** zeigt das Overlay „3 erledigte Analysen, 4 offene“ und aktualisiert die Zahlen bei Statuswechseln
- **AND** ohne Einträge bleibt das Overlay ausgeblendet

### Requirement: Aufträge öffnen und ausblenden
Antippen des Overlays MUST die vollständige Auftragsliste öffnen. Diese SHALL je Auftrag den Typ, den Bezug zum Hefteintrag und den konkreten Status zeigen. Antippen einer Zeile MUST direkt zum zugehörigen Hefteintrag führen, sofern er verfügbar ist. Erledigte Aufträge MUST sich durch Wischen nach rechts aus der Liste entfernen lassen.

#### Scenario: Zum Arbeitsblatt navigieren
- **WHEN** Lernende einen Auftrag für einen vorhandenen Hefteintrag auswählen
- **THEN** öffnet sich die zugehörige Fachansicht und scrollt direkt zur passenden Karte, auch wenn sie sich in einem anderen Fach befinden

#### Scenario: Ziel ist noch nicht oder nicht mehr verfügbar
- **WHEN** der Erstimport noch keinen Hefteintrag erzeugt hat oder der zugehörige Eintrag gelöscht wurde
- **THEN** bleibt die Liste geöffnet und zeigt den zutreffenden Grund statt zu einem anderen Eintrag zu navigieren

#### Scenario: Erledigten Auftrag entfernen
- **WHEN** Lernende einen abgeschlossenen Auftrag nach rechts wischen
- **THEN** verschwindet er dauerhaft aus Liste und Zähler, während Hefteintrag und Ergebnisse erhalten bleiben
- **AND** für offene Aufträge hat die Geste keine Wirkung

### Requirement: Auftragsstatus nach Neustart wiederherstellen
Schulbuddy MUST Auftragszustände und das Entfernen von Aufträgen verschlüsselt auf dem Gerät speichern. Nach Prozessende SHALL die App nicht fertiggestellte Aufträge als unterbrochen anzeigen und nicht automatisch erneut ausführen. Insbesondere MUST ein weiterer Gemini-Aufruf erneut ausdrücklich bestätigt werden.

#### Scenario: Neustart während eines Auftrags
- **WHEN** der App-Prozess mit wartenden oder laufenden Aufträgen endet und Schulbuddy neu gestartet wird
- **THEN** bleiben bisherige Ergebnisse und Listeneinträge verfügbar; nicht fertiggestellte Aufträge sind als unterbrochen erkennbar
- **AND** bereits dauerhaft gespeicherte Abschlüsse werden nicht erneut ausgeführt und entfernte Aufträge erscheinen nicht wieder

### Requirement: Ergebnisse sicher zuordnen
Schulbuddy MUST einen Auftrag erst nach Speichern seiner vorgesehenen Ergebnisse als erfolgreich ausweisen. Fehler MUST in der Auftragsliste erkennbar sein. Veraltete Ergebnisse MUST weder neuere Daten überschreiben noch einen gelöschten Eintrag wiederherstellen.

#### Scenario: Analyse scheitert oder Ziel ändert sich
- **WHEN** eine Auswertung fehlschlägt oder ihre Arbeitsgrundlage vor dem Speichern geändert oder gelöscht wurde
- **THEN** zeigt die Liste den zutreffenden Abschlussstatus, ohne alte oder fremde Ergebnisse als neue auszugeben
- **AND** bereits gültig gespeicherter OCR-Text bleibt nutzbar; bei einem fehlgeschlagenen Erstimport bleibt das nicht gespeicherte Foto nicht erhalten und die Liste bietet eine erneute Bildauswahl an

#### Scenario: Foto bereits gespeichert, Folgeanalyse nicht abgeschlossen
- **WHEN** ein Auftrag ein weiteres Foto und dessen Text gespeichert hat, die lokale Folgeanalyse aber fehlschlägt oder unterbrochen wird
- **THEN** bietet die Liste nur die erneute lokale Folgeanalyse an und verlangt keine erneute Fotoauswahl
- **AND** die Folgeanalyse aktualisiert auch die automatisch vergebene Bezeichnung, falls sie nicht manuell bearbeitet wurde

### Requirement: Gemini-Antwort-Timeout für Hintergrundaufträge
Schulbuddy MUST für Gemini-Fotoanalyse, Gemini-Texterkennung und Gemini-Übungserstellung unabhängig von der Fragenzahl ein Antwort-Timeout von fünf Minuten verwenden. Bei einer Zeitüberschreitung MUST der Auftrag als fehlgeschlagen erkennbar sein. Verbindungs-Timeout und separate Freitextbewertung bleiben unverändert.

#### Scenario: Gemini wartet zu lange auf die Antwort
- **WHEN** eine Gemini-Anfrage für einen Hintergrundauftrag das Antwort-Timeout von 300 Sekunden erreicht
- **THEN** zeigt die Auftragsliste eine Zeitüberschreitung und die App führt keinen automatischen erneuten Aufruf aus
