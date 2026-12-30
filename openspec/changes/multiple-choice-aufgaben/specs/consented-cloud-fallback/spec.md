# Spec Delta

## MODIFIED Requirements

### Requirement: Gemini-Übungserstellung ausdrücklich bestätigen
Schulbuddy MUST den Nutzer vor jeder Gemini-Übungserstellung über die zu übertragenden Notiz- und Aufgabendaten informieren und eine ausdrückliche Bestätigung verlangen. Lokale Übungserstellung MUST keine Cloud-Übertragung auslösen.

#### Scenario: Gemini-Übungen nach Zustimmung
- **WHEN** der Nutzer Gemini für neue Übungsaufgaben auswählt und die beiden Anzahlen bestätigt
- **THEN** nennt die App Google Gemini als Empfänger sowie erkannten Text, Fach, Klassenstufe, Fragenanzahl und Anzahl der Antwortoptionen je Frage als zu übertragende Daten
- **AND** erst nach ausdrücklicher Zustimmung darf Schulbuddy diese Daten ohne Foto senden und gültige Multiple-Choice-Aufgaben als Übungsgruppe speichern

#### Scenario: Gemini-Übungen abgebrochen
- **WHEN** der Nutzer die Übertragungszustimmung ablehnt oder abbricht
- **THEN** überträgt Schulbuddy keine Notizdaten und speichert keine neue Übungsgruppe

#### Scenario: Kein Cloud-Schlüssel vorhanden
- **WHEN** der Nutzer eine Cloud-Option ohne hinterlegten API-Schlüssel auswählt
- **THEN** erklärt Schulbuddy, dass hierfür ein Schlüssel nötig ist, und sendet keine Notizinhalte
- **AND** das Einrichten eines Schlüssels löst die Analyse nicht automatisch aus
