# ItemLock v0.4.1

Kleines Experiment für **Paper/Purpur 26.1 mit Java 25**. Folia wird nicht unterstützt; neue Builds für 1.21 sind nicht vorgesehen. Frühere Releases bleiben verfügbar.

Sperrt Itemtypen zeitweise auf dem gesamten Server. Spieler sehen einen Platzhalter mit Grund und Freigabezeit; die Originalitems bleiben erhalten.

`/itemlock lock hand 30m Event` sperrt den gehaltenen Itemtyp, `unlock hand` hebt die Sperre auf. `menu` öffnet die Verwaltung, `list` und `info hand` zeigen Sperren. `preset list` und `preset show <Vorlage>` zeigen Eventvorlagen; `preset apply <Vorlage>` bereitet ihre bestätigte Anwendung vor. Rechte: `itemlock.view` und `itemlock.manage`; Verwaltungsrechte enthalten keinen Bypass.

Einstellungen liegen unter `config/`, Sperren in `sperren.yml`. PacketEvents ist eingebettet; ein zusätzliches PacketEvents-Plugin, eine Datenbank und ein Resourcepack sind nicht nötig. Vor Events mit den eingesetzten Clients und Inventarplugins ausprobieren.

## Installation und Befehle

Die JAR aus den [GitHub-Releases](https://github.com/thelightrixx/ItemLock/releases/latest) in `plugins/` legen und den Server starten. Je Plugin nur eine JAR installieren. Bestehende Konfigurationen und Daten weiterverwenden.

`/itemlock help` zeigt die erlaubten Befehle, `version` die installierte Version, `reload` lädt Einstellungen und Texte und `diagnostics` hilft bei der Fehlersuche. Verwaltungsrechte: `itemlock.reload`, `itemlock.diagnostics` und `itemlock.update` (Standard: OP).

## Updates und Build

`/itemlock update check` prüft stabile GitHub-Releases, `update status` zeigt den Stand. `update apply confirm` lädt die geprüfte JAR in Papers Update-Ordner; übernommen wird sie beim nächsten normalen Serverstart. `config/updates.yml` steuert automatische Prüfungen und Texte. Die SHA-256-Prüfsummen bleiben Teil jedes Releases.

Mit JDK 25 oder neuer `build_all_jars.bat` starten. Maven wird gefunden oder bei Bedarf geprüft heruntergeladen; Python ist nicht erforderlich. Der Build führt alle Tests aus und legt JAR und `SHA256SUMS.txt` in `dist/` ab. `build_all_jars.bat nobump ci` bleibt gültig. Unter Linux/macOS: `mvn clean verify` (JAR in `target/`). Builds ändern keine Versionsnummer.

GitHub baut und testet Änderungen automatisch. Ein Tag im Format `vMajor.Minor.Patch`, passend zu `pom.xml`, veröffentlicht die JAR mit Prüfsumme. Die Projekte haben keine gemeinsame Quellcode-Vorlage.

Lizenz: [GPL-3.0](LICENSE). Eingebettete Bibliotheken und ihre Lizenzen: [THIRD_PARTY.md](THIRD_PARTY.md).
