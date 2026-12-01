# Eingebettete Bibliotheken

ItemLock v0.4.1 enthält PacketEvents 2.14.0 (API, Spigot-Implementierung und Netty-Common).

- Projekt und Quellcode: https://github.com/retrooper/packetevents/tree/v2.14.0
- Lizenz: GNU General Public License v3.0; vollständiger Text in LICENSE und in der JAR unter META-INF/LICENSE.
- Einbettung: getrennte Paketnamen unter de.lightrixx.itemlock.libs; kein separates PacketEvents-Plugin erforderlich.
- An PacketEvents selbst wurden keine Quellcodeänderungen vorgenommen; die Paketnamen werden beim Build versetzt.

Zusätzlich enthalten sind Adventure API/Key/NBT 4.26.1 und Examination API/String 1.3.0, jeweils unter MIT-Lizenz, sowie Gson 2.13.2 unter Apache-2.0. Ihre Paketnamen liegen ebenfalls ausschließlich unter `de.lightrixx.itemlock.libs`. Die unveränderten Lizenzhinweise liegen unter `META-INF/licenses/` in der JAR.

- Adventure, versioniertes Quellarchiv: https://repo.maven.apache.org/maven2/net/kyori/adventure-nbt/4.26.1/adventure-nbt-4.26.1-sources.jar
- Examination, versioniertes Quellarchiv: https://repo.maven.apache.org/maven2/net/kyori/examination-api/1.3.0/examination-api-1.3.0-sources.jar
- Gson: https://github.com/google/gson

Paper stellt seine API, Netty, seine native Adventure-Text-API und SnakeYAML bereit. Die private Bibliothekskopie wird ausschließlich für den Paketcode unter `de.lightrixx.itemlock.protocol` in einem eigenen Build-Schritt versetzt; die Paper-Anbindung behält ihre nativen Adventure-Typen. Die JARs und der zugehörige ItemLock-Quellcode werden unter GPL-3.0 bereitgestellt.
