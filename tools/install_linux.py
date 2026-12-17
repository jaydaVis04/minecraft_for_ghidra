#!/usr/bin/env python3
"""Install the Overworld Workbench startup extension into the user's Ghidra profile."""
from __future__ import annotations

import os
import re
import shlex
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile
import xml.etree.ElementTree as ET
from functools import lru_cache

ROOT = Path(__file__).resolve().parents[1]
EXTENSION = "OverworldWorkbench"
SCRIPTS = (
    "ApplyOverworldTheme.java", "OpenOverworldWorkbench.java", "OpenOverworldWelcome.java",
    "ToggleMinecraftListingSkin.java", "ToggleMinecraftWorkspaceSkin.java",
    "ToggleRedstoneGraphSkin.java", "ToggleEnchantingScriptManager.java",
)

# Keep the small profile helper with the installer so a checkout cannot omit it.
PROFILE_HELPER_SOURCE = r'''import java.nio.file.Path;
import generic.theme.GTheme;
import generic.theme.ThemePreferences;
import ghidra.GhidraApplicationLayout;
import ghidra.framework.Application;
import ghidra.framework.ApplicationConfiguration;
import ghidra.framework.preferences.Preferences;
import ghidra.framework.plugintool.Plugin;
import ghidra.framework.plugintool.util.PluginPackage;
import ghidra.util.classfinder.ClassSearcher;
import ghidra.util.task.TaskMonitor;

public class OverworldProfileSetup {
    public static void main(String[] args) throws Exception {
        GhidraApplicationLayout layout = new GhidraApplicationLayout(Path.of(args[0]).toFile());
        if ("profile".equals(args[1])) {
            System.out.println("OVERWORLD_PROFILE=" + layout.getUserSettingsDir().getAbsolutePath());
            return;
        }
        Application.initializeApplication(layout, new ApplicationConfiguration());
        Path themeFile = Application.getUserSettingsDirectory().toPath()
            .resolve("themes/OverworldWorkbench.theme");
        GTheme theme = GTheme.loadTheme(themeFile.toFile());
        if (!"Overworld Workbench".equals(theme.getName()) || theme.getIconIds().size() != 22) {
            throw new IllegalStateException("Installed theme is incomplete: " + themeFile);
        }
        if ("verify".equals(args[1])) {
            GTheme saved = new ThemePreferences().load();
            if (!theme.getThemeLocater().equals(saved.getThemeLocater())) {
                throw new IllegalStateException("Saved default does not point to the installed theme");
            }
            if (!layout.getModules().containsKey("OverworldWorkbench")) {
                throw new IllegalStateException("Startup extension is missing from Ghidra's module layout");
            }
            ClassSearcher.search(TaskMonitor.DUMMY);
            boolean pluginFound = ClassSearcher.getClasses(Plugin.class).stream()
                .anyMatch(plugin -> plugin.getName().equals("OverworldWorkbenchPlugin"));
            boolean packageFound = ClassSearcher.getClasses(PluginPackage.class).stream()
                .anyMatch(pkg -> pkg.getName().equals("OverworldWorkbenchPluginPackage"));
            if (!pluginFound || !packageFound) {
                throw new IllegalStateException("Ghidra cannot discover the installed startup plugin/package");
            }
            System.out.println("OVERWORLD_VERIFIED=Saved theme and extension survive a fresh Java process");
            return;
        }
        Preferences.setProperty("Theme", theme.getThemeLocater());
        if (!Preferences.store()) throw new IllegalStateException("Could not save Ghidra preferences");
        System.out.println("OVERWORLD_DEFAULT=" + themeFile);
    }
}
'''


def fail(message: str) -> None:
    raise SystemExit(f"Overworld Workbench setup: {message}")


def installation_at(path: Path) -> Path | None:
    """Accept an install root, its Ghidra directory, or its real launcher."""
    directory = path.parent if path.is_file() else path
    candidates = [directory / "Ghidra", directory]
    if directory.name in ("support", "bin"):
        candidates.append(directory.parent / "Ghidra")
    for candidate in candidates:
        if (candidate / "application.properties").is_file():
            return candidate.resolve()
    return None


