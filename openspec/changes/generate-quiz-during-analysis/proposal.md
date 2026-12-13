# Proposal

## Why

Die Fotoanalyse erkennt derzeit den Hefteintrag und erstellt eine Zusammenfassung, aber keine Fragen. Übungsaufgaben entstehen erst in einem getrennten Schritt mit zusätzlicher Freitextvorgabe; ein geführtes Abfragen des Wissensstands fehlt.

## What Changes

- Die Analyse erzeugt zusätzlich ein strukturiertes, auf dem erkannten Lernstoff basierendes Quiz und speichert es mit dem Hefteintrag.
- Lernende können das Quiz später interaktiv Frage für Frage bearbeiten und erhalten Rückmeldung zu ihren Antworten.
- Multiple-Choice-Antworten werden lokal geprüft. Für Freitextantworten wird Gemini nur nach einmaliger Zustimmung vor Beginn des jeweiligen Quiz zur Bewertung verwendet.
- Die bestehende freie Erstellung zusätzlicher Übungsaufgaben bleibt erhalten.

## Capabilities

### New Capabilities
- `learning-quizzes`: Bei der Lernstoffanalyse erzeugte, gespeicherte und interaktiv bearbeitbare Quizze mit gemischten Fragetypen und transparenter Freitextbewertung.

### Modified Capabilities
- Keine.

## Impact

- Betroffene Android-Komponenten: `GeminiClient` für strukturierte Quizgenerierung und Antwortbewertung, `MainActivity` für Quizstart, Ablauf und Zustimmung sowie `Note` für gespeicherte Quizdaten.
- Die Gemini API wird weiterhin mit dem Nutzer-API-Schlüssel aufgerufen. Bei der Analyse werden Foto und Lernstoff übertragen; Freitextantworten werden erst nach Zustimmung für das jeweilige Quiz zur Bewertung gesendet.
- Keine neuen Laufzeitbibliotheken oder Backend-Dienste vorgesehen; eine Testabhängigkeit kommt nur bei Bedarf für fokussierte Tests hinzu.
