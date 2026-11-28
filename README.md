# ItemLock v0.2.0

Serverweite zeitweise Item-Sperren fuer Events mit grauen Platzhaltern und Verwaltung.

## Handbuch

Lies das [ItemLock Handbuch](https://thelightrixx.github.io/ItemLock/) oder öffne [docs/index.html](docs/index.html) direkt im Browser. Navigation, Suche, Farbschema, Schriften und Druckansicht funktionieren offline.

| Aufgabe | Einstieg |
|---|---|
| Plugin einrichten | [Installation](docs/index.html#/installation) |
| Erste Schritte | [Schnellstart](docs/index.html#/schnellstart) |
| Syntax und Beispiele | [Befehle](docs/index.html#/befehle) |
| Betrieb und Sicherungen | [Betrieb](docs/index.html#/betrieb) |
| Änderungen nachlesen | [Changelog](docs/index.html#/changelog) |
| Bauen oder veröffentlichen | [Projektstandard](docs/index.html#/projektstandard) |

Mit Strg+K oder / durchsuchst du das Handbuch. Abschnittslinks führen direkt zur passenden Stelle. Die Druckansicht enthält das gesamte Handbuch mit geöffneten Details.

## Voraussetzungen und JARs

Das [Release v0.2.0](https://github.com/thelightrixx/ItemLock/releases/tag/v0.2.0) enthält alle passenden JARs und SHA256SUMS.txt.

| Einsatzort | Voraussetzung | Variante |
|---|---|---|
| Backend | Paper/Purpur 1.21.1, Java 21 | paper-1.21 |
| Backend | Paper/Purpur 26.1, Java 25 | paper |

Genau eine passende Paper-JAR installieren. Beide Varianten enthalten dieselben Funktionen; sie werden getrennt gegen ihre jeweilige API gebaut. Vor Updates Datenordner und Welten sichern, alte JAR ersetzen und regulär neu starten. Folia wird nicht unterstützt.

## Funktionen und bestehende Betriebshinweise

Mit ItemLock sperrst du Gegenstände für ein Event auf deinem Paper-Server. Eine Sperre gilt für alle Exemplare des gewählten Itemtyps. Spieler sehen stattdessen einen grauen Platzhalter mit Namen, Anzahl, Grund und Freigabezeit; das Original und seine Daten bleiben erhalten.

[Downloads v0.1.4-alpha](https://github.com/thelightrixx/ItemLock/releases/tag/v0.1.4-alpha) · [Online-Handbuch](https://thelightrixx.github.io/ItemLock/) · [Changelog](https://thelightrixx.github.io/ItemLock/#/changelog)

### Handbuch

Das [ItemLock-Handbuch](https://thelightrixx.github.io/ItemLock/) führt durch Installation und Bedienung und enthält alle Befehle, Einstellungen und Hinweise zur Fehlerbehebung. Du kannst die Datei direkt im Browser öffnen und auch offline lesen. Die 19 Themen sind über Navigation und Suche erreichbar.

| Aufgabe | Einstieg |
| --- | --- |
| Plugin zum ersten Mal einrichten | [Installation und Voraussetzungen](https://thelightrixx.github.io/ItemLock/#/installation) |
| Die erste Eventregel setzen | [Schnellstart mit Befehlsvorschau](https://thelightrixx.github.io/ItemLock/#/schnellstart) |
| Zeit und Grund im Spiel bearbeiten | [Inventarmenü](https://thelightrixx.github.io/ItemLock/#/menue) |
| Syntax, Aliase und Rechte nachschlagen | [Befehlsreferenz](https://thelightrixx.github.io/ItemLock/#/befehle), [Permissions](https://thelightrixx.github.io/ItemLock/#/rechte) |
| Dauer, Uhrzeit oder Datum angeben | [Zeitformate und Zeitzonen](https://thelightrixx.github.io/ItemLock/#/zeiten) |
| Schutzumfang und Grenzen verstehen | [Schutzverhalten](https://thelightrixx.github.io/ItemLock/#/schutz) |
| Ausrüstungsoriginale wiederherstellen | [Ausrüstung und Wiederherstellung](https://thelightrixx.github.io/ItemLock/#/ausruestung) |
| Einstellungen, Menüs oder Texte ändern | [Konfigurationsübersicht](https://thelightrixx.github.io/ItemLock/#/config-uebersicht) |
| Aktualisieren, sichern oder einen Fehler untersuchen | [Betrieb](https://thelightrixx.github.io/ItemLock/#/betrieb), [Sperrdaten](https://thelightrixx.github.io/ItemLock/#/speicher), [Fehlerbehebung](https://thelightrixx.github.io/ItemLock/#/fehlerbehebung) |
| Projekt bauen oder Änderungen nachlesen | [Build und Prüfungen](https://thelightrixx.github.io/ItemLock/#/entwickeln), [Changelog](https://thelightrixx.github.io/ItemLock/#/changelog) |

Mit `Strg+K`, `⌘+K` oder `/` durchsuchst du auch Konfigurationsschlüssel. Das `#` an einer Überschrift führt direkt zum Abschnitt. Die Druckfunktion gibt das ganze Handbuch einschließlich der Standardkonfigurationen aus und ermöglicht das Speichern als PDF.

### Voraussetzungen und JARs

| Server | JAR in dist/ | Laufzeit |
| --- | --- | --- |
| Paper 26.1.2 und 26.3 | `ItemLock-v0.1.4-alpha-paper.jar` | Java 25 |
| Paper 1.21.x ab 1.21.1 | `ItemLock-v0.1.4-alpha-paper-1.21.jar` | Java 21 oder neuer |

Installiere **genau eine** passende Variante in `plugins/` und starte den Server normal. PacketEvents 2.14.0 ist eingebettet; ein separates Plugin und ein Resourcepack sind nicht nötig. Folia wird nicht unterstützt. Die lokalen Laufzeitproben verwenden Paper 1.21.1, 26.1.2 und 26.3; andere Patchstände und zusätzliche Plugins benötigen eine eigene Integrationsprüfung.

Vor Installation und Updates den Pluginordner, Welten und Spielerdaten sichern. Beim Start zeigt ein türkises IL-Banner Pluginname, Version, Autor und Serverplattform. Anschließend die Aktivierung im Serverlog und `/itemlock diagnostics` prüfen. Unter `plugins/ItemLock/` entstehen Konfiguration und Sperrspeicher.

### Schnellstart

```text
/itemlock lock 2h Event ohne Mace
/itemlock lock mace 2h Event ohne Mace
/itemlock info mace
/itemlock list
/itemlock unlock
```

`/itemlock` öffnet für Verwalter das Inventarmenü, für andere Spieler die Liste. `/il` ist der Hauptalias. `lock` und `unlock` ohne Itemtyp wirken auf das Item in der Haupthand; ohne Zeitangabe gilt `standard-dauer` aus `config/general.yml` (Standard `2h`). `hand` wählt denselben Typ ausdrücklich; eine Regel betrifft alle Exemplare dieses Typs, auch mit eigenen Namen oder Verzauberungen. Menüeingaben für Zeit und Grund bleiben privat. Freigaben im Menü werden bestätigt; `unlock` gibt sofort frei.

Dauern wie `30m` und `2h30m`, heutige Uhrzeiten wie `20:00`, Datum und Zeit wie `2026-11-22T20:00+01:00` sowie `perm` sind möglich. Ortszeiten richten sich standardmäßig nach `Europe/Berlin`. Vergangene oder wegen einer Zeitumstellung uneindeutige Ortszeiten werden abgewiesen.

### Rechte und Schutz

`itemlock.view` gilt standardmäßig für alle. `itemlock.admin` bündelt Verwaltung, Reload, Diagnose und Ansicht und gilt standardmäßig für OPs. Es enthält **keinen Bypass**. `itemlock.bypass` ist standardmäßig aus und muss ausdrücklich gewährt werden. Auch Creative und OP unterliegen sonst den Regeln. Automaten besitzen keinen Spieler-Bypass.

ItemLock prüft Inventaraktionen, Benutzung, Kampf, Ausrüstung, Herstellung, Verarbeitung und Transport. Behälter mit gesperrtem Inhalt sind als Ganzes gesperrt; die Verschachtelungsprüfung ist begrenzt. Spieler dürfen gesperrte Bodendrops aufnehmen. Normale Verlustregeln wie Tod, Lava und Despawn bleiben wirksam.

Die normale graue Anzeige entsteht nur beim Versand an den Client. Bereits angelegte gesperrte Rüstung und Elytren werden mit einem wirkungslosen Träger neutralisiert, der das vollständige Original in eigenen Itemdaten enthält. Freigabe, Bypass und sauberes Verlassen beziehungsweise Beenden stellen es wieder her. Vor einer Deinstallation betroffene Spieler einloggen lassen und die [Wiederherstellungsanleitung](https://thelightrixx.github.io/ItemLock/#/ausruestung) beachten.

Der Creative-Katalog des Clients lässt sich ohne Resourcepack oder Mod nicht grau einfärben. Fremdplugins, die normale Paper-Ereignisse umgehen, können den Schutz beeinflussen. Bereits ausgelöste Effekte werden nicht rückgängig gemacht. Mehr dazu steht im [Handbuch](https://thelightrixx.github.io/ItemLock/#/schutz).

### Konfiguration und Daten

| Datei unter plugins/ItemLock/ | Aufgabe |
| --- | --- |
| `config/general.yml` | Zeitzone, Standarddauer und Abstand zwischen Sperrhinweisen |
| `config/gui.yml` | Platzhalter, Menüplätze und Dauer-Schaltflächen |
| `config/messages.yml` | Deutsche Nachrichten und Menüs mit MiniMessage |
| `sperren.yml` | Regeln mit Formatkennung 1 |
| `sperren.yml.bak` | Unmittelbar vorheriger Speicherstand |

`/itemlock reload` prüft die drei Konfigurationsdateien vor ihrer gemeinsamen Übernahme. Bei einem Lade- oder Validierungsfehler bleibt der bisherige Stand aktiv. Sperrdaten werden dabei nicht neu geladen. `sperren.yml` nur bei gestopptem Server bearbeiten.

Schreibaufträge laufen außerhalb des Serverthreads in einer einzelnen begrenzten Warteschlange. Erst eine erfolgreiche atomare Speicherung veröffentlicht die Regel. Speicherfehler erhalten den vorherigen Stand; beschädigte Dateien werden nicht stillschweigend geleert. Die `.bak` ersetzt keine vollständige Serversicherung.

### Bauen und prüfen

Voraussetzungen: JDK 25 und Python 3.10 oder neuer. Das Windows-Skript benötigt PowerShell 5.1 oder 7 und verwendet Maven aus `ITEMLOCK_MVN`, dem PATH oder `.tools/`. Bei Bedarf lädt es Maven 3.9.11 mit festgelegter SHA-512. `-Offline` benötigt vorhandene Werkzeuge und Abhängigkeiten.

```bat
build_all_jars.bat -Coverage
```

Mit eigenem Maven unter Windows, Linux oder macOS:

```text
python scripts/check-version.py
python scripts/check-docs.py
python -m unittest discover -s scripts/tests -v
mvn -B -ntp -Pcoverage clean verify
python scripts/prepare-release.py
```

Der Build prüft beide Servervarianten und erstellt JARs, das zugehörige Quellarchiv sowie `dist/SHA256SUMS.txt`. Die Artefaktprüfung kontrolliert Metadaten, Java-21-Bytecode, eingebettete Klassen und Paketisolierung. Das Quellarchiv verwendet eine Positivliste von Projektdateien; lokale Werkzeuge, Buildausgaben und Testserver gehören nicht dazu. Die [Prüfsummen-Anleitung](https://thelightrixx.github.io/ItemLock/#/installation/download-pruefen) erklärt den Vergleich unter Windows, Linux und macOS.

`common/` enthält die plattformunabhängige Logik, `protocol/` die isolierte Paketbibliothek. `paper/` und `paper-1.21/` kompilieren dieselben Paper-Quellen und Tests gegen beide API-Reihen. Abdeckungsberichte liegen unter `*/target/site/jacoco/`. `.github/workflows/build.yml` prüft jeden Push auf `main` und Pull Requests und stellt die Build-Artefakte bereit. Ein zur Projektversion passender `v*`-Tag veröffentlicht nach erfolgreicher Prüfung beide JARs, das Quellarchiv und die Prüfsummen als GitHub Release. Versionen mit Vorabkennung werden als Vorabversion markiert. `.github/workflows/pages.yml` veröffentlicht das Handbuch aus `docs/` über GitHub Pages.

Die Projektversion lässt sich mit `python scripts/set-version.py --increment patch` synchronisieren. Danach den Changelog mit Datum, Änderungen und Update-Hinweisen ergänzen. Vor einem Event sind zusätzliche [Spielertests mit den tatsächlich eingesetzten Plugins](https://thelightrixx.github.io/ItemLock/#/betrieb/vor-jedem-event-pruefen) erforderlich. Die Version bleibt bis zur entsprechenden Praxisprüfung eine Alpha.

### Änderungen dieser Version

`/itemlock lock` und `/itemlock unlock` wirken ohne Argumente auf das Item in der Haupthand. Ohne Zeitangabe gilt der neue, optionale Schlüssel `standard-dauer` aus `config/general.yml` (Standard `2h`). Sperren lassen sich damit vollständig im Spiel setzen und aufheben, ohne `sperren.yml` zu bearbeiten.

Der Audit dieser Version behebt außerdem: eine Ausnahme beendete die sekündliche Sperrprüfung dauerhaft, Speicheraufträge konnten bei einem Error ohne Rückmeldung hängen bleiben, beschädigte Ausrüstungssicherungen lösten Ausnahmen im Inventar-Handler aus, und fünf Nachrichtenschlüssel waren wirkungslos. Alle Details stehen im [Changelog](https://thelightrixx.github.io/ItemLock/#/changelog).

Beim Update von v0.1.3-alpha die JAR bei gestopptem Server ersetzen. Konfiguration, Permissions und Sperrdaten bleiben kompatibel; `standard-dauer` ist optional, es gibt keine neuen Pflichtfelder und keine Datenmigration.

### Lizenz

Plugin und Quellcode stehen unter [GPL-3.0](LICENSE). Versionen, Herkunft und Lizenzhinweise eingebetteter Bibliotheken stehen in [THIRD_PARTY.md](THIRD_PARTY.md). Die Paketbibliothek bedingt eine andere Lizenzsituation als bei PunishSystem.

## Entwicklung und Veröffentlichungen

Aufbau und Abläufe folgen PunishSystem: gemeinsamer Kern in common/, Plattformadapter in eigenen Modulen, deutsches Offline-Handbuch unter docs/ und Werkzeuge unter scripts/. Fachlich notwendige Zusatzmodule bleiben erhalten.

```powershell
build_all_jars.bat nobump ci
# Alternativ mit vorhandenem Maven:
mvn -B -ntp clean verify
python scripts/check-version.py
python scripts/check-docs.py
python scripts/prepare-release.py
```

Build: JDK 25 oder neuer, Maven 3.9.11 und Python 3.10 oder neuer. Java-Bytecode: Release 21. Geprüfte JARs, Release-Text und Prüfsummen liegen unter dist/. Gewöhnliche Builds ändern keine Version.

Versionen heißen vMajor.Minor.Patch. Patch ist die Vorgabe für Korrekturen und kleine Erweiterungen, Minor für umfassende Änderungen. Mit scripts/bump-build.ps1 ausdrücklich erhöhen, danach README, Handbuch und Changelog aktualisieren. GitHub Actions prüft main unter Windows und Linux; nach erfolgreichem Build und Pages-Deployment erstellt ein passender Versions-Tag den stabilen Release.

Kompilierung und automatisierte Tests ersetzen keine Spielertests auf beiden Servervarianten. Bestehende Daten, Rechte, Plugin-Abhängigkeiten und Updatepfade vor dem Produktiveinsatz auf einer getrennten Testinstanz prüfen.

## Lizenz

Plugin und Quellcode stehen unter der [GNU GPL-3.0](LICENSE). Die Handbuchgestaltung stammt aus PunishSystem; ihre MIT-Lizenz und die eingebetteten Schriftlizenzen bleiben erhalten.
