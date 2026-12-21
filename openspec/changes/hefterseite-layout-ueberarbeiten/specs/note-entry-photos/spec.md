# Spec Delta

## Purpose

Ermöglicht, dass ein Hefteintrag aus mehreren Fotos besteht, Lernende nachträglich weitere Fotos zuordnen und die Analyse danach automatisch über den gesamten Hefteintrag erneut läuft.

## ADDED Requirements

### Requirement: Mehrere Fotos je Hefteintrag
Ein Hefteintrag SHALL ein oder mehrere Fotos in fester Reihenfolge besitzen; jedes Foto MUST verschlüsselt gespeichert werden. Der erkannte Text des Hefteintrags MUST die Texte aller Fotos in dieser Reihenfolge enthalten.

#### Scenario: Hefteintrag mit zwei Fotos
- **WHEN** ein Hefteintrag zwei Fotos besitzt
- **THEN** zeigt die Karte beide Fotos in ihrer Reihenfolge als Vorschau und „Erkannten Text anzeigen“ enthält den Text beider Fotos

### Requirement: Foto zu Hefteintrag hinzufügen
Über den Plus-Button der Karte SHALL ein weiteres Foto aus Galerie oder Kamera ausgewählt und diesem Hefteintrag zugeordnet werden. Fach, Klassenstufe, Caption und vorhandene Übungsgruppen des Eintrags MUST dabei unverändert bleiben.

#### Scenario: Foto aus der Kamera hinzufügen
- **WHEN** Lernende auf einer Karte den Plus-Button antippen, „Kamera“ wählen und ein Foto aufnehmen
- **THEN** wird das Foto diesem Hefteintrag hinzugefügt und kein neuer Hefteintrag angelegt

#### Scenario: Auswahl abgebrochen
- **WHEN** Lernende die Foto-Auswahl oder Kameraaufnahme abbrechen
- **THEN** bleibt der Hefteintrag unverändert

### Requirement: Automatische erneute Analyse nach dem Hinzufügen
Nach dem Hinzufügen eines Fotos SHALL Schulbuddy ohne weitere Aktion das neue Foto lokal auslesen und danach Fragenextraktion und Caption-Vorbelegung über den gesamten Text erneut ausführen. Gemini MUST dabei nur nach ausdrücklicher Zustimmung wie beim Erstimport genutzt werden.

#### Scenario: Lokale Analyse erfolgreich
- **WHEN** das neue Foto lokal erfolgreich ausgelesen wurde
- **THEN** wird das Foto gespeichert, sein Text an den erkannten Text angehängt und Fragenextraktion sowie Caption-Vorbelegung starten automatisch, ohne Daten zu übertragen

#### Scenario: Lokales Auslesen schlägt fehl
- **WHEN** auf dem neuen Foto lokal kein Text erkannt wird
- **THEN** bietet Schulbuddy an, ein anderes Foto zu wählen oder das neue Foto nach Zustimmung mit Gemini auszulesen
- **AND** ohne Zustimmung werden keine Daten übertragen und das Foto wird nicht zugeordnet

#### Scenario: Speichern schlägt fehl
- **WHEN** das neue Foto oder der aktualisierte Hefteintrag nicht gespeichert werden kann
- **THEN** meldet Schulbuddy den Fehler und der Hefteintrag bleibt mit seinen bisherigen Fotos und Daten erhalten

### Requirement: Bisherige Analyseergebnisse beim Hinzufügen erhalten
Beim Hinzufügen eines Fotos MUST Zusammenfassung, Stichwörter, Analyse-Quiz und Übungsgruppen des Hefteintrags erhalten bleiben. Extrahierte Fragen MUST aus dem erweiterten Text neu ermittelt werden.

#### Scenario: Eintrag mit Gemini-Quiz erweitern
- **WHEN** einem über Gemini analysierten Hefteintrag lokal ein Foto hinzugefügt wird
- **THEN** bleiben Zusammenfassung, Stichwörter, Analyse-Quiz und Übungsgruppen bestehen und die extrahierten Fragen beziehen sich auf den erweiterten Text

### Requirement: Alle Fotos löschen
Beim Löschen eines Hefteintrags MUST Schulbuddy alle zugehörigen verschlüsselten Fotos vom Gerät entfernen.

#### Scenario: Eintrag mit mehreren Fotos löschen
- **WHEN** ein Hefteintrag mit drei Fotos gelöscht wird
- **THEN** sind danach alle drei verschlüsselten Fotodateien vom Gerät entfernt

### Requirement: Einzelfoto-Einträge weiter nutzbar
Hefteinträge aus älteren App-Versionen mit genau einem Foto MUST ohne Datenverlust geladen werden und sich wie Einträge mit einem Foto verhalten, einschließlich des Hinzufügens weiterer Fotos.

#### Scenario: Alter Eintrag erhält zweites Foto
- **WHEN** einem Hefteintrag aus einer älteren App-Version ein Foto hinzugefügt wird
- **THEN** besitzt er danach beide Fotos und das ursprüngliche Foto bleibt lesbar
