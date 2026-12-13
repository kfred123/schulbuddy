# Tasks

## 1. Quizdaten und Fotoanalyse

- [x] 1.1 Ergänze ein Quiz- und Fragenmodell samt optionaler Notizserialisierung; verifiziere Roundtrip und Laden älterer Notizen ohne Quiz mit fokussierten Tests.
- [x] 1.2 Erweitere die strukturierte Gemini-Analyse um gemischte Quizfragen und validiere Fragetypen, Optionen, Lösungsschlüssel und Lernstoffbezug; verifiziere gültige und fehlerhafte Antworten mit Parser-Tests.
- [x] 1.3 Integriere die validierten Quizdaten in den Speichervorgang der Fotoanalyse und passe den Zustimmungsdialog sowie die README-Datenschutzhinweise an; verifiziere, dass eine ungültige Analyse keinen unvollständigen Hefteintrag speichert und die Übertragung klar beschrieben ist.

## 2. Interaktive Quizsitzung

- [x] 2.1 Implementiere Quizstart, Einzelfragenanzeige, lokale Multiple-Choice-Bewertung, Rückmeldung und Ergebnisübersicht; verifiziere Fortschritt und Lösungsschlüssel mit fokussierten Tests.
- [x] 2.2 Implementiere die einmalige Zustimmung pro Quiz und die Gemini-Bewertung von Freitextantworten mit Fehler- und Wiederholungsbehandlung; verifiziere mit kontrolliertem Client, dass Ablehnung keine Anfrage sendet und Zustimmung nur Frage, Antwort und Musterantwort zur Bewertung überträgt.
- [x] 2.3 Ergänze README und UI-Hinweise zur Freitextübertragung und zur nur sitzungsbezogenen Zustimmung; verifiziere die Texte gegen den tatsächlichen Quizablauf.

## 3. Integration

- [x] 3.1 Prüfe den vollständigen Ablauf vom erfolgreichen und fehlerhaften Analyseergebnis bis zum Quizabschluss, einschließlich älterer Notizen und unveränderter freier Übungsaufgaben; verifiziere mit `.\gradlew.bat testDebugUnitTest assembleDebug` und einem Android-Smoketest.
