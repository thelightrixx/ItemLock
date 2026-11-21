from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
VERSION_PATTERN = r"v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-(?:alpha|beta|rc)(?:\.[1-9]\d*)?)?"


def version():
    return ET.parse(ROOT / "pom.xml").findtext("m:version", namespaces=NS)


def check():
    current = version()
    if not re.fullmatch(VERSION_PATTERN, current or ""):
        raise ValueError("Version muss vX.Y.Z entsprechen, optional mit -alpha, -beta oder -rc.")
    for module in ("common", "protocol", "paper", "paper-1.21"):
        actual = ET.parse(ROOT / module / "pom.xml").findtext("m:parent/m:version", namespaces=NS)
        if actual != current:
            raise ValueError(f"Abweichende Version in {module}: {actual}")
    for name in ("README.md", "docs/index.html", "THIRD_PARTY.md"):
        if current not in (ROOT / name).read_text(encoding="utf-8"):
            raise ValueError(f"Aktuelle Version fehlt in {name}")
    readme = (ROOT / "README.md").read_text(encoding="utf-8")
    docs = (ROOT / "docs/index.html").read_text(encoding="utf-8")
    if not readme.startswith(f"# ItemLock {current}\n"):
        raise ValueError("README-Titel stimmt nicht mit der Projektversion überein.")
    if f'<span class="ver">{current}</span>' not in docs:
        raise ValueError("Versionsanzeige des Handbuchs ist veraltet.")
    if f'<h2 data-anchor="{current.replace(".", "-")}">{current}</h2>' not in docs:
        raise ValueError("Changelog-Eintrag für die aktuelle Version fehlt.")
    return current


def main():
    print(f"Versionen und Dokumentation konsistent: {check()}")


if __name__ == "__main__":
    main()
