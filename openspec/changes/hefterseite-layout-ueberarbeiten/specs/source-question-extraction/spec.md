# Spec Delta

## MODIFIED Requirements

### Requirement: Extrahierte und generierte Aufgaben getrennt halten
Schulbuddy MUST gültige Extraktionsergebnisse mit dem Hefteintrag verschlüsselt speichern und sie samt Status im Dialog „Erkannten Text anzeigen“ anzeigen, getrennt von generierten Übungen. Die Hefteintragskarte MUST keine Rubrik „Fragen und Arbeitsaufträge“ enthalten.

#### Scenario: Notiz mit beiden Aufgabentypen
- **WHEN** der Nutzer einen gespeicherten Hefteintrag mit extrahierten Fragen und separat erzeugten Übungen erneut öffnet
- **THEN** erscheinen die extrahierten Fragen mit ihren Quellen im Dialog des erkannten Texts und die Übungen auf der Übungsgruppen-Seite

#### Scenario: Erneute Fotoanalyse bei unverändertem Text
- **WHEN** die erneute Fotoanalyse denselben erkannten Text liefert
- **THEN** bleiben die gespeicherten Fragen und der abgeschlossene Extraktionsstatus unverändert

#### Scenario: Erneute Fotoanalyse bei geändertem Text
- **WHEN** die erneute Fotoanalyse einen anderen erkannten Text liefert
- **THEN** zeigt Schulbuddy keine Fragen aus der alten Textfassung als Ergebnisse für die neue Fassung an

#### Scenario: Text durch hinzugefügtes Foto erweitert
- **WHEN** einem Hefteintrag ein Foto hinzugefügt und sein erkannter Text dadurch erweitert wurde
- **THEN** startet die Fragenextraktion automatisch über den gesamten erweiterten Text und zeigt keine Ergebnisse der alten Textfassung als aktuelle Ergebnisse an
