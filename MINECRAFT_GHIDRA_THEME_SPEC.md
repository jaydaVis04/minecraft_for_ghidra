# Minecraft-inspired Ghidra theme: build specification

## Mission

**Platform requirement:** Linux is the default installation and launch experience. The top-level `main.sh` installs the bundled Monocraft font, copies the theme and startup extension into the current user's Ghidra profile, configures CodeBrowser to load the extension, and launches `ghidraRun`. `linux/setup.sh` supports setup without launching Ghidra. Honor `XDG_CONFIG_HOME` and `XDG_DATA_HOME`, permit paths with spaces, use Linux's case-sensitive filenames, preserve executable bits in ZIP releases, and avoid hardcoded macOS paths or a `sudo` requirement. A supported JDK with `javac` must be available to compile the extension for the detected Ghidra release. Keep manual macOS/Windows instructions secondary. The startup extension selects the installed theme and applies the existing scripts; the background remains the original Minecraft-inspired Overworld landscape.

**Function Graph:** `ToggleRedstoneGraphSkin.java` decorates the primary `FGProvider` using public APIs. Use original quartz repeater sprites on basic-block headers, a torch on entry blocks, and a lamp on terminal blocks. Selected/focused devices light up; this must never be described as execution tracing. Keep the native vertex border insets and code children intact, preserve original labels and icons, and restore only owned decorations. A 750 ms coalesced Swing timer observes visible graph membership so function switches and grouping acquire the skin. Stop it and restore decorations on disable or disposal. Keep all six flow/highlight colors distinct with >=3:1 canvas contrast; use dark node fills that retain >=4.5:1 syntax contrast. Repeater, lever, and comparator toolbar icons retain Ghidra's existing actions. Label previews as illustrative; compilation/offscreen checks do not replace desktop QA.

**Function Graph canvas (required):** The control-flow drawing itself must look like a redstone circuit. Install reversible public renderer hooks on the primary viewer: a stone-tile pre-render background, dust beds/colored tracks/square grains along the native edge shapes, stepped arrowheads, and stone device casings with full-width quartz repeater decks and two torch posts. Delegate native edge highlighting and arrow placement; preserve articulation points, loop geometry, edge labels, picking, layout and all input handlers. Retain the standard `FGVertexRenderer` pipeline for listing refresh, group stacks and compact nodes; copy its fill transformer. Never paint decorative textures over code. The device base occupies only the exterior of the native code rectangle: 8 pixels above/left/right and 28 below. Keep arrows outside that casing. Watch viewer/renderer replacement as well as graph membership; restore only owned hooks and remove the floor painter on disable/disposal. Do not replace third-party vertex renderers. Satellite and detached viewers stay native. Bound dust-grain drawing and omit fine grains below 0.35x zoom. Test native edge and vertex rendering offscreen, plus hook restoration and foreign-renderer preservation; desktop interaction QA remains separate.

**Script Manager:** `ToggleEnchantingScriptManager.java` applies a removable compound border to the actual Script Manager provider. Its enchanting table has an open book, an obsidian base, diamond corners, and original geometric glyphs. Reserve top/left/bottom/right insets of 76/12/30/12 logical pixels plus the old border. Never replace the script table, filter, categories, shortcuts or Run handlers. Use original enchanting-table, bookshelf and book icons for the provider, directories and API help. Preserve previous borders across reruns/class reloads; leave subsequently installed borders intact. This is a session-only skin.

**Project Window background:** the startup extension must paint the original dusk landscape directly behind the native FrontEndTool content: the window with File/Edit/Project/Tools and Active Project. Use a Swing JLayer under the existing controls with transparent structural panels, viewports, and unused tree/list space. Retain native actions, selection fills, editors, toolbars, cell renderers, and component identity. Observe added containers so opening/changing projects keeps the scenery; restore opacity and detach listeners on removal. Keep a dark tint and nearest-neighbor scaling. Do not open separate scenery or welcome providers during startup or one-command setup. The older artwork scripts are optional manual commands. Existing saved FrontEndTool.xml profiles must explicitly enable the extension package, with a backup before modification.

