from pathlib import Path
import argparse
import re
import runpy
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def update_version(new, root=ROOT):
    pattern = runpy.run_path(str(root / "scripts/check-version.py"))["VERSION_PATTERN"]
    if not re.fullmatch(pattern, new):
        raise ValueError("Ungültige Version; erwartet wird vX.Y.Z mit optionaler Vorabkennung.")
    old = ET.parse(root / "pom.xml").findtext("m:version", namespaces=NS)
    changes = {}
    for name in ("pom.xml", "common/pom.xml", "protocol/pom.xml", "paper/pom.xml", "paper-1.21/pom.xml"):
        path = root / name
        text = path.read_text(encoding="utf-8")
        if f"<version>{old}</version>" not in text:
            raise ValueError(f"Ausgangsversion fehlt in {name}")
        changes[path] = text.replace(f"<version>{old}</version>", f"<version>{new}</version>")
    for name in ("README.md", "THIRD_PARTY.md", "docs/index.html"):
        path = root / name
        text = path.read_text(encoding="utf-8")
        if name == "docs/index.html":
            match = re.search(r'<section\b[^>]*\bid="changelog"[^>]*>.*?</section>', text, re.DOTALL)
            if not match:
                raise ValueError("Changelog-Seite fehlt im Handbuch.")
            changes[path] = text[:match.start()].replace(old, new) + match.group() + text[match.end():].replace(old, new)
        else:
            changes[path] = text.replace(old, new)
    for path, text in changes.items():
        path.write_text(text, encoding="utf-8", newline="\n")
    return old


def main():
    parser = argparse.ArgumentParser(description="ItemLock-Version in Maven und aktueller Dokumentation synchronisieren.")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--version", help="Vollständige Version, zum Beispiel v0.1.2-alpha")
    group.add_argument("--increment", choices=("patch", "minor"))
    args = parser.parse_args()
    current = ET.parse(ROOT / "pom.xml").findtext("m:version", namespaces=NS)
    target = args.version
    if args.increment:
        match = re.fullmatch(r"v(\d+)\.(\d+)\.(\d+)(-.*)?", current)
        if not match:
            raise ValueError("Ungültige Ausgangsversion.")
        major, minor, patch = map(int, match.groups()[:3])
        minor, patch = (minor + 1, 0) if args.increment == "minor" else (minor, patch + 1)
        target = f"v{major}.{minor}.{patch}{match[4] or ''}"
    previous = update_version(target)
    print(f"Version synchronisiert: {previous} -> {target}. Changelog mit Datum, Änderungen und Update-Hinweisen ergänzen.")


if __name__ == "__main__":
    main()
