# Design

## Context

Die Hefteintragskarte wird in `MainActivity` mit nativen Android-Views erstellt. Die lokale Prompt-API ist nur in der Nano-Variante enthalten; die Basisvariante meldet lokale KI als nicht verfügbar. Modellstatus, Download und lokale Inferenz laufen bereits asynchron. Gemini-Übungen werden bereits strukturiert validiert und als getrennte Übungsgruppen gespeichert. Ein erneutes Fotoauslesen muss als OCR-Aktion vom bestehenden Gemini-Aufruf für Zusammenfassung und Quiz getrennt werden.

## Goals / Non-Goals

**Goals:** Einen eindeutigen Einstieg für Übungserstellung mit lokaler oder Gemini-Auswahl anbieten. Das gespeicherte Foto lokal oder nach bestätigtem Upload erneut auslesen und abhängige Ergebnisse bei geändertem Text zuverlässig invalidieren.

**Non-Goals:** Keine Migration der Oberfläche zu Jetpack Compose, keine separate Gemini-Fragenextraktion als Kartenaktion und keine Änderung des Formats vorhandener Übungsgruppen.

## Decisions

1. **Bestehende native UI weiterverwenden.** Der Kartenbutton öffnet eine Auswahl für „Lokal“ und „Gemini“; kein Compose-Umbau oder neues UI-Framework. Die Modalauswahl bleibt mit den Java-Views und Dialogen konsistent.
2. **Lokale Erzeugung über den Nano-Adapter.** Die Nano-Variante ergänzt die vorhandene lokale Modell-API um Übungserstellung. Sie erhält den erkannten Lernstoff, Fach, Klassenstufe und Aufgabenwunsch und liefert strukturierte Fragen, die mit denselben fachlichen Validierungen wie Gemini geprüft werden. Ergebnisse werden als neue `Note.Exercise` gespeichert; bestehende Aufgaben und Fragenextraktion bleiben getrennt.
3. **Verfügbarkeit und Download ausdrücklich behandeln.** Die Basisvariante bietet keine lokale Modellausführung. In der Nano-Variante führen Statusprüfung und Download über den vorhandenen asynchronen Ablauf; bei bestätigtem Download startet die Übungserstellung anschließend automatisch. Nicht verfügbare lokale KI darf weder Gemini starten noch Daten übertragen.
4. **Gemini-Erstellung bleibt zustimmungspflichtig.** Die vorhandene Gemini-Übungserstellung und ihre Eingabe des Aufgabenwunschs werden wiederverwendet. Vor dem Versand nennt die Bestätigung Text, Fach, Klassenstufe und Aufgabenwunsch. Ablehnung speichert keine neue Übungsgruppe.
5. **Foto-Reanalyse ist OCR-only.** Der Dialog für erkannten Text öffnet die Wahl zwischen lokaler OCR und Gemini. Lokal wird das verschlüsselte Foto entschlüsselt und erneut mit der gebündelten OCR gelesen. Gemini erhält nur nach Zustimmung das Foto und wird ausschließlich zur Texterkennung aufgerufen; dieser Ablauf erzeugt keine neue Zusammenfassung oder Quizfragen.
6. **Ergebnisse nur bei Textänderung invalidieren.** Bei identischem OCR-Text bleiben alle bisherigen Analyseergebnisse erhalten. Bei geändertem Text werden Fragen, Quizfragen, Zusammenfassung und Stichwörter entfernt; gespeicherte Übungsgruppen bleiben als Verlauf bestehen. OCR-Fehler dürfen den aktuellen Notizinhalt nicht verändern.

## Risks / Trade-offs

- **Unterschiedliche Nano-Unterstützung und Modellqualität** → Status klar anzeigen, Basisvariante ohne lokale Option korrekt behandeln und Tests für gültige sowie ungültige Ausgaben ergänzen.
- **OCR-Fehler oder Handschrift** → Text nur nach erfolgreicher OCR ersetzen; den Fehlerpfad testen und den bisherigen Eintrag unverändert lassen.
- **Übungsgruppen nach Textänderung können veraltet sein** → Sie bleiben auf ausdrücklichen Wunsch als Verlauf gespeichert und werden nicht als aktuelle Analyse ausgegeben.

## Migration Plan

Keine Änderung am verschlüsselten Notizformat ist erforderlich. Vorhandene Notizen und Übungsgruppen bleiben lesbar. Die neue lokale Übungserstellung ergänzt nur neue Übungsgruppen; Foto-Reanalyse aktualisiert OCR-Daten atomar und erhält bei Textänderung die Übungsgruppen als Verlauf.