**Persistent native launch:** setup must resolve the profile using the installed release's GhidraApplicationLayout rather than reconstructing its path. Save the theme locator through Ghidra's Preferences API, supply Module.manifest and matching release metadata for the extension, and register its package in saved tool profiles. Verify in a fresh process that the saved default loads and Ghidra discovers both the plugin and its package. Once setup completes, ordinary ghidraRun must use the same profile without the theme repository or launcher wrapper. Setup is per release and must run with Ghidra closed.

Build an unmistakably Minecraft-inspired, genuinely comfortable Ghidra theme. A person should recognize the block-world language at a glance from the creeper mark, grass-and-stone palette, square item-slot framing, and pixel art details. A reverse engineer should still be able to read a long decompilation, distinguish code states, and find the focused control immediately.

The primary deliverable is an importable **dark Ghidra theme** with original pixel-art icons. Create matching background artwork and display it in a safe, non-data area of Ghidra through the Linux startup extension. Do not let art interfere with the Listing, Decompiler, Byte Viewer, or other dense data views.

## Source of truth and scope

Ghidra's theme system changes **colors, fonts, and registered icons** on top of a Java Look and Feel. It does not provide a general wallpaper or arbitrary component-layout format. Start from the **Flat Dark** Look and Feel and export an initial theme from the exact Ghidra version being targeted; use its Theme Editor to discover IDs. Theme IDs can vary by version, plugin, and Look and Feel. Put a version and test log in the eventual README. The theme editor supports live edits, and Ghidra exports a ZIP when custom icon files are included. See the [Ghidra theming user guide](https://www.ghidradocs.com/11.0_PUBLIC/help/Docking/help/topics/Theming/ThemingUserDocs.html), [developer guide](https://www.ghidradocs.com/11.0_PUBLIC/help/Docking/help/topics/Theming/ThemingDeveloperDocs.html), and [Ghidra's own theming overview](https://www.ghidradocs.com/11.0_PUBLIC/help/Docking/help/topics/Theming/ThemingOverview.html).

**Required end state:** the theme imports cleanly; the project window, CodeBrowser, Listing, Decompiler, and common dialogs all look intentional; icon files travel in the exported ZIP; screenshots demonstrate the result; and instructions explain install, rollback, and any optional extension. Do not consider a palette-only recolor finished.

## Visual direction: “Overworld workstation at dusk”

Use Minecraft's **grass/dirt/stone layering** as the organizing idea: restrained grass green on active edges, warm dirt/wood on secondary controls, and quiet dark stone under content. The creeper face is the signature motif. Use diamond cyan, gold, redstone, and enchantment violet as small functional accents. Use flat square geometry with a one-pixel highlight and a one-pixel shadow where the host UI permits it. Avoid rounded, glossy, noisy, or highly saturated surfaces.

The [official creeper reference](https://www.minecraft.net/content/dam/minecraftnet/games/minecraft/software/Minecraft-Monstrous-Compendium-revised.pdf#page=4) shows a square head, two dark square eyes, and the distinct blocky mouth; the [official grass-block article](https://www.minecraft.net/en-us/article/block-week-grass) and [dirt article](https://www.minecraft.net/en-us/article/block-week-dirt) support the grass-over-soil motif. The [official crafting guide](https://www.minecraft.net/en-us/article/how-craft) shows the inventory's slot grid and panel language. Use these as *visual references*, not files to extract or redistribute.

### Design rules

1. **Readable first.** Code panes use solid backgrounds. Texture belongs on decorative margins, empty states, preview art, or limited window chrome, never behind text, addresses, bytes, graphs, or tables.
2. **Recognizable in the application.** Use a custom pixel creeper-head icon for a themeable, semantically sensible location such as the Decompiler provider icon, plus a coherent family of grass-block or item-slot details on high-visibility controls. A README image alone does not satisfy this.
3. **Meaning survives styling.** Errors stay red, warnings amber, active focus green/cyan, and selected text visibly selected. Do not turn all markers green. Preserve graph edge and marker distinctions.
4. **Deliberate restraint.** One visual motif per region. Keep long sessions calm; reserve high-chroma green for focus/active state and the creeper mark.
5. **Real pixels.** Draw original pixel art on a fixed grid, render with nearest-neighbor scaling, and test at normal and HiDPI scale. No blurry resized screenshots or low-resolution JPG icons.
6. **No fake controls.** Decorative hearts, hunger bars, hotbar slots, or XP bars must not imply state that Ghidra does not have. If used at all, they should be clearly ornamental in a noninteractive area.

## Color system

These are starting tokens, not a command to override every Ghidra ID with one value. Reuse them through Ghidra property references where possible and tune after screenshots. All specified foreground colors have at least 4.5:1 contrast on the main canvas; the proposed selection fill keeps even the redstone text at approximately 4.6:1. Recalculate contrast if any value changes.

| Role | Hex | Use |
| --- | --- | --- |
| Deep stone | `#1C211C` | Listing and Decompiler canvas; darkest work area |
| Stone panel | `#272D27` | Trees, tables, menus, side panels |
| Raised stone | `#333B32` | Toolbars, tabs, dialog surfaces |
| Stone edge | `#596656` | Separators and recessed-slot outlines |
| Selected moss | `#2B3F2A` | Selected row and selected code background |
| Text | `#E7EBDD` | Primary foreground |
| Muted text | `#B9C5B3` | Secondary labels and addresses |
| Creeper green | `#A7E16B` | Focus, active controls, key syntax |
| Grass lime | `#B6DD77` | Small active-edge highlight |
| Diamond | `#71DAD6` | Functions, links, navigation, read-reference cue |
| Gold | `#F2D27A` | Search hits, constants, warning cue |
| Redstone | `#F1887D` | Errors, bad references, write cue |
| Enchanted | `#CEA8F3` | Types, annotations, secondary code category |
| Wood | `#D6B68E` | Tabs, headers, subtle secondary accent |

Do not use the brighter accent colors as large fills. For selected controls, test actual text rendering because some Swing components paint their own selection foreground. A visible keyboard focus ring must be distinct from hover and selection, with at least 3:1 contrast against adjacent surfaces. Disabled text must remain legible enough to identify the control while visibly disabled.

## Typography and pixel-art assets

**User update:** Minecraft pixel lettering is required throughout the theme, including the Listing and Decompiler. Use the bundled [Monocraft](https://github.com/IdreesInc/Monocraft) regular TTF as the default: 16 pt for code and 14 pt for UI chrome. Monocraft is an independent Minecraft-inspired programming font, with monospaced columns. Do not enable programming ligatures. Test `0/O`, `1/l/I`, punctuation, braces, columns, hex bytes, and non-ASCII symbols. Provide persistent font-install instructions and explain Java's fallback if it is absent.

**Chrome:** use Monocraft for menus, dialogs, tabs, tables, and labels as well. Adjust font size when pixel lettering clips a control. Bundle its OFL notice and preserve its upstream naming. Java logical Monospaced is a fallback for missing-font environments, not the intended appearance.

Create original, transparent PNG assets with a source file or reproducible drawing script. Minimum asset set:

| Asset | Purpose | Sizes to check |
| --- | --- | --- |
| Creeper face | Signature icon, ideally a verified themeable provider/action ID | 16, 20, 24, 32 px |
| Grass block | Secondary project/tree or category icon where meaning fits | 16, 24 px |
| Pickaxe | Analyze/build or tool action where meaning fits | 16, 24 px |
| Compass | Navigation action where meaning fits | 16, 24 px |
| Chest or book | Saved project / data types / documentation where meaning fits | 16, 24 px |
| Stone slot frame | Small decorative border or empty-state element | 9-slice source or exact target sizes |

Keep the silhouette understandable at 16 px, preserve the meaning of each action, and retain a consistent 1 px grid and outline weight. Keep color variants for normal, hover, disabled, and selected states if the actual themeable ID requires them. Record the **real Ghidra icon ID** for each replacement, and leave icons without a verified ID alone. Do not assume changing a provider icon also changes the OS window icon or Ghidra splash screen.

## Background art

Create an original 1920×1080 master illustration: a dusk Overworld landscape with blocky hills, grass edges, a faint cave entrance, and a tiny creeper silhouette. Set the useful subject toward an outer edge and leave the center calm enough for cropping. Export a lighter/shorter banner crop and a 512×512 seamless dark-stone texture. The art should look unmistakably Minecraft-inspired without copying game textures or screenshots. Keep the art out of work panes.

Implementation order:

1. Make **native theme surfaces** feel like stone, grass, inventory slots, and wood via colors, borders supported by the Look and Feel, and icons. These carry the identity even if no background image can be inserted.
2. Use the landscape as the README hero and theme preview as well as the source for the in-app background.
3. Prototype an opt-in Java extension for a confirmed empty/front-end/decorative container if the theme system cannot show the art. Verify it does not intercept input, obscure text, break repainting, or create large performance costs. Package it separately from the theme ZIP and describe exactly which window it affects. If there is no safe supported target in the chosen Ghidra version, document the blocker and ship the art as a wallpaper/preview asset; do not claim an ordinary `.theme` file displays an image background.

## Ghidra surface-by-surface requirements

| Area | Required treatment | Verification |
| --- | --- | --- |
| Project manager / front end | Strongest brand moment: creeper motif, restrained grass-over-stone framing, readable project tree and toolbar. | Empty project and populated project screenshots; selected tree item remains obvious. |
| Main CodeBrowser chrome | Consistent toolbars, menus, tabs, splitters, status bar, active/inactive dock tabs. | Open 3+ docked panes; identify the active pane at a glance. |
| Listing | Deep-stone solid canvas; readable addresses, bytes, mnemonics, operands, labels, comments, xrefs; distinct current line, selection, search, diff, and error fills. Optional original grass/dirt crown, carved-stone border, creeper badge, and diamond pickaxe around the primary panel. | Long disassembly with function header, comments, xrefs, strings, and selection; border paints only reserved insets; verify toggling restores the original border. |
| Decompiler | Same canvas family; syntax categories clear without rainbow overload; function/name/type/constant/comment/error roles distinct; current-variable and find hits visible. | Decompiled function with branches, casts, pointer expressions, globals, comments, and search. |
| Byte Viewer | Monospaced aligned bytes, offset column, ASCII, selection, cursor, and changed-byte indication remain clear. | Dense hex view and selected range. |
| Function Graph and other graphs | Dark nodes and legible labels; flow colors and selected edges remain semantically distinct. Decorative texture must not enter graph canvas. | Graph with multiple branches and selected node/edge. |
| Trees and tables | Inventory-slot influence through subtle square dividers; strong row selection; headers, sort indicators, filter fields, and empty rows readable. | Symbol Tree, Data Type Manager, Symbol Table, References, and search results. |
| Dialogs and popups | Inputs, checkboxes, radio buttons, combo boxes, buttons, validation errors, menu hover, tooltip, disabled states, focus ring. | Import, Options, Rename, Go To, Search, and context menu. |
| Console, terminal, debugger | Preserve ANSI/status colors and debugging meaning; adapt background/text where theme IDs exist. | Output with normal, warning, and error text; debugger views if installed. |
| Analysis markers / overview | Keep bookmarks, undefined data, entropy, read/write references, and warnings distinguishable. | Marker margin and overview screenshots. |

### Verified theme IDs to seed the implementation

**Listing skin implementation:** `ghidra_scripts/ToggleMinecraftListingSkin.java` uses public `CodeViewerService.getListingPanel()` and a compound Swing border. Reuse the bundled 32 px creeper/pickaxe icons, Monocraft, and `color.overworld.*` palette. Reserve 62/8/10/8 logical pixels (top/left/bottom/right), preserve the original border, and never replace the code component, intercept mouse input, repaint data backgrounds, or mutate program contents. Keep this session-only skin reversible across Script Manager class reloads; store restoration state using JDK types on the panel. Do not stack repeated installations or overwrite a border subsequently installed by another feature. Narrow layouts clip decorative labels before they collide with the emblems. `tools/ListingSkinCheck.java` renders the actual painter and checks these invariants at three widths and three scales; `previews/listing-skin-preview.png` must remain explicitly labeled as illustrative code, not a live Ghidra screenshot. Desktop interaction QA is separate.

These IDs appear in current upstream Ghidra source; check the target build's Theme Editor before committing them. [Listing properties](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Base/data/base.listing.theme.properties), [Decompiler properties](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Decompiler/data/decompiler.theme.properties), and [Base properties](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Base/data/base.theme.properties) are the reference lists.

| Role | Ghidra IDs to inspect and style |
| --- | --- |
| Overall surfaces | `color.bg`, `color.fg`, `color.bg.selection`, `color.bg.currentline` and applicable `system.*` / `laf.*` entries in the target editor |
| Listing canvas/state | `color.bg.listing`, `color.bg.currentline.listing`, `color.bg.selection.listing`, `color.bg.highlight.listing`, `color.bg.listing.error` |
| Listing syntax | `color.fg.listing.address`, `.bytes`, `.constant`, `.mnemonic`, `.register`, `.label.primary`, `.label.local`, `.function.name`, `.xref`, `.comment.eol`, `.comment.plate` (each has the full `color.fg.listing` prefix) |
| Listing markers | `color.fg.listing.ref.bad`, `color.fg.listing.xref.read`, `color.fg.listing.xref.write`, `color.fg.listing.flow.arrow.active`, `color.fg.listing.flow.arrow.selected` |
| Decompiler canvas/state | `color.bg.decompiler`, `color.fg.decompiler`, `color.bg.decompiler.current.variable`, `color.bg.decompiler.highlights.find`, `color.bg.decompiler.highlights.find.active` |
| Decompiler syntax | `color.fg.decompiler.keyword`, `.comment`, `.error`, `.variable`, `.constant`, `.type`, `.parameter`, `.global`, `.special`, `.external.function` (each has the full `color.fg.decompiler` prefix) |
| Fonts | `font.listing.base`, `font.listing.header`, `font.decompiler`, plus target-version table/tree/UI font IDs |
| Candidate creeper location | `icon.decompiler.action.provider` (use only if the 16 px result communicates “Decompiler”) |
| Other views | `color.bg.plugin.overview.address.*`, `color.bg.plugin.bookmark.*`, `color.bg.plugin.terminal`, `color.fg.plugin.terminal` |

The `.theme` file is an override list, **not** a module's `[Defaults]` / `[Dark Defaults]` properties file. Use the header emitted by Ghidra when possible. The [Ghidra 12.2 writer](https://github.com/NationalSecurityAgency/ghidra/blob/Ghidra_12.2_build/Ghidra/Framework/Gui/src/main/java/generic/theme/ThemeWriter.java) uses `name`, `lookAndFeel`, and `useDarkDefaults`. The earlier documentation's `Look and Feel` spelling is not the parser key. External icon references use `[EXTERNAL]images/filename.png`, and the portable archive must end in `.theme.zip`. A short illustrative fragment is:

```properties
name = Overworld Workbench
lookAndFeel = Flat Dark
useDarkDefaults = true

color.bg.listing = #1C211C
color.bg.decompiler = #1C211C
color.fg.decompiler = #E7EBDD
color.fg.decompiler.keyword = #A7E16B
color.fg.decompiler.constant = #F2D27A
color.fg.decompiler.error = #F1887D
font.listing.base = Monocraft-PLAIN-16
font.decompiler = Monocraft-PLAIN-16
```

If Java cannot resolve Monocraft, fix the font installation and restart Ghidra. Add property values only after confirming that Ghidra parses and displays them as intended. Prefer shared roles and carefully chosen overrides to arbitrary colors.

## Execution plan for the implementing agent

**Automatic Linux setup:** the per-user `OverworldWorkbenchPlugin` selects the theme at startup, paints scenery behind the native Project Window content, applies shared workspace frames on CodeBrowser startup, and watches for Function Graph and Script Manager providers so their skins are applied when opened. Register its PluginPackage so saved tool profiles can resolve it. The plugin reuses scripts in `ghidra_scripts/`; keep one-command manual skin setup available through `ApplyOverworldTheme.java` on other platforms. Individual toggles remain available for removal.

**Workspace headers:** `ToggleMinecraftWorkspaceSkin.java` adds the same removable grass/dirt header and stone frame to Listing, Decompiler, Byte Viewer, Console, Project Window, and available navigation/data providers across currently running Ghidra tools. Keep code and data view interiors untouched. Store restoration borders on each component with JDK-only values; restore only owned borders. Exclude Function Graph and Script Manager, which have dedicated skins. Newly opened tools can be styled by running the workspace command again.

1. **Establish a baseline.** Record Ghidra version, OS, Java runtime, screen scale, Flat Dark screenshots, and the Theme Editor's actual IDs. Export a clean starter `.theme`. Make a checklist from the surface table above.
2. **Build the token map.** Set base surfaces, readable foregrounds, selection, focus, and status colors. Import or reload the theme and correct any parser warnings immediately.
3. **Style core work panes.** Finish Listing and Decompiler before polishing chrome. Test real program data with bright syntax and with selections/search matches; adjust colors by semantic role.
4. **Style the rest of the interface.** Inspect Byte Viewer, graphs, trees, tables, dialogs, console, debugger, and marker bars. Discover and record additional IDs in the Theme Editor; do not invent plausible-looking property names.
5. **Draw and integrate icons.** Produce original pixel assets, verify each actual ID, test their 16 px readability, and export ZIP with all icon files. Keep a source asset directory separate from the installable ZIP.
6. **Make and test background art.** Produce the master, banner crop, and texture. Add an in-app presentation only where a tested paint target exists; keep the optional extension separate.
7. **Package and document.** Include theme ZIP, source `.theme`, original icon sources, background art, screenshots, install/rollback guide, target-version note, credits/license, and known limitations.
8. **Review and iterate.** Compare screenshots with the baseline at 100% and at least one HiDPI scale. Fix visual inconsistencies and contrast failures. Re-import the final ZIP on a clean settings profile to prove it is portable.

Suggested repository layout for implementation:

```text
theme/OverworldWorkbench.theme
dist/OverworldWorkbench.theme.zip
dist/OverworldWorkbench-bundle.zip
assets/icons/source/
assets/icons/export/
assets/backgrounds/
screenshots/
README.md
```

## Acceptance checklist

- [ ] At first glance, both project-manager and CodeBrowser screenshots read as Minecraft-inspired through a creeper motif and coherent grass/stone/item-slot treatment.
- [ ] Background art appears in a safe in-app decorative/empty region, or the tested technical blocker and external-art fallback are documented plainly.
- [ ] The Listing, Decompiler, Byte Viewer, project tree, tables, dialogs, menus, and graph views remain clear during normal work.
- [ ] Text contrast is at least 4.5:1 for normal text on its actual painted background, with a documented exception only where the UI uses a larger-text standard; focus/important graphical boundaries reach at least 3:1.
- [ ] Code colors, selection, current line, search hit, error, warning, disabled, hover, and keyboard focus are distinguishable in screenshots and live use.
- [ ] No texture or artwork sits behind code, bytes, dense table data, or graph labels.
- [ ] All custom icons are original, crisp at target sizes, semantically appropriate, and present after importing the ZIP on a clean profile.
- [ ] The theme loads with no missing IDs, missing icons, unexpected white surfaces, unreadable popup text, or parser warnings in the tested Ghidra version.
- [ ] Installation, rollback, font fallback, version support, and any optional background extension are documented.

## Rights and attribution

Use Minecraft as a visual reference and create **original** icons and artwork. Do not bundle extracted Minecraft textures, game files, screenshots, the official logo, or copied UI sprites. Review the current [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines) before public distribution; include a prominent statement such as **“Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.”** in the README and release page. Keep the theme's project branding distinct from official Minecraft branding. If bundling [Pixelify Sans](https://github.com/google/fonts/tree/main/ofl/pixelifysans) or [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono), retain their respective OFL notices.

## Reference links

- [Ghidra theming user guide](https://www.ghidradocs.com/11.0_PUBLIC/help/Docking/help/topics/Theming/ThemingUserDocs.html): theme editor, file format, import/export ZIP.
- [Ghidra theming developer guide](https://www.ghidradocs.com/11.0_PUBLIC/help/Docking/help/topics/Theming/ThemingDeveloperDocs.html): theme values and ID syntax.
- [Ghidra Listing IDs](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Base/data/base.listing.theme.properties), [Decompiler IDs](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Decompiler/data/decompiler.theme.properties), and [Base IDs](https://raw.githubusercontent.com/NationalSecurityAgency/ghidra/master/Ghidra/Features/Base/data/base.theme.properties): upstream source; use the exact target release for final mapping.
- [Minecraft creeper reference](https://www.minecraft.net/content/dam/minecraftnet/games/minecraft/software/Minecraft-Monstrous-Compendium-revised.pdf#page=4), [grass block](https://www.minecraft.net/en-us/article/block-week-grass), [dirt block](https://www.minecraft.net/en-us/article/block-week-dirt), [crafting UI](https://www.minecraft.net/en-us/article/how-craft): official visual references.
- [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines): fan creation and distribution rules.
