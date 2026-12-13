# Design

## Context

Siehe `proposal.md` für die Motivation und `specs/learning-quizzes/spec.md` für das Verhaltensziel. `GeminiClient.analyze()` fordert derzeit ein JSON-Objekt mit `recognizedText`, `summary` und `keywords` an. `MainActivity` speichert Notizen samt Foto verschlüsselt in einem lokalen JSON-Dokument; `Note` serialisiert bereits eine Liste separater Übungsaufgaben. Die vorhandenen Übungsaufgaben werden über einen eigenen Gemini-Aufruf und eine eigene Zustimmung erzeugt. Das Android-Modul enthält derzeit keine Testquellen oder Testabhängigkeiten.

## Goals / Non-Goals

**Goals:**
- Quizfragen zusammen mit der Fotoanalyse erzeugen, strukturiert validieren und lokal mit der Notiz speichern.
- Eine Quizsitzung mit lokal geprüften Multiple-Choice- und durch Gemini bewerteten Freitextantworten ermöglichen.
- Bestehende verschlüsselte Notizen und die separate Funktion für frei beschriebene Übungsaufgaben erhalten.

**Non-Goals:**
- Versuche, Antworten oder Wissensverläufe dauerhaft zu speichern.
- Einen Backend-Dienst, neue Laufzeitbibliotheken oder Offline-Quizgenerierung einführen.
- Die bestehende Freitextfunktion für zusätzliche Übungsaufgaben ersetzen.

## Decisions

### Quiz mit der bestehenden Fotoanalyse erzeugen

Die JSON-Antwort von `GeminiClient.analyze()` wird um Quizdaten erweitert. Jede Frage enthält Typ, Fragetext, Musterantwort und Erklärung; Multiple-Choice-Fragen enthalten zusätzlich Antwortoptionen und den Lösungsschlüssel. Als Standard gelten drei bis fünf altersgerechte Fragen mit mindestens einer Frage je Typ, ausschließlich aus dem erkannten Lernstoff.

Die App validiert die Pflichtfelder und die Antwortoptionen, bevor sie eine Notiz speichert. Eine unvollständige oder ungültige Quizantwort gilt als fehlgeschlagene Analyse statt als erfolgreiches Ergebnis ohne Quiz. Die Fotoanalyse bleibt ein einzelner bestätigter Gemini-Aufruf; der bestehende Zustimmungstext muss die zusätzliche Quizgenerierung nennen.

**Alternative:** Quizfragen erst über den separaten Aufgabenknopf erzeugen. Das würde die gewünschte automatische Verfügbarkeit nach der Analyse nicht erfüllen und die bisherige zusätzliche Eingabe beibehalten.

### Quizdaten als optionales Feld der Notiz speichern

`Note` erhält ein optionales Quiz mit den Fragen und Lösungsschlüsseln. Die Daten werden wie der restliche Notizbestand im vorhandenen verschlüsselten JSON-Dokument gespeichert. Ein fehlendes Quizfeld in älteren Notizen wird als „kein gespeichertes Quiz“ interpretiert; eine globale Formatmigration ist nicht nötig. Bewertungsergebnisse gelten nur für die aktive Quizsitzung und werden nicht dauerhaft gespeichert.

### Quizfragen einzeln anzeigen und abhängig vom Typ bewerten

Ein Quizstart auf der Notizkarte öffnet jeweils eine Frage. Multiple Choice wird lokal mit dem gespeicherten Lösungsschlüssel verglichen. Eine Freitextantwort wird mit der zugehörigen Frage und Musterantwort zur Gemini-Bewertung gesendet; weder Foto noch vollständiger Hefteintrag sind dafür erforderlich. Die App zeigt Rückmeldung und Erklärung, bevor sie zur nächsten Frage wechselt, und fasst das Ergebnis am Ende zusammen.

### Freitextbewertung pro Quiz freigeben

Vor der ersten Freitextbewertung eines Quiz erscheint ein klarer Zustimmungsdialog. Eine Zustimmung gilt nur für die laufende Quizsitzung; bei Ablehnung werden keine Freitextantworten übertragen und die Sitzung kann abgebrochen werden. Ein Bewertungsfehler wird nicht als falsche Antwort gewertet; die Antwort bleibt für einen erneuten Versuch verfügbar.

**Alternative:** Vor jeder einzelnen Antwort fragen. Das wäre zwar kleinteiliger, würde aber die vereinbarte einmalige Zustimmung pro Quiz nicht erfüllen.

### Eigene Übungsaufgaben getrennt erhalten

Die vorhandene Funktion mit Freitextvorgabe bleibt unverändert verfügbar. Sie deckt individuelle Aufgabenwünsche ab, während das neue Quiz automatisch mit der Fotoanalyse entsteht.

## Risks / Trade-offs

- [Quizantwort ist ungültig oder unvollständig] → Pflichtfelder, Typen und Antwortschlüssel vor dem Speichern validieren; den bestehenden Analysefehlerpfad sichtbar verwenden.
- [Zusätzliche strukturierte Inhalte überschreiten das bisherige Antwortbudget] → Ausgabelimit für die Analyse passend erhöhen und auf kurze Fragen, Optionen und Erklärungen begrenzen.
- [Freitextbewertungen sind nicht immer eindeutig oder konsistent] → Rückmeldung als Lernhilfe mit Erklärung darstellen, nicht als verbindliche Leistungsdiagnose; bei API-Fehlern die Antwort nicht als falsch markieren.
- [Quizfragen beruhen auf fehlerhaft erkanntem Text] → Generierung strikt auf den erkannten Lernstoff begrenzen und keine unbelegten Fakten zulassen; der erkannte Text bleibt für Lernende einsehbar.
- [Ältere Notizen haben noch kein Quiz] → Das Quizfeld optional lesen und bestehende Notizen ohne Datenverlust anzeigen.

## Migration Plan

1. Das Quiz als optionales Feld in die vorhandene Notizserialisierung aufnehmen; ältere Einträge ohne dieses Feld bleiben gültig.
2. Neue Analysen speichern die validierten Quizdaten gemeinsam mit der Notiz.
3. Für einen Rollback ist keine Datenmigration erforderlich; bestehende Notizfelder und die bestehende Aufgabenliste bleiben unverändert.