def wrapper_paths(path: Path) -> list[Path]:
    """Read literal paths and simple variable assignments; never execute a wrapper."""
    try:
        with path.open("rb") as stream:
            source = stream.read(65536).decode("utf-8")
    except (OSError, UnicodeError):
        return []
    variables: dict[str, str] = {}
    paths = []
    variable = re.compile(r"\$\{([A-Za-z_][A-Za-z_0-9]*)\}|\$([A-Za-z_][A-Za-z_0-9]*)")
    for line in source.splitlines():
        try:
            tokens = shlex.split(line, comments=True)
        except ValueError:
            continue
        for token in tokens:
            token = variable.sub(lambda match: variables.get(
                match[1] or match[2], match[0]), token)
            assignment = re.fullmatch(r"([A-Za-z_][A-Za-z_0-9]*)=(.*)", token)
            if assignment:
                key, token = assignment.groups()
                if "$" not in token and "`" not in token:
                    variables[key] = token
            if token.startswith("/") and "$" not in token and "`" not in token:
                paths.append(Path(token))
    return paths


def find_install(value: str, *, search_roots: list[Path] | None = None) -> Path:
    path = Path(value).expanduser().resolve()
    direct = installation_at(path)
    if direct:
        return direct

    # Packaged /usr/bin/ghidraRun is often a shell wrapper, not a symlink.
    # Follow only existing literal references, bounded to avoid wrapper cycles.
    pending = [path]
    seen: set[Path] = set()
    matches: set[Path] = set()
    while pending and len(seen) < 32:
        current = pending.pop(0).resolve()
        if current in seen:
            continue
        seen.add(current)
        found = installation_at(current)
        if found:
            matches.add(found)
        elif current.is_file():
            pending.extend(wrapper_paths(current))

    if not matches and path.is_file():
        if search_roots is None:
            prefix = path.parent.parent
            search_roots = [prefix / "share", prefix / "lib", prefix / "lib64",
                            Path("/usr/share"), Path("/usr/lib"), Path("/usr/lib64"),
                            Path("/usr/local/share"), Path("/usr/local/lib"), Path("/opt")]
        for root in search_roots:
            # Bounded layout search, including versioned extracted distributions.
            for pattern in ("ghidra*", "Ghidra*", "ghidra*/ghidra*", "ghidra*/libexec"):
                for candidate in root.glob(pattern):
                    found = installation_at(candidate)
                    if found:
                        matches.add(found)

    if len(matches) == 1:
        return matches.pop()
    if len(matches) > 1:
        choices = "\n  ".join(str(item.parent) for item in sorted(matches))
        fail("multiple Ghidra installations found; select one with "
             f"./main.sh --ghidra /path/to/installation:\n  {choices}")
    fail(f"cannot locate Ghidra/application.properties from {value!r}. "
         "Use ./main.sh --ghidra /path/to/installation (the folder containing "
         "ghidraRun and Ghidra/), or set GHIDRA_INSTALL_DIR to that folder.")


def settings_dir(ghidra: Path) -> Path:
    output = profile_command(ghidra, "profile")
    for line in output.splitlines():
        if line.startswith("OVERWORLD_PROFILE="):
            return Path(line.split("=", 1)[1])
    fail("Ghidra did not report its user settings directory:\n" + output)


@lru_cache(maxsize=None)
def jdk_home(ghidra: Path) -> Path:
    bootstrap_java = shutil.which("java")
    if not bootstrap_java and os.environ.get("JAVA_HOME"):
        bootstrap_java = str(Path(os.environ["JAVA_HOME"]) / "bin/java")
    launch_support = ghidra.parent / "support/LaunchSupport.jar"
    if bootstrap_java and launch_support.is_file():
        # Use Ghidra's saved JDK and compatibility checks, just like ghidraRun.
        # Omit -save/-ask: detection does not edit settings or prompt for input.
        result = subprocess.run([bootstrap_java, "-cp", str(launch_support), "LaunchSupport",
                                 str(ghidra.parent), "-jdk_home"],
                                capture_output=True, text=True, timeout=30)
        if result.returncode == 0:
            selected = Path(result.stdout.strip())
            if (selected / "bin/java").is_file() and (selected / "bin/javac").is_file():
                return selected
    # Honor the same explicit JDK override as the native launcher.
    launch_properties = ghidra.parent / "support/launch.properties"
    if launch_properties.is_file():
        for line in launch_properties.read_text().splitlines():
            if line.startswith("JAVA_HOME_OVERRIDE="):
                override = line.split("=", 1)[1].strip()
                candidate = Path(override)
                if override and (candidate / "bin/javac").is_file():
                    return candidate
    java_home = os.environ.get("JAVA_HOME")
    candidate = Path(java_home) if java_home else None
    if candidate is not None and (candidate / "bin/javac").is_file():
        return candidate
    found = shutil.which("javac")
    if found:
        return Path(found).resolve().parent.parent
    fail("a supported JDK is required; set JAVA_HOME to the JDK used by Ghidra")


