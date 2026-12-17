# Overworld Workbench

A Minecraft-inspired dark theme for Ghidra: creeper icons, moss and stone surfaces, diamond and gold syntax accents, and **Monocraft pixel lettering throughout the interface, Listing, and Decompiler**.

![Palette, font, and icon preview](previews/theme-preview.png)

The image above is a generated asset and typography proof, not a screenshot of a running Ghidra instance.

## Start on Linux (default)

Extract [the complete bundle](dist/OverworldWorkbench-bundle.zip), open a terminal in its `OverworldWorkbench` folder, and run:

```sh
sh main.sh
```

On first launch, this installs the bundled **Monocraft Minecraft-style font**, adds the startup extension and theme to your Ghidra user profile, and opens Ghidra. The Overworld Workbench theme is selected automatically. The actual Project Window—with File, Edit, Project, Tools, and Active Project—gets the Minecraft landscape behind its existing controls. CodeBrowser applies Minecraft frames to its Listing, Decompiler, and other available panels. The extension also detects Function Graph and Script Manager when you open them and applies their redstone and enchanting skins. It compiles against your Ghidra installation, so a JDK with `javac` must be available through `JAVA_HOME` or `PATH`.

If Ghidra is not on PATH, supply its extracted installation folder:

```sh
sh main.sh --ghidra "/opt/ghidra"
```

Run setup once with all Ghidra windows closed, pointing to the installation you normally use. Setup asks that Ghidra release for its user profile, saves Overworld Workbench as the default theme, and installs the startup plugin there. After setup, launch **`./ghidraRun` directly from your Ghidra directory**; you do not need `main.sh` on later launches. Setup prints the detected installation and profile so you can confirm they match. Each Ghidra release has a separate profile, so rerun setup when installing a new release.

Setup uses Ghidra's LaunchSupport to select its supported JDK, compiles the profile helper, and runs the compiled class. This avoids errors treating `OverworldProfileSetup.java` as a Java class name when the terminal's default Java differs from Ghidra's saved JDK.

The profile helper is embedded in `tools/install_linux.py` and generated in a temporary directory during setup. No separate `OverworldProfileSetup.java` file needs to be copied or committed.

Launcher discovery supports symlinks and packaged wrappers such as `/usr/bin/ghidraRun`. It reads literal paths in wrappers and checks common Linux installation locations under `/usr/share`, `/usr/lib`, `/usr/local`, and `/opt`. Setup prints the detected installation. If several installations match, use `--ghidra` to select the intended folder.

