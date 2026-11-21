from pathlib import Path
import hashlib
import os
import runpy
import shutil
import tempfile
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ROOT_FILES = ("pom.xml", "README.md", "LICENSE", "THIRD_PARTY.md", "build_all_jars.bat", ".editorconfig", ".gitattributes", ".gitignore")
SOURCE_DIRS = (".mvn", ".github", "common", "protocol", "paper", "paper-1.21", "scripts", "docs")
EXCLUDED_DIRS = {"target", "__pycache__", ".git", ".tools", ".secrets", ".aws", "node_modules"}
SOURCE_SUFFIXES = {".java", ".xml", ".yml", ".yaml", ".md", ".html", ".css", ".js", ".py", ".ps1", ".bat", ".txt", ".config"}


def source_files(root=ROOT):
    files = []
    for name in ROOT_FILES:
        path = root / name
        if not path.is_file() or path.is_symlink():
            raise ValueError(f"Projektdatei fehlt oder ist ein symbolischer Link: {name}")
        files.append(path)
    for name in SOURCE_DIRS:
        directory = root / name
        if not directory.exists():
            continue
        if directory.is_symlink():
            raise ValueError(f"Symbolisches Quellverzeichnis: {name}")
        for current, directories, names in os.walk(directory, followlinks=False):
            directories[:] = sorted(d for d in directories if d not in EXCLUDED_DIRS and not d.startswith("."))
            for child in directories:
                if (Path(current) / child).is_symlink():
                    raise ValueError(f"Symbolisches Quellverzeichnis: {Path(current) / child}")
            for filename in sorted(names):
                path = Path(current) / filename
                if path.name == "AGENTS.md" or path.suffix not in SOURCE_SUFFIXES or path.name.startswith("."):
                    continue
                if path.is_symlink():
                    raise ValueError(f"Symbolische Quelldatei: {path}")
                files.append(path)
    return sorted(files, key=lambda path: path.relative_to(root).as_posix())


def write_sources(path, version, root=ROOT):
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as archive:
        for source in source_files(root):
            name = f"ItemLock-{version}/{source.relative_to(root).as_posix()}"
            info = zipfile.ZipInfo(name, date_time=(2026, 11, 21, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            archive.writestr(info, source.read_bytes())


def check_jar(path, version, api):
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        if archive.testzip() is not None or len(names) != len(set(names)):
            raise ValueError(f"Beschädigte oder doppelte JAR-Einträge: {path.name}")
        metadata = archive.read("plugin.yml").decode("utf-8")
        for expected in ("name: ItemLock", f"version: {version}", f"api-version: '{api}'"):
            if expected not in metadata.splitlines():
                raise ValueError(f"Falsche Metadaten in {path.name}: {expected}")
        if "${" in metadata:
            raise ValueError("Unaufgelöste Maven-Variable in plugin.yml")
        expected_packets = ET.parse(ROOT / "pom.xml").findtext(
            "m:properties/m:packetevents.version", namespaces={"m": "http://maven.apache.org/POM/4.0.0"})
        for component in ("api", "spigot", "netty-common"):
            entry = f"META-INF/packetevents_{component}_version.txt"
            if entry not in names or archive.read(entry).decode("utf-8").strip() != expected_packets:
                raise ValueError(f"Falsche oder fehlende PacketEvents-Version ({component}); erwartet: {expected_packets}")
        required = (
            "de/lightrixx/itemlock/paper/ItemLock.class",
            "de/lightrixx/itemlock/protocol/PaketDienst.class",
            "de/lightrixx/itemlock/libs/com/github/retrooper/packetevents/PacketEvents.class",
            "de/lightrixx/itemlock/libs/io/github/retrooper/packetevents/factory/spigot/SpigotPacketEventsBuilder.class",
            "de/lightrixx/itemlock/libs/kyori/adventure/nbt/BinaryTag.class",
            "de/lightrixx/itemlock/libs/kyori/adventure/text/object/ObjectContents.class",
            "de/lightrixx/itemlock/libs/kyori/examination/Examinable.class",
            "de/lightrixx/itemlock/libs/gson/Gson.class",
            "META-INF/LICENSE", "META-INF/THIRD_PARTY.md",
            "META-INF/licenses/adventure-MIT.txt", "META-INF/licenses/examination-MIT.txt",
            "META-INF/licenses/gson-Apache-2.0.txt",
            "config/general.yml", "config/gui.yml", "config/messages.yml",
        )
        for entry in required:
            if entry not in names:
                raise ValueError(f"Fehlender JAR-Inhalt: {entry}")
        forbidden = ("com/github/retrooper/", "io/github/retrooper/", "net/kyori/", "com/google/gson/", "org/bukkit/", "org/yaml/", "org/junit/", "org/mockito/")
        if any(name.startswith(forbidden) for name in names):
            raise ValueError("Nicht isolierte Bibliotheken, Plattform- oder Testklassen in der JAR")
        for name in names:
            if name.startswith("de/lightrixx/itemlock/") and not name.startswith("de/lightrixx/itemlock/libs/") and name.endswith(".class"):
                data = archive.read(name)
                if data[:4] != b"\xca\xfe\xba\xbe" or int.from_bytes(data[6:8], "big") != 65:
                    raise ValueError(f"Java-21-Bytecode erwartet: {name}")


def main():
    version = runpy.run_path(str(ROOT / "scripts/check-version.py"))["check"]()
    runpy.run_path(str(ROOT / "scripts/check-docs.py"))["check"]()
    dist = ROOT / "dist"
    dist.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".itemlock-", dir=dist) as temporary:
        staging = Path(temporary)
        files = []
        for module, suffix, api in (("paper", "paper", "26.1"), ("paper-1.21", "paper-1.21", "1.21")):
            source = ROOT / module / "target" / f"ItemLock-{version}-{suffix}.jar"
            check_jar(source, version, api)
            target = staging / source.name
            shutil.copyfile(source, target)
            files.append(target)
        sources = staging / f"ItemLock-{version}-sources.zip"
        write_sources(sources, version)
        files.append(sources)
        sums = ""
        for path in files:
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            sums += f"{digest}  {path.name}\n"
        (staging / "SHA256SUMS.txt").write_text(sums, encoding="utf-8", newline="\n")
        for path in files + [staging / "SHA256SUMS.txt"]:
            os.replace(path, dist / path.name)
    print(f"{len(files)} Artefakte geprüft und vorbereitet: {dist}")


if __name__ == "__main__":
    main()