def jdk_tool(ghidra: Path, name: str) -> str:
    candidate = jdk_home(ghidra) / "bin" / name
    if candidate.is_file():
        return str(candidate)
    fail(f"a JDK with {name} is required; set JAVA_HOME to Ghidra's JDK")


def profile_command(ghidra: Path, mode: str) -> str:
    jars = sorted(ghidra.rglob("*.jar"))
    if mode == "verify":
        jars += sorted((settings_dir(ghidra) / "Extensions" / EXTENSION / "lib").glob("*.jar"))
    vmargs = []
    launch_properties = ghidra.parent / "support/launch.properties"
    if launch_properties.is_file():
        for line in launch_properties.read_text().splitlines():
            if line.startswith(("VMARGS=", "VMARGS_LINUX=")):
                for argument in shlex.split(line.split("=", 1)[1]):
                    if argument.startswith(("-Dapplication.settingsdir=", "-Duser.home=")):
                        vmargs.append(argument)
    with tempfile.TemporaryDirectory(prefix="overworld-profile-helper-") as temporary:
        classes = Path(temporary)
        helper = classes / "OverworldProfileSetup.java"
        helper.write_text(PROFILE_HELPER_SOURCE, encoding="utf-8")
        classpath = os.pathsep.join(map(str, jars))
        compiled = subprocess.run([jdk_tool(ghidra, "javac"), "-proc:none", "-encoding", "UTF-8",
                                   "-cp", classpath, "-d", str(classes),
                                   str(helper)],
                                  capture_output=True, text=True, timeout=90)
        if compiled.returncode:
            fail("Ghidra profile helper compilation failed:\n" + compiled.stdout + compiled.stderr)
        result = subprocess.run([jdk_tool(ghidra, "java"), *vmargs, "-Djava.awt.headless=true",
                                 "-cp", os.pathsep.join([str(classes), classpath]),
                                 "OverworldProfileSetup", str(ghidra.parent), mode],
                                capture_output=True, text=True, timeout=90)
    if result.returncode:
        fail("Ghidra profile setup failed:\n" + result.stdout + result.stderr)
    return result.stdout


