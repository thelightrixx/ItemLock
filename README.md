# ItemLock v0.3.1

Mit ItemLock sperrst du einen Itemtyp vorübergehend auf dem ganzen Paper-Server, etwa eine Mace während eines Events. Die Regel gilt in allen Welten und Spielmodi. Spieler sehen ein Sperrsymbol mit Grund und Freigabezeit; das ursprüngliche Item bleibt erhalten.

## Einrichten

| Server | Java | JAR-Endung |
|---|---|---|
| Paper 1.21.x ab 1.21.1 | 21 | `paper-1.21.jar` |
| Paper/Purpur 26.1 | 25 | `paper.jar` |

Installiere genau eine Variante. Die Paketbibliothek ist enthalten; ein separates PacketEvents-Plugin, eine Datenbank und ein Resourcepack sind nicht nötig. Folia wird nicht unterstützt.

Nach dem Start hilft `/itemlock diagnostics` bei der Prüfung. Die [Installation](docs/index.html#/installation) erklärt auch die SHA-256-Prüfsummen. Teste ItemLock vor dem Event mit den tatsächlich eingesetzten Clients und Plugins, besonders bei Protokollübersetzern oder anderen Inventarplugins.

## Eine Sperre setzen

Halte das Item in der Haupthand und führe als Verwalter aus:

```text
/itemlock lock 2h Eventpause
/itemlock list
/itemlock unlock
```

Ohne Zeitangabe gilt `standard-dauer` aus `config/general.yml`, standardmäßig zwei Stunden. Das Verwaltungsrecht enthält keinen Bypass; prüfe die Wirkung mit einem Spieler ohne `itemlock.bypass`.

Sperrdaten, Ausrüstungssicherungen und Konfiguration im Ordner `plugins/ItemLock/` gemeinsam sichern. Die [Betriebsanleitung](docs/index.html#/betrieb) erklärt, was vor einem Update und einer Wiederherstellung zu beachten ist.

## Eventregeln wiederverwenden

`config/presets.yml` fasst mehrere Itemtypen zu einer Vorlage zusammen. Zum Beispiel:

```text
/itemlock preset show kampf
/itemlock preset apply kampf 2h
/itemlock preset confirm
```

Erst `confirm` übernimmt das ganze Paket. Die Vorschau gilt 60 Sekunden und nur für den Absender. `preset release kampf` bereitet die Freigabe der gerade aktiven Typen dieser Vorlage vor; bestehende Sperren werden unabhängig von ihrem ursprünglichen Ersteller ersetzt oder aufgehoben. Mit `/itemlock extend hand 30m` verlängerst du eine befristete Sperre.

Schreibänderungen werden vor dem Ersetzen gegen die Lesegrenze von 2 MiB je YAML-Datei geprüft. Eine zu große Änderung lässt den bisherigen Stand und seine Sicherung erhalten.

## Updates

`/itemlock update check` prüft auf eine neue stabile Version; `status` zeigt den Stand. Mit `/itemlock update apply confirm` wird die geprüfte JAR für den nächsten normalen Serverstart in Papers Update-Ordner gelegt. Die laufende JAR und die installierte Plattformvariante bleiben erhalten. Nötiges Recht: `itemlock.admin.update` (Standard: OP).

Automatische Prüfungen und Update-Texte stehen in `config/updates.yml`. Diese Datei separat mit `/itemlock update reload` neu laden. Der [Updateablauf im Handbuch](docs/index.html#/betrieb/plugin-updates) beschreibt Prüfung, Ordner und Fehlerfälle.

Beim Start erscheint ein blaues Banner mit Pluginversion und Plattform.

## Nachlesen

Im [Handbuch](https://thelightrixx.github.io/ItemLock/) stehen [erste Schritte](docs/index.html#/schnellstart), [Befehle](docs/index.html#/befehle), [Rechte](docs/index.html#/rechte) und [Konfiguration](docs/index.html#/config-uebersicht). `docs/index.html` lässt sich auch ohne Internet öffnen.

## Download und eigener Build

Im [Release v0.3.1](https://github.com/thelightrixx/ItemLock/releases/tag/v0.3.1) findest du die JARs und `SHA256SUMS.txt`. Prüfe den Hash der gewählten Datei vor der Installation.

Zum Bauen brauchst du JDK 25 oder neuer und Python ab 3.10. Unter Windows führt `build_all_jars.bat nobump ci` alle Prüfungen aus und stellt die Ergebnisse in `dist/` bereit. Maven wird gefunden oder als Version 3.9.11 heruntergeladen. Die [Entwicklungsanleitung](docs/index.html#/projektstandard) beschreibt auch den Build unter Linux und macOS. Ein Build erhöht keine Versionsnummer.

## Lizenz

Plugin und Quellcode: [GPL-3.0](LICENSE). Hinweise zu den eingebetteten Bibliotheken stehen in [THIRD_PARTY.md](THIRD_PARTY.md). Die Lizenzhinweise der Handbuchschriften liegen unter [docs/licenses/](docs/licenses/).