You may also pass the full path to `ghidraRun` or set `GHIDRA_INSTALL_DIR`. Paths with spaces are supported. The case-sensitive command is **`ghidraRun`**. Ghidra and the JDK required by your Ghidra release must already be installed; the launcher uses Ghidra's own Java selection. See [Ghidra's official setup instructions](https://github.com/NationalSecurityAgency/ghidra#install).

Run this in a graphical Linux desktop terminal. For Wayland desktops, ensure the display support required by your Ghidra/JDK is available; a display environment variable alone does not prove Java can connect. To install the setup without launching Ghidra:

```sh
sh linux/setup.sh --ghidra "/opt/ghidra"
```

The helper requires your distribution's `fontconfig` package (`fc-cache`) and a JDK, uses no downloads or `sudo`, and installs the font and license in `${XDG_DATA_HOME:-$HOME/.local/share}/fonts/overworld-workbench`. It follows [Fontconfig's user font configuration](https://www.freedesktop.org/software/fontconfig/fontconfig-user.html). Close any existing Ghidra instance and restart it after first setup. Check font discovery with `fc-match Monocraft`.

The installer copies the scripts and art into Ghidra's user extension directory, so the bundle can be moved or removed after setup. Opening the ZIP in a file manager only previews its contents.

If an older setup reports **Could not load theme from file**, close Ghidra and rerun the updated `./main.sh`. Setup replaces the incorrectly renamed ZIP with a plain text `themes/OverworldWorkbench.theme` and installs its icons under the profile's `images/` directory. Reimporting the theme is unnecessary.

## Manual installation (all platforms)

1. Download or extract [the complete bundle](dist/OverworldWorkbench-bundle.zip). Keep its folder structure intact.
2. Install [Monocraft.ttf](assets/fonts/Monocraft.ttf). On macOS, open it in Font Book and choose **Install**. On Windows, open it and choose **Install**. On Linux, install it through your font manager or copy it to your user's font directory and refresh the font cache.
3. **Restart Ghidra after installing the font.** This allows Java to discover Monocraft.
4. In Ghidra, select **Edit → Theme → Import…** and choose [OverworldWorkbench.theme.zip](dist/OverworldWorkbench.theme.zip). Select **Overworld Workbench** if prompted.

The font is included in the full bundle, alongside its OFL license. Ghidra's theme archive contains only the theme and its icons; importing that smaller archive does not install a font. If the interface still uses a plain font, check that Monocraft is installed, restart Ghidra, and inspect `font.listing.base` and `font.decompiler` in **Edit → Theme → Configure**. Both should read `Monocraft-PLAIN-16`.

[Monocraft 4.2.1](https://github.com/IdreesInc/Monocraft/releases/tag/v4.2.1) is an independently drawn, monospaced version of Minecraft's pixel lettering by Idrees Hassan. It gives code and hex values aligned columns. This theme does not enable programming ligatures. The UI starts at 14 pt and code at 16 pt; increase either in the Theme Editor to suit your display.

## Minecraft Listing skin

![Minecraft Listing frame preview](previews/listing-skin-preview.png)

This preview uses the **actual frame painter** with illustrative assembly, not a live Ghidra screenshot. The optional skin adds a grass-and-dirt top edge, stone sides, a creeper badge, a diamond pickaxe, and Monocraft lettering directly around the primary Listing panel.

1. Import and select **Overworld Workbench** as described above.
2. In CodeBrowser's **Script Manager**, add the extracted bundle's `ghidra_scripts` directory.
3. Run **`ToggleMinecraftListingSkin.java`** from the **Overworld** category.
4. Run it again to restore the original Listing border.

The script uses Ghidra's public `CodeViewerService.getListingPanel()` API and Swing's border insets. It reserves 62 logical pixels above the Listing, 8 on each side, and 10 below, in addition to the original border. The code renderer, address columns, selection, markers, scrolling, keyboard navigation, and program data remain Ghidra's own. The creeper and pickaxe are decorative, not buttons.

The skin lasts for the current tool session and affects the **primary Listing only**, not detached snapshots or the Decompiler. Run it again after reopening Ghidra. Remove it before switching themes; its colors are captured when enabled. Keep `assets` alongside `ghidra_scripts`. This skin requires the script as well as the theme ZIP; a theme file alone cannot draw this frame.

Compilation against Ghidra 12.1.4 and headless rendering/lifecycle checks passed, including narrow layouts and 1x/1.5x/2x scaling. Full interaction testing in a native Linux Ghidra desktop is still pending.

## Automatic startup and manual controls

Linux startup selects the theme and applies available skins automatically. To use the one-command setup manually on another platform, add the bundle's `ghidra_scripts` directory to Script Manager and run **`ApplyOverworldTheme.java`** from the **Overworld** category. It adds grass-and-stone headers to the Listing, Decompiler, Byte Viewer, Console, and available navigation/data panels, then skins an already-open Function Graph and Script Manager. Run **`ToggleMinecraftWorkspaceSkin.java`** to remove or restore shared headers; individual toggle scripts control specialized panels.

The shared headers reserve 62 pixels above and 8 pixels at the sides of each panel so the code, bytes, and navigation controls remain readable. Startup applies them when CodeBrowser opens; tool windows opened later can use the manual workspace command.

## Redstone Function Graph

![Redstone graph skin preview](previews/redstone-graph-preview.png)

Re-import `dist/OverworldWorkbench.theme.zip`, select **Overworld Workbench**, open **Window → Function Graph**, then run **`ToggleRedstoneGraphSkin.java`** from Script Manager's **Overworld** category. Run it again to restore the original canvas, renderers, frame and node icons. If the older skin is already enabled, run the updated script once to remove it, then again to enable this version.

The **canvas inside Function Graph** becomes a redstone circuit: dark stone floor tiles, thick dust tracks with square grains, and stepped direction markers. Each code block sits in a stone casing with input/output contacts and a device deck underneath. Ordinary blocks get a wide quartz repeater deck with two upright torch posts; entry blocks get a torch and return blocks a lamp. Selected/focused devices light up; the entry torch is always lit. Code remains on its original solid background, with its native dimensions and controls. The casing is decorative; click the original block area to interact.

Fall-through, conditional, and unconditional edges use distinct red, rose, and copper wire colors. Selected and hovered/focused paths gain brighter dust cores. **The powered appearance indicates UI selection/focus, not program execution.** The dust follows Ghidra's existing routes, including loop edges; it does not reroute the graph. Native rendering still controls arrow placement, highlighting, code, navigation, and grouping. The theme's repeater, lever and comparator toolbar icons retain their original actions.

The skin follows function changes, layout renderer replacement and grouping while the primary graph is visible. It is session-only; rerun after restarting the tool. It does not skin detached graph snapshots or the miniature satellite view. Its assets and colors are loaded when enabled, so toggle it off before switching themes. The preview uses the actual dust, device-base and floor painters with illustrative graph data; it is not a live Ghidra screenshot. Third-party vertex renderers are not replaced. Very tight custom layouts may need more spacing for the decorative casing (8 pixels above/on each side, 28 below).

## Enchanting-table Script Manager

![Enchanting Script Manager preview](previews/enchanting-script-manager-preview.png)

With the updated theme selected, run **`ToggleEnchantingScriptManager.java`** from Script Manager. It adds an open-book enchanting-table emblem, obsidian sides, diamond corner inlays, and original decorative glyphs. The theme gives Script Manager an enchanting-table icon, script directories a bookshelf icon, and API help a book icon.

Filtering, categories, script descriptions, shortcuts, and Run retain their native controls and meanings. The frame reserves space around the existing panel and does not intercept clicks or change script contents. Run the script again to remove it. It lasts for the current tool session; disable it before switching themes. The preview contains illustrative script rows inside the actual frame painter.

Both new scripts compile against Ghidra 12.1.4. Headless checks exercise their rendering and restoration, including frame isolation at three widths and 100%/150%/200% scales. Live function switching, grouping, docking, and Script Manager interaction still need a graphical Ghidra session for full verification.

## Project Window background

The startup extension paints the original dusk landscape directly behind the native Project Window content. Active Project, the project tree, tool buttons, menus, and their existing actions remain in place. The landscape scales with the window using crisp pixel scaling and a dark tint for readability. New project panels acquire the background as they are added. Startup and `ApplyOverworldTheme.java` no longer open separate welcome or scenery tabs.

To upgrade, close Ghidra and run `./main.sh` again. Setup rebuilds the extension and enables it in an existing `FrontEndTool.xml`, keeping a backup named `FrontEndTool.xml.before-overworld`. Disabling the extension restores the native component backgrounds. The older `OpenOverworldWelcome.java` and `OpenOverworldWorkbench.java` scripts remain optional manual panels.

## Optional Overworld background panel

The bundle includes an original dusk landscape and a companion Ghidra script that opens it in a separate, dockable **Overworld Workbench** panel. Code and data panes keep solid backgrounds.

1. Open a CodeBrowser tool and its **Script Manager**.
2. Add the bundle's `ghidra_scripts` folder to Script Directories.
3. Run `OpenOverworldWorkbench.java` from the **Overworld** category.
4. Dock or close the panel as you would any other provider. Running the script again brings the existing panel forward.

The script registers the bundled font for its panel in the current Java session. Installing the font as described above is still the persistent setup for the theme. It does not modify program data, replace the application wallpaper, or require a compiled extension. Closing the panel removes it; it is not automatically reopened on launch.

The companion script is plain Java and uses paths relative to the extracted bundle, including on Linux. It does not depend on Homebrew or macOS paths. See the verification section below for tested environments.

## What is included

| File or folder | Purpose |
| --- | --- |
| `main.sh` | Default Linux font, extension, theme setup, and Ghidra launcher |
| `linux/setup.sh` | Linux per-user font/theme/startup extension setup; optional `--launch` and `--ghidra` arguments |
| `extension/` and `tools/install_linux.py` | Startup plugin source and per-user Linux installer |
| `dist/OverworldWorkbench.theme.zip` | Importable theme archive with 22 icon assignments |
| `dist/OverworldWorkbench-bundle.zip` | Theme archive, font/license, artwork, companion script, and documentation |
| `theme/OverworldWorkbench.theme` | Generated theme source; use the ZIP for a fresh install so icons are included |
| `theme/palette.json` | Shared palette; changing a token updates its semantic assignments |
| `theme/semantic-map.json` | Generated mapping from Ghidra color IDs to palette roles |
| `assets/icons/source/` | Original RGBA pixel grids; reproducible from `tools/build.py` |
| `assets/icons/export/` | Creeper, grass, ore, pickaxe, compass, chest, book, graph, and other PNG icons |
| `assets/backgrounds/` | Original dusk landscape and a seamless dark-stone tile |
| `ghidra_scripts/` | One-command setup, shared workspace headers, Listing, redstone graph, enchanting Script Manager, and artwork/welcome scripts |
| `validation/report.json` | Static checks, contrast measurements, and hashes |

The theme maps 228 properties across application chrome, the Listing, Decompiler, Byte Viewer, Function Graph, trees/tables, markers, console, and terminal. Red remains an error/write cue in code, gold marks constants and warnings, cyan supports navigation and references, and green marks active elements and keywords. Function Graph uses a dedicated redstone palette for flow edges.

## Compatibility and verification

**Default platform: Linux. Look and Feel: Flat Dark.** Property IDs were checked against the tagged [Ghidra 12.2 source](https://github.com/NationalSecurityAgency/ghidra/tree/Ghidra_12.2_build). The archive was also imported successfully by **Ghidra 12.1.4 with Java 21 on macOS**, using isolated temporary settings. Native Linux desktop rendering still needs verification.

Completed locally:

- All 228 mapped IDs matched the recorded Ghidra 12.2 definitions.
- Archive structure, external icon paths, dimensions, hard alpha edges, and limited icon palettes passed validation.
- All 110 tested foreground/background combinations exceeded 4.5:1; the lowest measured ratio was **4.633:1**. Focus colors and the six distinct graph wire colors exceeded 3:1 against their tested surfaces.
- Java 25 loaded the bundled font, verified ASCII coverage and monospaced glyph widths, and rendered the visual proof.
- Ghidra 12.1.4's actual importer resolved 211 colors (including palette aliases), all 26 Monocraft fonts, and all 22 icon assignments in a fresh profile. Two message-color overrides are specific to 12.2 and have no consumer in 12.1.4; the archive still imports.
- The background companion compiled against the installed Ghidra 12.1.4 APIs.
- The Listing skin compiled against Ghidra 12.1.4. Its real border painter left code-area pixels untouched across three widths and three scales. Repeated installation, original-border restoration, and preserving a subsequently installed border passed headless checks.
- The graph and enchanting skins passed offscreen checks for restoration and preserving child controls. The graph's powered/unpowered device rendering changes without changing the node border insets or title. The enchanting frame preserves a test control's action handler. Native Ghidra event handling remains part of pending desktop QA.
- The graph canvas checks exercise Ghidra's real edge renderer with synthetic vertices/edges: routed branches, self-loops, selection, hover/focus, transparency, and four zoom levels. They also check renderer/arrow/background restoration, preservation of layout/picking hooks, subsequent foreign renderers, and keeping device artwork outside code rectangles. These are offscreen checks, not a live CodeBrowser session.
- Linux launcher integration checks passed using temporary directories and substitute OS commands, including font copying/cache arguments, PATH and explicit launcher discovery, paths with spaces, repeated setup, and error handling. These ran on macOS, not a native Linux desktop.

Still to verify visually: actual Swing selection/focus rendering, icons in every mapped location, the background panel's runtime behavior, text clipping at different display scales, and Windows/Linux desktop behavior. A graphical Ghidra test process exited before completing in this environment; successful importer and compilation checks are not a claim of full GUI testing. Machine-readable results are in `validation/report.json`, `validation/runtime-check.json`, and `validation/linux-check.json`.

## Roll back

Use **Edit → Theme → Switch…** to select **Flat Dark** or your previous theme. Close the optional Overworld panel. You can remove the custom theme from Ghidra's Theme menu and remove the bundle's Script Directory. The bundled font can remain installed or be removed through the operating system's font manager.

If the Listing skin is enabled, run `ToggleMinecraftListingSkin.java` again before switching themes, or close and reopen the tool.

Likewise, rerun `ToggleRedstoneGraphSkin.java` and `ToggleEnchantingScriptManager.java` to remove their skins. Removing the graph skin also stops its graph-change watcher and restores its edge/vertex renderers, arrow shape, background painter, node icons and borders.

On Linux, the helper installs the font under `fonts/overworld-workbench` and the extension/theme in Ghidra's user settings directory. To remove startup behavior, close Ghidra, remove `Extensions/OverworldWorkbench`, the `OverworldWorkbench.theme` file, and the `<PACKAGE NAME="OverworldWorkbench" />` entries from `tools/CodeBrowser.tool` and `FrontEndTool.xml`. Remove the font directory and run `fc-cache -f` to uninstall Monocraft. The installer does not edit Ghidra's installation directory.

## Rebuild

Python 3 is sufficient to rebuild the theme and pixel icons. No third-party Python packages are needed.

```sh
python3 tools/build.py
python3 tools/validate.py
python3 tools/check_linux.py
java -Djava.awt.headless=true tools/Preview.java .
python3 tools/package.py
```

The preview command uses Java's source-file launcher and requires JDK 17 or newer. It renders a design proof; it does not run Ghidra. `tools/package.py` checks the current archive and report before bundling. The generated landscape is a checked-in asset; rebuilding does not call image generation or the network.

To compile the companion and test the actual theme importer against your installed Ghidra in temporary settings:

```sh
python3 tools/runtime_check.py --ghidra /path/to/ghidra --java-home /path/to/jdk
# Add --gui to open a temporary CodeBrowser and exercise both companion scripts.
```

The runtime check requires Python 3.9+ and your Ghidra release's supported JDK. It does not change your normal Ghidra profile. `check_linux.py` tests the launcher with isolated directories and substitute Linux/Fontconfig/Ghidra commands; it does not prove rendering on a Linux desktop.

Edit `theme/palette.json` for colors and `tools/build.py` for semantic mappings and pixel grids. The property manifest in `tools/ghidra-12.2-ids.json` records the upstream source of each known ID. Use [the build specification](MINECRAFT_GHIDRA_THEME_SPEC.md) for design intent and the remaining QA checklist.

## Credits

Monocraft by Idrees Hassan is distributed under the [SIL Open Font License 1.1](assets/fonts/OFL.txt). Its pinned source and checksum are in `assets/fonts/source.json`. Pixel icons are original programmatically authored assets. The landscape was generated with the built-in image tool; its prompt and dimensions are recorded in `assets/backgrounds/source.json`.

This is an independent fan theme. **Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.** Minecraft references and usage guidance are linked in the specification.
