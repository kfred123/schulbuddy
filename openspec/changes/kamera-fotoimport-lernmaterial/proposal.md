# Proposal

## Why

Beim Anlegen eines Hefteintrags kann der Nutzer derzeit nur ein bereits vorhandenes Foto auswählen. Ein neues Foto muss zuvor außerhalb der App aufgenommen werden. Eine direkte Wahl zwischen Galerie und Kamera macht den Fotoimport vollständig und vermeidet diesen Umweg.

## What Changes

- Nach Eingabe von Fach und Klassenstufe kann der Nutzer zwischen einem vorhandenen Galeriefoto und einem neu aufzunehmenden Foto wählen.
- Die Kamera wird aus der App heraus gestartet; das aufgenommene Foto durchläuft denselben lokalen OCR- und Speicherablauf wie ein ausgewähltes Foto.
- Abbrechen oder ein nicht verfügbares Galerie-/Kameraangebot beendet den jeweiligen Auswahlweg ohne einen unvollständigen Hefteintrag zu speichern.

## Capabilities

### New Capabilities
- `learning-content-photo-import`: Auswahl eines vorhandenen Fotos oder Aufnahme eines neuen Fotos für einen Hefteintrag.

### Modified Capabilities

## Impact

- `MainActivity`: Fotoauswahl-Dialog und Kamera-Rückgabe an den vorhandenen OCR-Ablauf anbinden.
- Android-Manifest und Ressourcen: sichere Übergabe der Kameradatei an die Kamera-App, falls für die gewählte Umsetzung erforderlich.
- Keine Änderung am Notizformat, an der OCR-Verarbeitung oder an der bestehenden Galerieauswahl.
