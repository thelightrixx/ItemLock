from html import unescape
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
import re
import runpy

ROOT = Path(__file__).resolve().parents[1]


def slug(text):
    text = text.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


class Handbook(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids = set()
        self.pages = {}
        self.links = []
        self.external_resources = []
        self.page = None
        self.heading = None

    def handle_starttag(self, tag, attributes):
        attrs = dict(attributes)
        if identifier := attrs.get("id"):
            if identifier in self.ids:
                raise ValueError(f"Doppelte HTML-ID: {identifier}")
            self.ids.add(identifier)
        if tag == "section" and "page" in attrs.get("class", "").split():
            self.page = attrs["id"]
            if not attrs.get("data-title") or not attrs.get("data-group"):
                raise ValueError(f"Seitentitel oder Gruppe fehlt: {self.page}")
            self.pages[self.page] = set()
        if self.page and tag in {"h2", "h3"}:
            self.heading = {"tag": tag, "anchor": attrs.get("data-anchor"), "text": ""}
        if self.page and "cmd-card" in attrs.get("class", "").split():
            self.pages[self.page].add(attrs["data-anchor"])
        if tag in {"a", "link", "script", "img"}:
            if target := attrs.get("href") or attrs.get("src"):
                self.links.append(target)
                if tag != "a" and urlsplit(target).scheme in {"http", "https"}:
                    self.external_resources.append(target)

    def handle_data(self, data):
        if self.heading:
            self.heading["text"] += data

    def handle_endtag(self, tag):
        if self.heading and tag == self.heading["tag"]:
            base = self.heading["anchor"] or slug(self.heading["text"])
            anchor = base
            number = 2
            while anchor in self.pages[self.page]:
                anchor = f"{base}-{number}"
                number += 1
            self.pages[self.page].add(anchor)
            self.heading = None
        if tag == "section":
            self.page = None


def check(root=ROOT):
    document = (root / "docs/index.html").read_text(encoding="utf-8")
    parser = Handbook()
    parser.feed(document)
    if len(parser.pages) < 10:
        raise ValueError("Handbuchthemen fehlen.")
    version = runpy.run_path(str(root / "scripts/check-version.py"))["version"]()
    expected_dist = {f"ItemLock-{version}-paper.jar", f"ItemLock-{version}-paper-1.21.jar", f"ItemLock-{version}-sources.zip", "SHA256SUMS.txt"}

    def route(fragment):
        if not fragment.startswith("/"):
            if fragment and fragment not in parser.ids:
                raise ValueError(f"HTML-Sprungziel fehlt: {fragment}")
            return
        parts = fragment.strip("/").split("/")
        if parts[0] not in parser.pages or (len(parts) > 1 and parts[1] not in parser.pages[parts[0]]):
            raise ValueError(f"Handbuchroute fehlt: #{fragment}")

    def link(target, base):
        parsed = urlsplit(target)
        if parsed.scheme or parsed.netloc:
            return
        path = (base / unquote(parsed.path)).resolve()
        if path != root.resolve() and root.resolve() not in path.parents:
            raise ValueError(f"Verweis außerhalb des Projekts: {target}")
        if parsed.path and not path.is_file():
            if not (path.parent == root / "dist" and path.name in expected_dist):
                raise ValueError(f"Lokaler Verweis fehlt: {target}")
        if not parsed.path or path == root / "docs/index.html":
            route(unquote(parsed.fragment))

    for target in parser.links:
        link(target, root / "docs")
    readme = (root / "README.md").read_text(encoding="utf-8")
    for name, text in (("README.md", readme), ("docs/index.html", document)):
        if re.search(r"\ufffd|\u00c3[\u00a4\u00b6\u00bc\u0084\u0096\u009c]", text):
            raise ValueError(f"Beschädigte UTF-8-Texte: {name}")
    if f"{len(parser.pages)} Themen" not in readme:
        raise ValueError("Themenzahl in README ist veraltet.")
    for target in re.findall(r"\[[^\]]+\]\(([^)]+)\)", readme):
        link(target, root)
    for name in ("general.yml", "gui.yml", "messages.yml"):
        source = (root / "paper/src/main/resources/config" / name).read_text(encoding="utf-8").rstrip()
        if source not in unescape(document):
            raise ValueError(f"Standardkonfiguration im Handbuch ist veraltet: {name}")
    metadata = (root / "paper/src/main/resources/plugin.yml").read_text(encoding="utf-8")
    for permission in re.findall(r"^  (itemlock\.[a-z.]+):", metadata, re.MULTILINE):
        if permission not in document:
            raise ValueError(f"Permission fehlt im Handbuch: {permission}")
    if parser.external_resources:
        raise ValueError("Das Offline-Handbuch lädt externe Ressourcen.")
    print(f"Handbuch geprüft: {len(parser.pages)} Themen, {len(parser.links)} Verweise und 3 Standardkonfigurationen.")


if __name__ == "__main__":
    check()
