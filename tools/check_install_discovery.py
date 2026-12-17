#!/usr/bin/env python3
"""Check launcher discovery with isolated Linux installation layouts."""
from pathlib import Path
import tempfile
import unittest

from install_linux import find_install, configure_frontend, install_theme, ROOT
import zipfile
import xml.etree.ElementTree as ET


class InstallDiscoveryChecks(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="overworld discovery ")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()

    def installation(self, relative):
        root = self.root / relative
        (root / "Ghidra").mkdir(parents=True)
        (root / "Ghidra/application.properties").write_text("application.name=Ghidra\n")
        (root / "ghidraRun").write_text("#!/bin/sh\n")
        return root

    def test_theme_install_repairs_zip_named_theme_and_installs_icons(self):
        profile = self.root / "profile"
        target = profile / "themes/OverworldWorkbench.theme"
        target.parent.mkdir(parents=True)
        archive_path = ROOT / "dist/OverworldWorkbench.theme.zip"
        target.write_bytes(archive_path.read_bytes())
        installed = install_theme(profile)
        self.assertEqual(installed, target)
        self.assertFalse(zipfile.is_zipfile(target))
        with zipfile.ZipFile(archive_path) as archive:
            self.assertEqual(target.read_bytes(), archive.read(
                "OverworldWorkbench.theme/OverworldWorkbench.theme"))
            for entry in archive.namelist():
                if "/images/" in entry:
                    self.assertEqual((profile / "images" / Path(entry).name).read_bytes(),
                                     archive.read(entry))
        before = target.read_bytes()
        install_theme(profile)
        self.assertEqual(target.read_bytes(), before)

    def wrapper(self, text):
        path = self.root / "usr/bin/ghidraRun"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
        return path

    def test_direct_paths_and_symlink(self):
        root = self.installation("opt/ghidra")
        for path in (root, root / "Ghidra", root / "ghidraRun"):
            self.assertEqual(find_install(str(path), search_roots=[]), root / "Ghidra")
        link = self.root / "launcher"
        link.symlink_to(root / "ghidraRun")
        self.assertEqual(find_install(str(link), search_roots=[]), root / "Ghidra")

    def test_wrapper_with_quoted_variables_and_nested_launcher(self):
        root = self.installation("custom path/ghidra")
        intermediate = self.root / "launch-helper"
        intermediate.write_text(f'#!/bin/sh\nexec "{root}/ghidraRun" "$@"\n')
        wrapper = self.wrapper(f'#!/bin/sh\nexport APP_DIR="{self.root}"\n'
                               'exec "${APP_DIR}/launch-helper" "$@"\n')
        self.assertEqual(find_install(str(wrapper), search_roots=[]), root / "Ghidra")

    def test_packaged_share_layout(self):
        root = self.installation("usr/share/ghidra")
        wrapper = self.wrapper("#!/bin/sh\n# launcher resolves its root dynamically\n")
        self.assertEqual(find_install(str(wrapper), search_roots=[self.root / "usr/share"]),
                         root / "Ghidra")

    def test_wrapper_calls_support_launcher(self):
        root = self.installation("custom/ghidra")
        support = root / "support/launch.sh"
        support.parent.mkdir()
        support.write_text("#!/bin/sh\n")
        wrapper = self.wrapper(f'#!/bin/sh\nexec "{support}" fg Ghidra\n')
        self.assertEqual(find_install(str(wrapper), search_roots=[]), root / "Ghidra")

    def test_versioned_opt_layout(self):
        root = self.installation("opt/ghidra/ghidra_12.2_PUBLIC")
        wrapper = self.wrapper("#!/bin/sh\n")
        self.assertEqual(find_install(str(wrapper), search_roots=[self.root / "opt"]),
                         root / "Ghidra")

    def test_ambiguous_installs_require_explicit_path(self):
        self.installation("opt/ghidra_one")
        self.installation("opt/ghidra_two")
        wrapper = self.wrapper("#!/bin/sh\n")
        with self.assertRaisesRegex(SystemExit, "multiple Ghidra installations"):
            find_install(str(wrapper), search_roots=[self.root / "opt"])

    def test_cycles_and_shell_commands_are_not_executed(self):
        marker = self.root / "must-not-exist"
        wrapper = self.wrapper(f'#!/bin/sh\ntouch "{marker}"\n'
                               f'APP="$(touch {marker})"\n')
        with wrapper.open("a") as stream:
            stream.write(f'exec "{wrapper}"\n')
        with self.assertRaisesRegex(SystemExit, "--ghidra"):
            find_install(str(wrapper), search_roots=[])
        self.assertFalse(marker.exists())

    def test_existing_project_window_enables_extension_and_preserves_settings(self):
        profile = self.root / "profile"
        profile.mkdir()
        target = profile / "FrontEndTool.xml"
        original = b'<ROOT VERSION="1"><TOOL_CONFIG><TOOL TOOL_NAME="FrontEnd"><PACKAGE NAME="Ghidra Core"/><OPTIONS keep="yes"/></TOOL></TOOL_CONFIG></ROOT>'
        target.write_bytes(original)
        configure_frontend(profile)
        configure_frontend(profile)
        root = ET.parse(target).getroot()
        self.assertEqual(len(root.findall('.//PACKAGE[@NAME="OverworldWorkbench"]')), 1)
        self.assertEqual(root.find(".//OPTIONS").get("keep"), "yes")
        self.assertEqual((profile / "FrontEndTool.xml.before-overworld").read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
