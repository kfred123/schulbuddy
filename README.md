# Schulbuddy

Ein Android-Prototyp zum Organisieren und Auslesen von Fotos aus Schulheften und zum
Erstellen eigener Übungsaufgaben aus dem erkannten Lernstoff.

## Erste Version

- Hefteinträge mit Unterrichtsfach, Klassenstufe und einem Foto aus dem Android-Dateiauswahldialog anlegen.
- Vor jeder Datenübertragung an Google ausdrücklich zustimmen.
- Fotos mit Gemini 3.8 Flash auf Deutsch auslesen, zusammenfassen, mit Stichwörtern versehen und automatisch passende Quizfragen erzeugen lassen.
- Hefteinträge, OCR-Text, automatisch erzeugte Quizze und zusätzliche Übungen ansehen und löschen.
- Übungsaufgaben nach einer eigenen Freitextvorgabe erstellen.
- API-Schlüssel sowie lokal gespeicherte Hefteinträge und Fotos mit Android Keystore und AES-256-GCM verschlüsseln.
- Android-Cloud-Backups und Geräteübertragungen persönlicher Inhalte ausschließen.

## Bauen und starten

Java 17 oder neuer und Android SDK Platform 36 installieren. Einen Gemini-API-Schlüssel
über [Google AI Studio](https://aistudio.google.com/apikey) erstellen und die
Umgebungsvariable `ANDROID_HOME` auf das Android-SDK-Verzeichnis setzen.

Windows:

```shell
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

Linux/macOS: Statt `.\gradlew.bat` das Shell-Skript `./gradlew` verwenden.

## Spezifikationen mit OpenSpec

Das Projekt verwendet [OpenSpec](https://github.com/Fission-AI/OpenSpec) mit
GitHub Copilot. Nach Installation der OpenSpec-CLI kann ein Änderungsvorschlag
mit `/opsx-propose` begonnen werden. Spezifikationen und Änderungen liegen
unter `openspec/`; neue Artefakte werden auf Deutsch verfasst.

## Signierte APK für Android

Der Workflow `Android APK` baut bei jedem Push eine APK und signiert sie mit
demselben Schlüssel. Jeder erfolgreich veröffentlichte Build aktualisiert das
Prerelease **Aktuelle Beta** mit einer direkt herunterladbaren `schulbuddy.apk`.
Alle Branches teilen sich dieses Release; Branch, Commit und Build-Link stehen
in der Release-Beschreibung. Zusätzlich bleibt die APK 30 Tage als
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
   und lade unter **Assets** `schulbuddy.apk` herunter. Installiere die APK direkt,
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

Das Foto wird erst nach Bestätigung für Texterkennung, Zusammenfassung, Stichwörter und
Quizgenerierung an die Gemini API übertragen. Für die zusätzliche Übungserstellung sendet
die App den erkannten Hefteintrag und den Aufgabenwunsch ebenfalls erst nach Bestätigung an
Google. Vorher Namen und andere persönliche Daten aus Fotos entfernen und die Schulregeln,
geltende Datenschutzpflichten sowie Googles aktuelle Bedingungen prüfen. Die App richtet
weder ein Backend noch eine Google-Kontoanmeldung ein und prüft keine Schulrichtlinien.

Beim Start eines Quiz fragt die App einmalig für diese Quizsitzung nach Zustimmung zur
Freitextbewertung. Multiple-Choice-Antworten werden lokal geprüft. Nach Zustimmung sendet
die App für jede Freitextfrage nur die Frage, die eingegebene Antwort und die Musterantwort
zur Bewertung an Gemini; Antworten und Ergebnisse werden nicht dauerhaft gespeichert.

Hefteinträge, Fotos und API-Schlüssel werden lokal verschlüsselt gespeichert; Android-
Cloud-Backups und Geräteübertragungen für App-Daten sind deaktiviert. Die Verschlüsselung
schützt nicht vor einem kompromittierten Gerät oder einem Angreifer, der die entsperrte
App verwenden kann. Fotos und Notizen bleiben auf dem Gerät; eine Offline-OCR-Funktion
gibt es nicht.
