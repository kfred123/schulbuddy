# Design

## Context

`MainActivity` verlangt heute vor dem Fotoimport einen Gemini-Schlüssel. `GeminiClient` liefert OCR-Text, Zusammenfassung und Stichwörter in einem Cloud-Aufruf; das bisherige Notizformat erwartet alle drei Felder. Die App unterstützt Android ab API 23.

## Goals / Non-Goals

**Goals:** Fotoimport, Fragenextraktion und Cloud-Auswahl voneinander entkoppeln. Den bestehenden Java-Code und die verschlüsselte Speicherung weiterverwenden.

**Non-Goals:** Kein eigenes LLM ausliefern, keine KI-Apps fernsteuern, keine lokale Übungsgenerierung und kein Umbau der bestehenden Cloud-Übungserstellung.

## Decisions

1. **Gebündelte ML-Kit-Texterkennung (lateinische Schrift).** Sie benötigt keinen Modelldownload zur Laufzeit. Gegenüber einem multimodalen Modell als OCR-Ersatz liefert sie den Quelltext unabhängig von AICore und von der Fragenextraktion. OCR mit korrekt orientiertem, ausreichend aufgelöstem Bild ausführen; Speichern und Weiterverarbeiten der Notiz bleiben davon getrennt.
2. **Gemini Nano über die Java Prompt API.** Bei verfügbarer lokaler KI nur den OCR-Text verarbeiten. Statusprüfung, Modelldownload und Inferenz laufen asynchron; fehlende Unterstützung lässt OCR und Notizen unberührt. Die [Prompt API](https://developers.google.com/ml-kit/genai/prompt/android/get-started) erfordert API 26 auf SDK-Ebene und ein kompatibles Gerät zur Laufzeit. Die Abhängigkeit darf den API-23-Basisbuild nicht anheben: Falls der Manifest-Merge API 26 erzwingt, kommt der Nano-Adapter ausschließlich in eine API-26+-Build-Variante; die Basisvariante behält OCR und den optionalen Cloud-Pfad. Keine Overrides der Bibliotheks-Mindestversion; bei getrennter Variante den bestehenden Beta-Build nicht stillschweigend ersetzen.
3. **Quellenbezug statt freier Antworten.** Das Modell soll eine JSON-Liste mit wörtlichen Fundstellen in Dokumentreihenfolge liefern, keine Lösungen und keine Umformulierungen. Dieselbe Validierung prüft lokal und in der Cloud Struktur und Textbeleg, dedupliziert Treffer und ordnet sie nach ihrer Fundstelle. Ein defektes Ergebnis darf kein erfolgreiches Leerresultat werden. Dazu ist die experimentelle Structured-Output-API nicht nötig.
4. **Zwei explizite Cloud-Aktionen.** Die bestehende Gemini-Fotoanalyse beibehalten; eine separate Textanfrage für Fragenextraktion hinzufügen. Beide Consent-Dialoge zeigen den konkreten Datenumfang. Modellstatus und lokale Fehler können lediglich die Optionen anzeigen, nie einen Cloud-Aufruf auslösen.

## Risks / Trade-offs

- **Handschrift, schwacher Kontrast und Formeln:** Mit anonymen deutschsprachigen Heftfotos und Arbeitsblättern prüfen; Unterschiede zwischen Druckschrift und Handschrift dokumentieren. Quellenbelege prüfen die Übereinstimmung mit OCR, nicht die Richtigkeit der OCR.
- **Modellqualität und Geräteunterschiede:** Beispiele mit Fragen, Imperativen, Fließtext und mehrzeiligen Aufgaben erproben; gültige leere Ergebnisse nicht mit fehlender Unterstützung verwechseln.
- **APK-Größe und Kompatibilität:** Das gebündelte OCR-Modell erhöht die APK-Größe; den API-23-Basisbuild und den Nano-Pfad getrennt überprüfen.

## Migration Plan

Das verschlüsselte Notizformat additiv um Extraktionsergebnisse erweitern. Alte Einträge ohne dieses Feld bleiben lesbar und gelten nicht als bereits analysiert. Bei lokal importierten Notizen ohne Zusammenfassung oder Stichwörter diese nicht erfinden; bestehende Metadaten und Übungen unverändert erhalten.
