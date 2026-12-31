# Schulbuddy

Ein Android-Prototyp zum Organisieren und Auslesen von Fotos aus Schulheften und zum
Erstellen eigener Übungsaufgaben aus dem erkannten Lernstoff.

## Erste Version

- Hefteinträge mit Unterrichtsfach, Klassenstufe und einem Foto aus dem Android-Dateiauswahldialog anlegen.
- Vor jeder Datenübertragung an Google ausdrücklich zustimmen.
- Fotos auf dem Gerät offline mit ML Kit auslesen.
- Vorhandene Fragen und Arbeitsaufträge auf unterstützten Geräten mit Gemini Nano lokal erkennen und durch Textstellen belegen lassen.
- Extrahierte Fragen getrennt von neu generierten Übungsaufgaben speichern.
- Fragen auf Wunsch mit Gemini in der Cloud erkennen; dabei wird der erkannte Text nur nach ausdrücklicher Zustimmung übertragen.
- Fotos nur nach gesonderter Zustimmung für Texterkennung, Zusammenfassung, Stichwörter und passende Quizfragen an Gemini übertragen.
- Fotoanalyse, erneutes Auslesen und zusätzliche Übungserstellung laufen im Hintergrund. Das Overlay am unteren Bildschirmrand zählt offene und erledigte Analysen. Antippen öffnet die Auftragsliste; ein Tipp auf einen Auftrag springt zur zugehörigen Hefteintragskarte. Rechtswischen oder **Aus Liste entfernen** löscht einen erledigten Auftrag aus der Liste, nicht das Arbeitsblatt.
- Die Auftragsliste bleibt nach einem Neustart erhalten. Nicht abgeschlossene Aufträge werden als unterbrochen angezeigt und nicht automatisch erneut gestartet. Nur ein noch nicht gespeichertes Foto muss für einen weiteren Versuch erneut ausgewählt werden. Ist ein hinzugefügtes Foto bereits gespeichert, kannst du stattdessen die lokale Folgeanalyse erneut starten.
- Gemini-Hintergrundaufträge haben fünf Minuten Antwort-Timeout. Freitextbewertungen im Quiz sind davon ausgenommen.
- Unter **⋮ → Logs anzeigen** oder über **Diagnose anzeigen** an einem fehlgeschlagenen Auftrag lassen sich die letzten zehn Diagnoseeinträge der Gemini-Fotoanalyse ansehen und kopieren. Die App speichert diese lokal, ohne Fotos, Lerntexte oder API-Schlüssel.
- Unter „Erkannten Text anzeigen“ die gespeicherten Fotos erneut lokal oder nach Zustimmung mit Gemini auslesen. Bei geändertem Text entfallen veraltete Analyseergebnisse; Übungsgruppen bleiben erhalten. Der Dialog zeigt auch die extrahierten Fragen und Arbeitsaufträge mit ihren Quellen.
- Jede Hefteintragskarte trägt eine Bezeichnung, die aus der Analyse vorbelegt wird (Gemini, sonst lokale KI, sonst Fach und Datum) und sich über den Stift neben dem Titel ändern lässt. Eine selbst vergebene Bezeichnung wird nicht mehr automatisch überschrieben.
- Über das Plus-Symbol einer Karte weitere Fotos aus Galerie oder Kamera zum Hefteintrag hinzufügen. Das neue Foto wird lokal ausgelesen (Gemini nur nach Zustimmung), danach starten Fragenextraktion und Bezeichnungsvorschlag automatisch erneut. Das Papierkorb-Symbol löscht den Hefteintrag samt aller Fotos.
- Hefteinträge, OCR-Text, extrahierte Fragen, automatisch erzeugte Quizze und zusätzliche Übungen ansehen und löschen.
- Über „Übungsgruppen ansehen“ das Quiz aus der Analyse starten. Unter „Übungsaufgaben erstellen“ zwischen lokaler Erstellung (falls verfügbar) und Gemini wählen, 1 bis 30 Multiple-Choice-Fragen ins Zahlenfeld eingeben und je Frage 2 bis 8 Antwortoptionen am Schieberegler einstellen (Standard: 4). Die Aufgaben werden pro Lauf gespeichert und Frage für Frage bearbeitet; ältere Textläufe bleiben lesbar.
- API-Schlüssel sowie lokal gespeicherte Hefteinträge und Fotos mit Android Keystore und AES-256-GCM verschlüsseln.
- Android-Cloud-Backups und Geräteübertragungen persönlicher Inhalte ausschließen.

