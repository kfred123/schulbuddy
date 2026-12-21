# Spec Delta

## Purpose

Legt Aufbau und Aktionen einer Hefteintragskarte auf der Hefterseite fest, damit Lernende einen Hefteintrag schnell erkennen, benennen, erweitern, löschen und zu seinen Übungsgruppen wechseln können.

## ADDED Requirements

### Requirement: Kompakte Hefteintragskarte
Die Hefteintragskarte SHALL Caption, Metadaten (Klasse, Datum), Foto-Vorschau, Zusammenfassung, Stichwörter und den Link „Erkannten Text anzeigen“ zeigen. Sie MUST weder einen Button „Quiz starten“, noch einen Button „(Weitere) Übungsaufgaben erstellen“, noch die Rubrik „Fragen und Arbeitsaufträge“ enthalten.

#### Scenario: Karte eines analysierten Hefteintrags
- **WHEN** ein Hefteintrag mit Quizfragen, extrahierten Fragen und Übungsgruppen auf der Hefterseite angezeigt wird
- **THEN** zeigt seine Karte keinen Quiz-Button, keinen Button zur Übungserstellung und keinen Bereich „Fragen und Arbeitsaufträge“

### Requirement: Prominenter Einstieg zu den Übungsgruppen
Die Hefteintragskarte SHALL „Übungsgruppen ansehen“ als hervorgehobenen, vollbreiten Button mit der Anzahl verfügbarer Übungsgruppen anbieten. Der Button MUST auch angezeigt werden, wenn noch keine Übungsgruppe existiert.

#### Scenario: Übungsgruppen öffnen
- **WHEN** Lernende auf einer Karte „Übungsgruppen ansehen“ antippen
- **THEN** öffnet sich die Übungsgruppen-Seite dieses Hefteintrags

#### Scenario: Hefteintrag ohne Übungsgruppen
- **WHEN** ein Hefteintrag weder Analyse-Quiz noch Übungsgruppen besitzt
- **THEN** zeigt die Karte den Button dennoch an und die Übungsgruppen-Seite bietet die Übungserstellung an

### Requirement: Analyse-Quiz als Übungsgruppe
Die Übungsgruppen-Seite SHALL ein vorhandenes Analyse-Quiz eines Hefteintrags als eigenen, startbaren Listeneintrag zeigen, getrennt erkennbar von zusätzlich erzeugten Übungsgruppen. Ablauf, Bewertung und Zustimmungsregeln des Quiz MUST unverändert bleiben.

#### Scenario: Quiz über die Übungsgruppen starten
- **WHEN** ein Hefteintrag ein gespeichertes Analyse-Quiz besitzt und Lernende es in der Übungsgruppenliste auswählen
- **THEN** startet das Quiz mit seiner ersten Frage wie bisher

#### Scenario: Kein Analyse-Quiz vorhanden
- **WHEN** ein Hefteintrag kein Analyse-Quiz besitzt
- **THEN** erscheint kein Quiz-Eintrag in der Übungsgruppenliste

### Requirement: Löschen und Hinzufügen als Icon-Aktionen
Die Kopfzeile der Karte SHALL rechts einen Plus-Icon-Button zum Hinzufügen von Fotos und daneben einen Papierkorb-Icon-Button zum Löschen enthalten, jeweils ohne Textbeschriftung, aber mit zugänglicher Inhaltsbeschreibung. Das Löschen MUST weiterhin eine Bestätigung erfordern.

#### Scenario: Löschen über das Icon
- **WHEN** Lernende das Papierkorb-Icon antippen
- **THEN** fragt Schulbuddy nach einer Bestätigung und löscht den Hefteintrag samt aller Fotos erst danach

#### Scenario: Bedienungshilfen
- **WHEN** ein Screenreader die Kopfzeile vorliest
- **THEN** werden die Icons als „Foto hinzufügen“ und „Hefteintrag löschen“ angesagt

### Requirement: Editierbare Caption
Jeder Hefteintrag SHALL eine Caption besitzen, die als Titel der Karte angezeigt wird. Ein Stift-Icon rechts neben dem Titel MUST einen Bearbeitungsdialog öffnen; die geänderte Caption MUST verschlüsselt mit dem Hefteintrag gespeichert werden. Eine leere Caption MUST abgelehnt werden.

#### Scenario: Caption bearbeiten
- **WHEN** Lernende das Stift-Icon antippen, eine neue Caption eingeben und bestätigen
- **THEN** zeigt die Karte die neue Caption und sie bleibt nach einem Neustart der App erhalten

#### Scenario: Leere Eingabe
- **WHEN** Lernende eine leere oder nur aus Leerzeichen bestehende Caption bestätigen
- **THEN** wird die bisherige Caption beibehalten und ein Hinweis angezeigt

### Requirement: Caption aus der Analyse vorbelegen
Solange die Caption nicht manuell bearbeitet wurde, SHALL Schulbuddy sie nach jeder Analyse kurz (höchstens 60 Zeichen) vorbelegen: aus der Gemini-Analyse, wenn vorhanden; sonst über die lokale KI, wenn verfügbar; sonst aus Fach und Datum. Für die lokale Vorbelegung MUST der Text auf dem Gerät bleiben.

#### Scenario: Gemini-Analyse
- **WHEN** ein Foto mit Zustimmung über Gemini analysiert wurde
- **THEN** zeigt die Karte eine kurze, aus der Analyse stammende Caption

#### Scenario: Nur lokale Analyse mit lokaler KI
- **WHEN** ein Foto lokal ausgelesen wurde und die lokale KI verfügbar ist
- **THEN** wird die Caption lokal aus dem erkannten Text erzeugt, ohne Daten zu übertragen

#### Scenario: Keine KI verfügbar
- **WHEN** weder eine Gemini-Analyse noch die lokale KI zur Verfügung steht oder die lokale Erzeugung fehlschlägt
- **THEN** lautet die Caption „<Fach> · <Datum>“

### Requirement: Manuelle Caption bleibt erhalten
Eine von Lernenden bearbeitete Caption MUST bei späteren Analysen, erneutem Auslesen des Texts oder dem Hinzufügen von Fotos unverändert bleiben.

#### Scenario: Foto zu Eintrag mit manueller Caption hinzufügen
- **WHEN** Lernende einem Hefteintrag mit manuell bearbeiteter Caption ein Foto hinzufügen und die Analyse erneut läuft
- **THEN** bleibt die manuell vergebene Caption bestehen

### Requirement: Bestehende Hefteinträge ohne Caption
Hefteinträge aus älteren App-Versionen ohne gespeicherte Caption MUST ohne Datenverlust geladen werden und eine vorbelegte Caption erhalten, die als nicht manuell bearbeitet gilt.

#### Scenario: Alter Hefteintrag mit Zusammenfassung
- **WHEN** ein gespeicherter Hefteintrag keine Caption, aber eine Zusammenfassung besitzt
- **THEN** zeigt die Karte eine aus der Zusammenfassung gekürzte Caption

#### Scenario: Alter Hefteintrag ohne Zusammenfassung
- **WHEN** ein gespeicherter Hefteintrag weder Caption noch Zusammenfassung besitzt
- **THEN** lautet die Caption „<Fach> · <Datum>“