def compile_extension(ghidra: Path, output: Path) -> None:
    javac = jdk_tool(ghidra, "javac")
    jars = sorted((ghidra).rglob("*.jar"))
    if not jars:
        fail(f"no Ghidra libraries found beneath {ghidra}")
    output.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="overworld-compile-") as temp:
        classes = Path(temp) / "classes"
        classes.mkdir()
        classpath = os.pathsep.join(str(path) for path in jars)
        command = [str(javac), "-proc:none", "-encoding", "UTF-8", "-cp", classpath,
                   "-d", str(classes), *map(str, sorted((ROOT / "extension").glob("*.java")))]
        result = subprocess.run(command, capture_output=True, text=True)
        if result.returncode:
            fail("extension compilation failed:\n" + result.stderr.strip())
        output.mkdir(parents=True, exist_ok=True)
        jar = output / "OverworldWorkbench.jar"
        subprocess.run([jdk_tool(ghidra, "jar"), "cf", str(jar),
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
    print(f"Found Ghidra installation: {ghidra.parent}", flush=True)
    settings = settings_dir(ghidra)
    print(f"Ghidra user profile: {settings}", flush=True)
    extension_root = settings / "Extensions" / EXTENSION
    lib = extension_root / "lib"
    scripts_dir = extension_root / "ghidra_scripts"
    assets_dir = extension_root / "assets"
    themes_dir = settings / "themes"
    for directory in (lib, scripts_dir, assets_dir, themes_dir):
        directory.mkdir(parents=True, exist_ok=True)

    compile_extension(ghidra, lib)
    (extension_root / "Module.manifest").write_text("MODULE NAME: OverworldWorkbench\n", encoding="utf-8")
    for name in SCRIPTS:
        shutil.copy2(ROOT / "ghidra_scripts" / name, scripts_dir / name)
    shutil.copytree(ROOT / "assets", assets_dir, dirs_exist_ok=True)
    install_theme(settings)
    version = next(line.split("=", 1)[1].strip() for line in
                   (ghidra / "application.properties").read_text().splitlines()
                   if line.startswith("application.version="))
    (extension_root / "extension.properties").write_text(
        "name=OverworldWorkbench\n"
        "description=Automatic Minecraft inspired Ghidra theme and workspace skins.\n"
        "author=Overworld Workbench contributors\n"
        "createdOn=2026-12-16\n"
        f"version={version}\n", encoding="utf-8")
    configure_codebrowser(settings, ghidra)
    configure_frontend(settings)
    profile_command(ghidra, "activate")
    profile_command(ghidra, "verify")
    print(f"Installed Overworld Workbench startup extension in {extension_root}")
    print(f"Configured persistent CodeBrowser plugin in {settings / 'tools/CodeBrowser.tool'}")
    print("Saved Overworld Workbench as the default theme. You can now launch ghidraRun directly.")


def install_theme(settings: Path, archive_path: Path | None = None) -> Path:
    """Install plain theme text and icons in the layout used by Ghidra's importer."""
    archive_path = archive_path or ROOT / "dist/OverworldWorkbench.theme.zip"
    prefix = "OverworldWorkbench.theme/"
    with zipfile.ZipFile(archive_path) as archive:
        theme_data = archive.read(prefix + "OverworldWorkbench.theme")
        # Validate before replacing a theme installed by an earlier setup version.
        if not theme_data.decode("utf-8").startswith("name = Overworld Workbench\n"):
            fail(f"invalid theme text in {archive_path}")
        icons = []
        for entry in archive.infolist():
            if entry.filename.startswith(prefix + "images/") and not entry.is_dir():
                filename = entry.filename[len(prefix + "images/"):]
                if Path(filename).name != filename or not filename.endswith(".png"):
                    fail(f"invalid theme icon path: {entry.filename}")
                icons.append((filename, archive.read(entry)))

    images = settings / "images"
    images.mkdir(parents=True, exist_ok=True)
    for filename, data in icons:
        (images / filename).write_bytes(data)
    target = settings / "themes/OverworldWorkbench.theme"
    target.parent.mkdir(parents=True, exist_ok=True)
    temporary = target.with_suffix(".theme.overworld-tmp")
    temporary.write_bytes(theme_data)
    temporary.replace(target)
    print(f"Installed theme text and {len(icons)} icons: {target}", flush=True)
    return target


def configure_frontend(settings: Path) -> None:
    """Existing Project Window profiles need the new package explicitly enabled."""
    target = settings / "FrontEndTool.xml"
    if not target.is_file():
        return  # A new profile discovers released ApplicationLevelPlugins automatically.
    original = target.read_bytes()
    try:
        root = ET.fromstring(original)
    except ET.ParseError as error:
        fail(f"cannot read {target}: {error}")
    tool = root if root.tag == "TOOL" else root.find(".//TOOL")
    if tool is None:
        fail(f"cannot find TOOL configuration in {target}")
    if any(package.get("NAME") == EXTENSION for package in tool.findall("PACKAGE")):
        return
    ET.SubElement(tool, "PACKAGE", {"NAME": EXTENSION})
    backup = target.with_name("FrontEndTool.xml.before-overworld")
    if not backup.exists():
        backup.write_bytes(original)
    temporary = target.with_suffix(".xml.overworld-tmp")
    ET.ElementTree(root).write(temporary, encoding="UTF-8", xml_declaration=True)
    temporary.replace(target)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        fail("usage: install_linux.py /path/to/ghidra-install-or-ghidraRun")
    install(sys.argv[1])