## Bauen und starten

Java 17 oder neuer und Android SDK Platform 36 installieren und die
Umgebungsvariable `ANDROID_HOME` auf das Android-SDK-Verzeichnis setzen.
Einen Gemini-API-Schlüssel über [Google AI Studio](https://aistudio.google.com/apikey)
brauchst du nur für die ausdrücklich bestätigten Cloud-Funktionen.

Windows:

```shell
.\gradlew.bat assembleBaseDebug
.\gradlew.bat installBaseDebug
```

Linux/macOS: Statt `.\gradlew.bat` das Shell-Skript `./gradlew` verwenden.
Die optionale Variante mit Gemini Nano baust und installierst du mit
`.\gradlew.bat assembleNanoDebug` beziehungsweise `.\gradlew.bat installNanoDebug`.
Sie benötigt Android API 26 oder höher und ein Gerät, auf dem AICore Gemini Nano
bereitstellt. Die Basisvariante funktioniert ab Android API 23. Beide Varianten
haben dieselbe Paket-ID und können nicht nebeneinander installiert werden.
Die Parser- und Speichermigrationstests startest du mit
`.\gradlew.bat testBaseDebugUnitTest testNanoDebugUnitTest`.

## Spezifikationen mit OpenSpec

Das Projekt verwendet [OpenSpec](https://github.com/Fission-AI/OpenSpec) mit
GitHub Copilot. Nach Installation der OpenSpec-CLI kann ein Änderungsvorschlag
mit `/opsx-propose` begonnen werden. Spezifikationen und Änderungen liegen
unter `openspec/`; neue Artefakte werden auf Deutsch verfasst.

## Signierte APK für Android

Der Workflow `Android APK` baut bei jedem Push beide APK-Varianten und signiert sie mit
demselben Schlüssel. Jeder erfolgreich veröffentlichte Build aktualisiert das
Prerelease **Aktuelle Beta** mit den direkt herunterladbaren APKs `schulbuddy.apk`
(Basisvariante) und `schulbuddy-nano.apk` (Gemini-Nano-Variante).
Alle Branches teilen sich dieses Release; der Zeitpunkt der letzten Aktualisierung
steht in UTC im Titel und in der Beschreibung. Das von GitHub angezeigte
Veröffentlichungsdatum bleibt dagegen unverändert. Branch, Commit und Build-Link
stehen ebenfalls in der Release-Beschreibung. Zusätzlich bleibt die APK 30 Tage als
GitHub-Actions-Artefakt verfügbar. Der Signatur-Job führt keinen
Code aus dem Build aus. Auf Forks muss der Workflow separat eingerichtet werden.

### Einmalige Einrichtung

1. Falls noch kein Schlüssel existiert, erstelle lokal einen Signaturschlüssel:

   ```shell
   keytool -genkeypair -v -keystore schulbuddy-upload.jks -alias schulbuddy-upload -keyalg RSA -keysize 2048 -validity 10000
   ```

   Ein bereits erstellter Upload-Schlüssel kann ebenfalls verwendet werden.
   Sichere die Keystore-Datei und ihre Passwörter dauerhaft und committe sie nie.
   Ein anderer Schlüssel verhindert Updates bestehender Installationen.

2. Lege in den GitHub-Repository-Einstellungen unter **Settings > Secrets and
   variables > Actions** diese Repository-Secrets an:

   - `ANDROID_KEYSTORE_BASE64`: Base64-Inhalt von `schulbuddy-upload.jks`
     (unter Windows z. B. mit
     `[Convert]::ToBase64String([IO.File]::ReadAllBytes("schulbuddy-upload.jks"))`)
   - `ANDROID_KEYSTORE_PASSWORD`: Keystore-Passwort
   - `ANDROID_KEY_ALIAS`: `schulbuddy-upload` oder der beim Erzeugen gewählte Alias
   - `ANDROID_KEY_PASSWORD`: Passwort des Schlüssels

3. Öffne auf dem Smartphone [Releases > Aktuelle Beta](https://github.com/kfred123/schulbuddy/releases/tag/beta)
   und lade unter **Assets** `schulbuddy.apk` (Android API 23+) oder `schulbuddy-nano.apk`
   (Android API 26+ und kompatibles AICore-Gerät) herunter. Installiere die APK direkt,
   ohne eine ZIP-Datei zu entpacken. Falls der Download in der GitHub-App nicht
   funktioniert, öffne die Seite im Browser. Android kann hierfür die Erlaubnis
   zur Installation aus dieser Quelle verlangen. Das Release entsteht nach dem
   ersten erfolgreichen Workflow-Lauf. Einzelne Builds bleiben zusätzlich unter
   **Actions > Android APK > Lauf > Artifacts** verfügbar.

Eine bereits installierte App mit derselben Paket-ID, aber anderer Signatur,
kann nicht aktualisiert werden. Eine Deinstallation löscht ihre lokalen Daten.
Das gilt insbesondere für lokal erstellte Debug-Builds und gegebenenfalls für
Play-Installationen. Ein höherer bereits installierter `versionCode` verhindert
ebenfalls die Installation als Update.

## Datenschutz und Grenzen

Der Nutzer hinterlegt seinen eigenen Gemini-API-Schlüssel. Die verschlüsselte Speicherung
mit Android Keystore schützt den Schlüssel auf dem Gerät, macht ihn aber **nicht** vor
Reverse-Engineering oder auf einem entsperrten, kompromittierten Gerät geheim. Den
Schlüssel auf die Gemini API beschränken und sein Kontingent überwachen. Die API-Nutzung
kann Kosten für das Google-Konto des Nutzers verursachen. Weder ein gemeinsam genutzter
Schlüssel noch ein API-Schlüssel werden in den Quellcode oder die App eingebettet.

Die Texterkennung eines Hefteintrags läuft standardmäßig offline auf dem Gerät. Auf
kompatiblen Android-Geräten kann die Nano-Variante vorhandene Fragen und Arbeitsaufträge
lokal extrahieren und neue Multiple-Choice-Aufgaben aus dem Lernstoff
erstellen. Falls Gemini Nano nicht verfügbar ist, bleiben Foto und OCR-Text lokal;
die App wechselt nicht automatisch in die Cloud. Ein Nano-Modell kann nach ausdrücklicher
Auswahl direkt von Google auf das Gerät geladen werden. Dieser Download überträgt keine
Hefteinträge oder Fotos.

Beim erneuten lokalen Auslesen wird nur die gespeicherte Fotodatei auf dem Gerät verarbeitet.
Erneutes Auslesen mit Gemini sendet erst nach ausdrücklicher Bestätigung das Foto, Fach
und Klassenstufe zur reinen Texterkennung. Schlägt die lokale Texterkennung beim ersten
Import fehl, kann nach erneuter Bildauswahl und gesonderter Bestätigung Gemini zusätzlich Zusammenfassung,
Stichwörter und Quizfragen erstellen. Gemini-Übungserstellung überträgt erst nach
Bestätigung den erkannten Text, Fach, Klassenstufe sowie die gewählte Anzahl an Fragen und
Antwortoptionen je Frage, aber kein Foto.
Vorher Namen und andere persönliche Daten aus Fotos entfernen und
die Schulregeln, geltende Datenschutzpflichten sowie Googles aktuelle Bedingungen prüfen.
Die App richtet weder ein Backend noch eine Google-Kontoanmeldung ein und prüft keine
Schulrichtlinien.

Neue Übungsgruppen werden ohne Gemini-Schlüssel oder Freitext-Zustimmung bearbeitet und
Multiple-Choice-Antworten lokal geprüft. Beim Start eines Analyse-Quiz oder einer älteren
Übungsgruppe mit Freitextfragen fragt die App einmalig für die jeweilige Sitzung nach
Zustimmung zur Freitextbewertung. Nach Zustimmung sendet die App für jede Freitextfrage nur die Frage, die
eingegebene Antwort und die Musterantwort zur Bewertung an Gemini. Antworten und
Ergebnisse werden nicht dauerhaft gespeichert; beim Verlassen beginnt ein Lauf erneut.

Hefteinträge, Fotos und API-Schlüssel werden lokal verschlüsselt gespeichert; Android-
Cloud-Backups und Geräteübertragungen für App-Daten sind deaktiviert. Die Verschlüsselung
schützt nicht vor einem kompromittierten Gerät oder einem Angreifer, der die entsperrte
App verwenden kann. Die lokale Fragenextraktion und Übungserstellung hängen von der Verfügbarkeit und
Bereitschaft des Gemini-Nano-Modells auf dem jeweiligen Gerät abhängig.
