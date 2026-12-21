# Fragen und Arbeitsaufträge aus Hefteinträgen

## Purpose

Schulbuddy macht vorhandene Fragen und Arbeitsaufträge aus dem erkannten Hefteintrag sichtbar, ohne sie mit neu generierten Übungen zu vermischen.

## ADDED Requirements

### Requirement: Vorhandene Aufgaben quellengetreu extrahieren
Schulbuddy MUST auf unterstützten Geräten vorhandene Fragen und Arbeitsaufträge standardmäßig lokal anhand des OCR-Texts extrahieren. Jeder angezeigte Treffer MUST einen überprüfbaren Textausschnitt aus dem OCR-Text enthalten. Die Extraktion MUST weder Fragen erfinden noch Aufgaben beantworten.

#### Scenario: Frage und Arbeitsauftrag mit Quelle
- **WHEN** der OCR-Text „Warum regnet es?“ und „Beschreibe den Wasserkreislauf.“ enthält und das lokale Modell bereit ist
- **THEN** erscheinen beide mit ihrem jeweiligen Quelltext in der Liste der extrahierten Aufgaben, auch ohne Internet oder API-Schlüssel

#### Scenario: Nicht belegte Ausgabe
- **WHEN** das Modell eine angebliche Fundstelle liefert, die im OCR-Text nicht vorkommt
- **THEN** wird diese Ausgabe nicht als extrahierte Frage angezeigt oder gespeichert
- **AND** wenn alle gelieferten Treffer ungültig sind, meldet Schulbuddy einen Extraktionsfehler statt eines erfolgreichen leeren Ergebnisses

### Requirement: Ergebnis und Verfügbarkeit unterscheiden
Schulbuddy MUST zwischen einem erfolgreichen leeren Ergebnis, einem noch nicht bereiten oder nicht unterstützten Modell und einer fehlgeschlagenen Extraktion unterscheiden. Der OCR-Eintrag MUST davon unabhängig nutzbar bleiben.

#### Scenario: Text enthält keine Aufgaben
- **WHEN** die Extraktion erfolgreich läuft und keine Aufgaben findet
- **THEN** meldet Schulbuddy „Keine Fragen oder Arbeitsaufträge gefunden“

#### Scenario: Modell fehlt oder läuft nicht
- **WHEN** das lokale Modell nicht unterstützt wird, noch heruntergeladen werden muss oder die Extraktion fehlschlägt
- **THEN** zeigt Schulbuddy den zutreffenden Status an, nicht „Keine Fragen oder Arbeitsaufträge gefunden“
- **AND** betroffene Nutzer können den OCR-Eintrag weiter lesen und speichern

#### Scenario: Modelldownload
- **WHEN** das Modell herunterladbar ist, aber noch nicht bereitsteht
- **THEN** kann der Nutzer den Modelldownload ausdrücklich anstoßen und die lokale Extraktion nach Abschluss erneut starten
- **AND** Schulbuddy sendet dafür weder Foto noch OCR-Text

### Requirement: Extrahierte und generierte Aufgaben getrennt halten
Schulbuddy MUST gültige Extraktionsergebnisse mit dem Hefteintrag verschlüsselt speichern und in der Notiz getrennt von generierten Übungen anzeigen.

#### Scenario: Notiz mit beiden Aufgabentypen
- **WHEN** der Nutzer einen gespeicherten Hefteintrag mit extrahierten Fragen und separat erzeugten Übungen erneut öffnet
- **THEN** erscheinen beide in getrennten Bereichen und die extrahierten Fragen zeigen weiterhin ihre Quellen

#### Scenario: Erneute Fotoanalyse bei unverändertem Text
- **WHEN** die erneute Fotoanalyse denselben erkannten Text liefert
- **THEN** bleiben die gespeicherten Fragen und der abgeschlossene Extraktionsstatus unverändert

#### Scenario: Erneute Fotoanalyse bei geändertem Text
- **WHEN** die erneute Fotoanalyse einen anderen erkannten Text liefert
- **THEN** zeigt Schulbuddy keine Fragen aus der alten Textfassung als Ergebnisse für die neue Fassung an
