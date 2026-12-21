# Spec Delta

## Purpose

Hefteinträge werden nach Fach gruppiert dargestellt, und das Fach lässt sich beim Hinzufügen eines Fotos per Freitext oder aus bestehenden Fächern wählen.

## ADDED Requirements

### Requirement: Hefteinträge nach Fach gruppieren
Das System SHALL auf der Startansicht jedes Fach genau einmal als Kategorie mit der Anzahl seiner Hefteinträge anzeigen, statt jeden Hefteintrag einzeln aufzulisten. Fachnamen MUST ohne Beachtung von Groß-/Kleinschreibung und umgebender Leerzeichen als gleich gelten. Die Kategorien SHALL alphabetisch sortiert sein.

#### Scenario: Mehrere Fotos zum selben Fach
- **WHEN** zwei Hefteinträge mit dem Fach „Geographie“ und „geographie “ existieren
- **THEN** zeigt die Startansicht eine Kategorie „Geographie“ mit zwei Einträgen

#### Scenario: Unterschiedliche Fächer
- **WHEN** Hefteinträge zu „Biologie“ und „Geographie“ existieren
- **THEN** zeigt die Startansicht zwei getrennte Kategorien

#### Scenario: Bestehende Daten
- **WHEN** die App mit bereits gespeicherten Hefteinträgen startet
- **THEN** erscheinen diese ohne Datenänderung in den passenden Kategorien

#### Scenario: Keine Hefteinträge
- **WHEN** noch kein Hefteintrag existiert
- **THEN** zeigt die Startansicht den bisherigen Leerhinweis

### Requirement: Kategorie öffnen
Das System SHALL beim Auswählen einer Kategorie die Hefteinträge dieses Fachs mit allen bisherigen Funktionen anzeigen und eine Rückkehr zur Startansicht ermöglichen. Wird der letzte Hefteintrag eines Fachs gelöscht, MUST die Kategorie verschwinden und die Startansicht erscheinen.

#### Scenario: Einträge ansehen
- **WHEN** Lernende die Kategorie „Geographie“ öffnen
- **THEN** werden nur die Hefteinträge dieses Fachs in der bisherigen Reihenfolge angezeigt

#### Scenario: Letzten Eintrag löschen
- **WHEN** Lernende den einzigen Hefteintrag einer geöffneten Kategorie löschen
- **THEN** kehrt das System zur Startansicht zurück und die Kategorie ist nicht mehr vorhanden

### Requirement: Foto in Kategorie hinzufügen
Das System SHALL in einer geöffneten Kategorie das Hinzufügen eines Fotos anbieten, bei dem das Fach dieser Kategorie vorausgewählt ist.

#### Scenario: Foto aus Kategorie
- **WHEN** Lernende in der Kategorie „Geographie“ ein Foto hinzufügen
- **THEN** erscheint der Dialog mit vorbelegtem Fach „Geographie“ und der neue Eintrag landet in dieser Kategorie

### Requirement: Kombinierte Fachauswahl
Das System SHALL im Dialog „Neuer Hefteintrag“ ein Fachfeld bereitstellen, in das Freitext eingegeben werden kann und das zusätzlich die bestehenden Fächer als Auswahlliste anbietet. Ein gewähltes oder gleichnamig eingegebenes bestehendes Fach MUST in der Schreibweise des vorhandenen Fachs übernommen werden. Ein leeres Fach MUST abgelehnt werden.

#### Scenario: Bestehendes Fach wählen
- **WHEN** Lernende das Feld öffnen und „Biologie“ aus der Liste wählen
- **THEN** wird „Biologie“ als Fach übernommen und der neue Eintrag der bestehenden Kategorie zugeordnet

#### Scenario: Neues Fach eintippen
- **WHEN** Lernende „Chemie“ eingeben, das noch nicht existiert
- **THEN** wird eine neue Kategorie „Chemie“ angelegt

#### Scenario: Abweichende Schreibweise
- **WHEN** Lernende „geographie“ eingeben, obwohl „Geographie“ existiert
- **THEN** wird der Eintrag der Kategorie „Geographie“ zugeordnet

#### Scenario: Erster Eintrag
- **WHEN** noch keine Fächer existieren
- **THEN** funktioniert das Feld als reines Freitextfeld ohne Auswahlliste
