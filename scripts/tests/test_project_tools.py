from pathlib import Path
from contextlib import redirect_stdout
import io
import os
import runpy
import shutil
import tempfile
import unittest
import warnings
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[2]
RELEASE = runpy.run_path(str(ROOT / "scripts/prepare-release.py"))
DOCS = runpy.run_path(str(ROOT / "scripts/check-docs.py"))
VERSIONS = runpy.run_path(str(ROOT / "scripts/set-version.py"))


class ProjectToolsTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)

    def project(self):
        for name in RELEASE["ROOT_FILES"]:
            shutil.copyfile(ROOT / name, self.root / name)
        for name in ("scripts", "docs"):
            shutil.copytree(ROOT / name, self.root / name, ignore=shutil.ignore_patterns("__pycache__"))
        for name in ("common", "protocol", "paper", "paper-1.21"):
            (self.root / name).mkdir()
            shutil.copyfile(ROOT / name / "pom.xml", self.root / name / "pom.xml")
        shutil.copytree(ROOT / "paper/src/main/resources", self.root / "paper/src/main/resources")

    def test_sources_include_project_but_exclude_builds_and_local_data(self):
        self.project()
        for name in (".secrets/local.txt", ".tools/local.py", "paper/target/Build.java", "scripts/__pycache__/cache.py", "docs/private.log", ".env"):
            path = self.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text("local", encoding="utf-8")
        files = {p.relative_to(self.root).as_posix() for p in RELEASE["source_files"](self.root)}
        self.assertIn("README.md", files)
        self.assertIn("docs/index.html", files)
        self.assertIn("paper/src/main/resources/plugin.yml", files)
        self.assertFalse(any(name.startswith((".secrets/", ".tools/", "paper/target/")) or "__pycache__" in name or name.endswith(".log") for name in files))

    def test_source_archive_is_independent_of_file_timestamps(self):
        self.project()
        first, second = self.root / "first.zip", self.root / "second.zip"
        RELEASE["write_sources"](first, "v0.1.1-alpha", self.root)
        os.utime(self.root / "README.md", (1000000000, 1000000000))
        RELEASE["write_sources"](second, "v0.1.1-alpha", self.root)
        self.assertEqual(first.read_bytes(), second.read_bytes())

    def test_mismatching_plugin_metadata_is_rejected(self):
        path = self.root / "plugin.jar"
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("plugin.yml", "name: ItemLock\nversion: v0.1.1-alpha-other\napi-version: '1.21'\n")
        with self.assertRaisesRegex(ValueError, "Metadaten"):
            RELEASE["check_jar"](path, "v0.1.1-alpha", "1.21")

    def test_duplicate_jar_entries_are_rejected(self):
        path = self.root / "duplicate.jar"
        with warnings.catch_warnings():
            warnings.simplefilter("ignore", UserWarning)
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("plugin.yml", "one")
                archive.writestr("plugin.yml", "two")
        with self.assertRaisesRegex(ValueError, "doppelte"):
            RELEASE["check_jar"](path, "v0.1.1-alpha", "1.21")

    def test_outdated_or_missing_embedded_packetevents_is_rejected(self):
        expected = ET.parse(ROOT / "pom.xml").findtext(
            "m:properties/m:packetevents.version", namespaces={"m": "http://maven.apache.org/POM/4.0.0"})
        for component in ("api", "spigot", "netty-common"):
            for stale in ("2.13.0", None):
                with self.subTest(component=component, embedded=stale):
                    path = self.root / "outdated.jar"
                    with zipfile.ZipFile(path, "w") as archive:
                        archive.writestr("plugin.yml", "name: ItemLock\nversion: v0.1.1-alpha\napi-version: '1.21'\n")
                        for name in ("api", "spigot", "netty-common"):
                            value = stale if name == component else expected
                            if value is not None:
                                archive.writestr(f"META-INF/packetevents_{name}_version.txt", value)
                    with self.assertRaisesRegex(ValueError, f"PacketEvents-Version \\({component}\\)"):
                        RELEASE["check_jar"](path, "v0.1.1-alpha", "1.21")

    def test_broken_handbook_route_is_rejected(self):
        self.project()
        path = self.root / "docs/index.html"
        path.write_text(path.read_text(encoding="utf-8").replace('href="#/installation"', 'href="#/fehlt"', 1), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Handbuchroute fehlt"):
            DOCS["check"](self.root)

    def test_outdated_configuration_reference_is_rejected(self):
        self.project()
        path = self.root / "paper/src/main/resources/config/general.yml"
        path.write_text(path.read_text(encoding="utf-8").replace("1000", "2000"), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Standardkonfiguration"):
            DOCS["check"](self.root)

    def test_version_update_preserves_changelog_history(self):
        self.project()
        path = self.root / "docs/index.html"
        parser = DOCS["Handbook"]()
        parser.feed(path.read_text(encoding="utf-8"))
        current = runpy.run_path(str(ROOT / "scripts/check-version.py"))["version"]()
        new = "v9.8.7-rc.1"
        VERSIONS["update_version"](new, self.root)
        updated = path.read_text(encoding="utf-8")
        self.assertIn(f'<span class="ver">{new}</span>', updated)
        self.assertIn(f'<h2 data-anchor="{current.replace(".", "-")}">{current}</h2>', updated)
        self.assertIn(f"<version>{new}</version>", (self.root / "paper/pom.xml").read_text(encoding="utf-8"))

    def test_current_handbook_is_consistent(self):
        with redirect_stdout(io.StringIO()):
            DOCS["check"]()

    def test_damaged_unicode_is_rejected(self):
        self.project()
        path = self.root / "README.md"
        path.write_text(path.read_text(encoding="utf-8") + "\n\u00c3\u00bc\n", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "UTF-8"):
            DOCS["check"](self.root)

    def test_external_dependencies_are_rejected(self):
        self.project()
        path = self.root / "docs/index.html"
        path.write_text(path.read_text(encoding="utf-8").replace('</head>', '<script src="https://example.invalid/remote.js"></script></head>'), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "externe Ressourcen"):
            DOCS["check"](self.root)


if __name__ == "__main__":
    unittest.main()
