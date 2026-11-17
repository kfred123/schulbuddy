# Schulbuddy

Ein Android-Prototyp zum Organisieren und Auslesen von Fotos aus Schulheften und zum
Erstellen eigener Übungsaufgaben aus dem erkannten Lernstoff.

## Erste Version

- Hefteinträge mit Unterrichtsfach, Klassenstufe und einem Foto aus dem Android-Dateiauswahldialog anlegen.
- Vor jeder Datenübertragung an Google ausdrücklich zustimmen.
- Fotos mit Gemini 3.8 Flash auf Deutsch auslesen, zusammenfassen und mit Stichwörtern versehen lassen.
- Hefteinträge, OCR-Text und generierte Übungen ansehen und löschen.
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

## Datenschutz und Grenzen

Der Nutzer hinterlegt seinen eigenen Gemini-API-Schlüssel. Die verschlüsselte Speicherung
mit Android Keystore schützt den Schlüssel auf dem Gerät, macht ihn aber **nicht** vor
Reverse-Engineering oder auf einem entsperrten, kompromittierten Gerät geheim. Den
Schlüssel auf die Gemini API beschränken und sein Kontingent überwachen. Die API-Nutzung
kann Kosten für das Google-Konto des Nutzers verursachen. Weder ein gemeinsam genutzter
Schlüssel noch ein API-Schlüssel werden in den Quellcode oder die App eingebettet.

Das Foto wird erst nach Bestätigung zur OCR an die Gemini API übertragen. Für die
Übungserstellung sendet die App den erkannten Hefteintrag und den Aufgabenwunsch ebenfalls
erst nach Bestätigung an Google. Vorher Namen und andere persönliche Daten aus Fotos
entfernen und die Schulregeln, geltende Datenschutzpflichten sowie Googles aktuelle
Bedingungen prüfen. Die App richtet weder ein Backend noch eine Google-Kontoanmeldung ein
und prüft keine Schulrichtlinien.

Hefteinträge, Fotos und API-Schlüssel werden lokal verschlüsselt gespeichert; Android-
Cloud-Backups und Geräteübertragungen für App-Daten sind deaktiviert. Die Verschlüsselung
schützt nicht vor einem kompromittierten Gerät oder einem Angreifer, der die entsperrte
App verwenden kann. Fotos und Notizen bleiben auf dem Gerät; eine Offline-OCR-Funktion
gibt es nicht.
