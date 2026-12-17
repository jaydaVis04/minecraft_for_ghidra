#!/usr/bin/env python3
"""Install the Overworld Workbench startup extension into the user's Ghidra profile."""
from __future__ import annotations

import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
EXTENSION = "OverworldWorkbench"
SCRIPTS = (
    "ApplyOverworldTheme.java", "OpenOverworldWorkbench.java", "OpenOverworldWelcome.java",
    "ToggleMinecraftListingSkin.java", "ToggleMinecraftWorkspaceSkin.java",
    "ToggleRedstoneGraphSkin.java", "ToggleEnchantingScriptManager.java",
)


def fail(message: str) -> None:
    raise SystemExit(f"Overworld Workbench setup: {message}")


def find_install(value: str) -> Path:
    path = Path(value).expanduser().resolve()
    if path.is_file():
        path = path.parent
    if (path / "Ghidra" / "application.properties").is_file():
        return path / "Ghidra"
    if (path / "application.properties").is_file():
        return path
    fail(f"cannot locate Ghidra/application.properties from {value!r}")


def settings_dir(ghidra: Path) -> Path:
    props = {}
    for line in (ghidra / "application.properties").read_text().splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, val = line.split("=", 1)
            props[key.strip()] = val.strip()
    name = props.get("application.name", "Ghidra").lower()
    version = props.get("application.version")
    release = props.get("application.release.name", "PUBLIC")
    if not version:
        fail("Ghidra's application.properties has no application.version")
    config = Path(os.environ.get("XDG_CONFIG_HOME", Path.home() / ".config")).expanduser()
    return config / name / f"{name}_{version}_{release}"


def compile_extension(ghidra: Path, output: Path) -> None:
    java_home = os.environ.get("JAVA_HOME")
    javac = Path(java_home) / "bin/javac" if java_home else Path(shutil.which("javac") or "")
    if not javac.is_file():
        fail("a JDK with javac is required to install the startup extension; set JAVA_HOME")
    jars = sorted((ghidra).rglob("*.jar"))
    if not jars:
        fail(f"no Ghidra libraries found beneath {ghidra}")
    output.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="overworld-compile-") as temp:
        classes = Path(temp) / "classes"
        classes.mkdir()
        classpath = os.pathsep.join(str(path) for path in jars)
        command = [str(javac), "-proc:none", "-encoding", "UTF-8", "-cp", classpath,
                   "-d", str(classes), str(ROOT / "extension/OverworldWorkbenchPlugin.java")]
        result = subprocess.run(command, capture_output=True, text=True)
        if result.returncode:
            fail("extension compilation failed:\n" + result.stderr.strip())
        output.mkdir(parents=True, exist_ok=True)
        jar = output / "OverworldWorkbench.jar"
        subprocess.run([str(Path(java_home) / "bin/jar") if java_home else "jar", "cf", str(jar),
                        "-C", str(classes), "."], check=True)


def configure_codebrowser(settings: Path, ghidra: Path) -> None:
    tools = settings / "tools"
    target = tools / "CodeBrowser.tool"
    tools.mkdir(parents=True, exist_ok=True)
    if not target.exists():
        candidates = list(ghidra.rglob("Public_Release.jar"))
        if not candidates:
            fail("cannot find Ghidra's Public_Release.jar to create a default CodeBrowser profile")
        with zipfile.ZipFile(candidates[0]) as archive:
            resource = next((n for n in archive.namelist() if n.endswith("defaultTools/CodeBrowser.tool")), None)
            if resource is None:
                fail("Ghidra's default CodeBrowser.tool is missing")
            target.write_bytes(archive.read(resource))
    data = target.read_text(encoding="utf-8")
    if 'NAME="OverworldWorkbench"' not in data:
        anchor = "<ROOT_NODE"
        if anchor not in data:
            fail(f"cannot safely add the startup plugin to {target}; expected a ROOT_NODE")
        data = data.replace(anchor, '<PACKAGE NAME="OverworldWorkbench" />\n        ' + anchor, 1)
        target.write_text(data, encoding="utf-8")


def install(ghidra_path: str) -> None:
    ghidra = find_install(ghidra_path)
    settings = settings_dir(ghidra)
    extension_root = settings / "Extensions" / EXTENSION
    lib = extension_root / "lib"
    scripts_dir = extension_root / "ghidra_scripts"
    assets_dir = extension_root / "assets"
    themes_dir = settings / "themes"
    for directory in (lib, scripts_dir, assets_dir, themes_dir):
        directory.mkdir(parents=True, exist_ok=True)

    compile_extension(ghidra, lib)
    for name in SCRIPTS:
        shutil.copy2(ROOT / "ghidra_scripts" / name, scripts_dir / name)
    shutil.copytree(ROOT / "assets", assets_dir, dirs_exist_ok=True)
    # Ghidra loads zipped themes by content; using the .theme suffix makes it discoverable.
    shutil.copy2(ROOT / "dist/OverworldWorkbench.theme.zip", themes_dir / "OverworldWorkbench.theme")
    (extension_root / "extension.properties").write_text(
        "name=Overworld Workbench\n"
        "description=Automatic Minecraft inspired Ghidra theme and workspace skins.\n"
        "author=Overworld Workbench contributors\n"
        "createdOn=2026-12-16\n"
        "version=1.0\n", encoding="utf-8")
    configure_codebrowser(settings, ghidra)
    print(f"Installed Overworld Workbench startup extension in {extension_root}")
    print(f"Configured persistent CodeBrowser plugin in {settings / 'tools/CodeBrowser.tool'}")
    print("The theme and available panel skins will apply automatically when Ghidra starts.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        fail("usage: install_linux.py /path/to/ghidra-install-or-ghidraRun")
    install(sys.argv[1])
