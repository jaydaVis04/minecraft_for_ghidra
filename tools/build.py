#!/usr/bin/env python3
"""Build original grid icons and a Ghidra theme with only Python's standard library."""
from pathlib import Path
import binascii
import hashlib
import json
import struct
import zipfile
import zlib

ROOT = Path(__file__).resolve().parents[1]
PALETTE = json.loads((ROOT / 'theme/palette.json').read_text())
ICONS = ROOT / 'assets/icons/export'
SOURCES = ROOT / 'assets/icons/source'


def png(path, pixels):
    height, width = len(pixels), len(pixels[0])
    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', binascii.crc32(kind + body) & 0xffffffff)
    raw = b''.join(b'\0' + bytes(v for pixel in row for v in pixel) for row in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def icon_art(kind):
    """All coordinates are authored on the same 16px grid; no imported game art."""
    grid = [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]
    ink = '#16251C'
    green, light, shade = '#73AE42', '#B6DD77', '#477833'
    wood, bark, shine = '#A47340', '#614127', '#D6B68E'
    cyan, teal = '#71DAD6', '#317E85'
    def rect(x, y, w, h, color):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                if 0 <= xx < 16 and 0 <= yy < 16:
                    grid[yy][xx] = rgb(color)
    if kind == 'creeper':
        rect(1, 1, 14, 14, ink); rect(2, 2, 12, 12, green)
        rect(2, 2, 12, 2, light); rect(2, 4, 2, 9, '#93C456')
        rect(12, 4, 2, 10, shade); rect(4, 12, 8, 2, shade)
        rect(4, 4, 3, 3, ink); rect(9, 4, 3, 3, ink)
        rect(7, 7, 2, 2, ink); rect(5, 9, 6, 3, ink)
        rect(5, 12, 2, 1, ink); rect(9, 12, 2, 1, ink)
        rect(10, 2, 2, 1, '#D3EE9C')
    elif kind in ('grass', 'ore', 'crafting'):
        rect(1, 3, 14, 12, ink); rect(2, 4, 12, 10, bark if kind != 'ore' else '#47574C')
        rect(2, 3, 12, 4, green if kind == 'grass' else wood if kind == 'crafting' else '#839180')
        rect(2, 3, 12, 1, light if kind == 'grass' else shine if kind == 'crafting' else '#B9C5B3')
        rect(12, 7, 2, 7, '#354B2C' if kind == 'grass' else ink)
        if kind == 'grass':
            rect(2, 6, 2, 3, shade); rect(6, 6, 3, 2, green); rect(10, 6, 2, 3, shade)
            rect(3, 10, 3, 2, wood); rect(7, 12, 3, 1, wood); rect(9, 9, 2, 1, shine)
        elif kind == 'ore':
            for x, y in [(3, 8), (7, 10), (10, 7), (4, 12)]:
                rect(x, y, 2, 2, cyan); rect(x, y + 1, 1, 1, teal)
        else:
            for x in (5, 9): rect(x, 4, 1, 9, bark)
            for y in (6, 10): rect(2, y, 10, 1, bark)
            rect(3, 12, 2, 2, shine)
    elif kind == 'pickaxe':
        for k in range(8): rect(2 + k, 12 - k, 3, 3, ink)
        for k in range(8): rect(3 + k, 12 - k, 2, 2, wood)
        rect(4, 2, 8, 2, ink); rect(3, 3, 11, 3, ink); rect(11, 5, 3, 4, ink)
        rect(4, 3, 7, 2, cyan); rect(8, 4, 5, 2, cyan); rect(11, 6, 2, 2, teal)
        rect(4, 3, 6, 1, '#C4F3DB')
    elif kind == 'compass':
        rect(4, 1, 8, 14, ink); rect(2, 3, 12, 10, ink); rect(1, 5, 14, 6, ink)
        rect(4, 2, 8, 12, shine); rect(3, 4, 10, 8, shine); rect(4, 4, 8, 8, '#333B32')
        rect(7, 3, 2, 5, '#F1887D'); rect(6, 6, 3, 2, '#F1887D')
        rect(7, 8, 2, 5, cyan); rect(8, 8, 2, 2, cyan)
    elif kind in ('chest', 'chest-open', 'save'):
        rect(1, 4, 14, 10, ink); rect(2, 5, 12, 8, wood)
        rect(2, 5, 12, 2, shine); rect(2, 8, 12, 2, bark)
        rect(7, 7, 2, 4, '#F2D27A'); rect(12, 10, 2, 3, bark)
        if kind == 'chest-open':
            rect(2, 1, 12, 3, ink); rect(3, 1, 10, 1, shine); rect(3, 2, 10, 1, wood)
            rect(2, 4, 12, 2, ink)
        if kind == 'save':
            rect(7, 1, 2, 4, cyan); rect(5, 3, 6, 1, cyan); rect(6, 4, 4, 1, cyan)
    elif kind == 'book':
        rect(2, 1, 12, 14, ink); rect(3, 2, 10, 11, '#865798')
        rect(3, 2, 2, 11, '#CEA8F3'); rect(5, 3, 7, 1, '#A679BF')
        rect(5, 12, 8, 2, '#E7EBDD'); rect(6, 6, 5, 1, '#F2D27A'); rect(8, 5, 1, 4, '#F2D27A')
    elif kind == 'search':
        rect(2, 1, 8, 2, ink); rect(1, 3, 11, 6, ink); rect(3, 9, 7, 2, ink)
        rect(3, 3, 6, 6, teal); rect(4, 3, 5, 5, cyan); rect(4, 3, 4, 2, '#C4F3DB')
        for k in range(5): rect(9 + k, 9 + k, 2, 2, wood)
    elif kind == 'enchanting':
        # Obsidian table, diamond corner inlays, red cloth and an open book.
        rect(1, 8, 14, 7, '#171422'); rect(2, 9, 12, 5, '#34283F')
        rect(3, 11, 4, 2, '#4E365E'); rect(8, 12, 4, 2, '#251B32')
        rect(1, 8, 14, 2, '#A84754'); rect(3, 8, 10, 1, '#E67873')
        rect(1, 10, 2, 4, '#317E85'); rect(13, 10, 2, 4, '#317E85')
        rect(1, 10, 1, 3, '#71DAD6'); rect(14, 10, 1, 3, '#71DAD6')
        rect(2, 1, 5, 5, '#654234'); rect(9, 1, 5, 5, '#654234')
        rect(3, 2, 4, 4, '#E7EBDD'); rect(9, 2, 4, 4, '#E7EBDD')
        rect(7, 3, 2, 4, '#D6B68E'); rect(3, 6, 4, 1, '#D6B68E'); rect(9, 6, 4, 1, '#D6B68E')
        rect(4, 3, 2, 1, '#A47340'); rect(10, 4, 2, 1, '#A47340')
    elif kind == 'bookshelf':
        rect(1, 1, 14, 14, '#654234'); rect(2, 2, 12, 12, '#34283F')
        for y in (3, 9):
            for x, c in ((3, '#CEA8F3'), (6, '#71DAD6'), (9, '#E67873'), (12, '#D6B68E')):
                rect(x, y, 1 if x == 12 else 2, 4, c)
        for y in (1, 7, 14): rect(1, y, 14, 1, '#D6B68E')
    elif kind in ('repeater', 'repeater-off', 'comparator'):
        # Quartz slab, a redstone trace and two torch posts, seen from above.
        powered = kind != 'repeater-off'
        dust = '#F45C52' if powered else '#772F38'
        tip = '#FFD49C' if powered else '#9E4951'
        rect(1, 5, 14, 10, '#29262B'); rect(2, 6, 12, 8, '#A8AAA1')
        rect(2, 5, 12, 2, '#E7EBDD'); rect(2, 13, 12, 1, '#666B69')
        rect(3, 9, 10, 2, '#742631'); rect(4, 9, 8, 1, dust)
        for x in ((4, 10) if kind != 'comparator' else (3, 7, 11)):
            rect(x, 5, 2, 6, '#654234'); rect(x, 4, 2, 3, dust)
            rect(x, 4, 1, 1, tip)
        rect(7, 11, 2, 1, '#5C5E59')
    elif kind in ('torch', 'torch-off'):
        powered = kind == 'torch'
        rect(6, 6, 4, 9, '#29262B'); rect(7, 6, 2, 8, '#A47340')
        rect(7, 7, 1, 6, '#D6B68E')
        rect(4, 2, 8, 7, '#742631'); rect(5, 2, 6, 5, '#F45C52' if powered else '#9E4951')
        rect(6, 2, 4, 2, '#FFD49C' if powered else '#772F38')
        if powered:
            rect(2, 4, 1, 2, '#F45C52'); rect(13, 3, 1, 2, '#F45C52')
    elif kind in ('lamp', 'lamp-off'):
        powered = kind == 'lamp'
        rect(1, 1, 14, 14, '#29262B'); rect(2, 2, 12, 12, '#654234')
        for x in (3, 9):
            for y in (3, 9):
                rect(x, y, 4, 4, '#FF986C' if powered else '#8B6445')
                rect(x, y, 3, 2, '#FFD49C' if powered else '#B08356')
        rect(7, 7, 2, 2, '#E7EBDD' if powered else '#654234')
    elif kind == 'lever':
        rect(2, 10, 12, 5, '#29262B'); rect(3, 10, 10, 3, '#A8AAA1')
        rect(3, 10, 10, 1, '#E7EBDD')
        for step in range(7): rect(6 + step // 2, 9 - step, 3, 2, '#654234')
        for step in range(6): rect(7 + step // 2, 9 - step, 1, 1, '#D6B68E')
        rect(4, 12, 2, 1, '#F45C52')
    elif kind == 'graph':
        rect(7, 3, 2, 8, '#F1887D'); rect(3, 7, 10, 2, '#F1887D')
        for x, y in ((5, 1), (1, 10), (10, 10)):
            rect(x, y, 5, 5, ink); rect(x + 1, y + 1, 3, 3, '#F2D27A')
            rect(x + 1, y + 1, 2, 1, '#FFF1C4')
    elif kind == 'slot':
        rect(0, 0, 16, 16, ink); rect(1, 1, 14, 14, '#596656')
        rect(1, 1, 14, 1, '#B9C5B3'); rect(1, 1, 1, 14, '#839180')
        rect(3, 3, 10, 10, '#1C211C'); rect(3, 3, 10, 1, '#111810')
    else:
        raise ValueError(kind)
    return grid


def build_icons():
    ICONS.mkdir(parents=True, exist_ok=True); SOURCES.mkdir(parents=True, exist_ok=True)
    for name in ('creeper', 'grass', 'ore', 'crafting', 'pickaxe', 'compass', 'chest', 'chest-open', 'save', 'book', 'search', 'graph', 'slot',
                 'repeater', 'repeater-off', 'comparator', 'torch', 'torch-off', 'lamp', 'lamp-off', 'lever', 'enchanting', 'bookshelf'):
        pixels = icon_art(name)
        (SOURCES / (name + '.json')).write_text(json.dumps(pixels, separators=(',', ':')) + '\n')
        for size in ((16, 20, 24, 32, 128, 256) if name == 'creeper' else (16, 24, 32)):
            # Small non-integer preview sizes are independently snapped to target pixels.
            scaled = [[pixels[y * 16 // size][x * 16 // size] for x in range(size)] for y in range(size)]
            png(ICONS / f'overworld-{name}-{size}.png', scaled)
    # Four quiet stone values; periodic edges. This deterministic tile is chrome art only.
    stone = ['#232A23', '#272D27', '#2B3129', '#30362D']
    tile = [[rgb(stone[((x // 4) * 7 + (y // 3) * 3 + (x // 9) * (y // 7)) % 4]) for x in range(64)] for y in range(64)]
    for i in range(64): tile[63][i] = tile[0][i]; tile[i][63] = tile[i][0]
    png(ROOT / 'assets/backgrounds/dark-stone-tile.png', [[tile[y % 64][x % 64] for x in range(512)] for y in range(512)])


def theme_values():
    values = {}; roles = {}
    def bind(role, *ids):
        assert role in PALETTE
        for key in ids:
            if key in values: raise ValueError('Duplicate assignment: ' + key)
            values[key] = 'color.overworld.' + role; roles[key] = role
    bind('canvas', 'color.bg', 'color.bg.listing', 'color.bg.decompiler', 'color.bg.byteviewer',
         'color.bg.fieldpanel', 'color.bg.plugin.terminal', 'color.bg.interpreterconsole')
    bind('panel', '[color]system.color.bg.view', '[color]system.color.bg.tooltip', 'color.bg.tree',
         'color.bg.table.row', 'color.bg.list.row', 'color.bg.combobox.row', 'color.bg.filechooser', 'color.bg.widget.tabs.unselected')
    bind('raised', '[color]system.color.bg.control', '[color]system.color.bg.border', 'color.bg.header.inactive',
         'color.bg.table.row.alt', 'color.bg.widget.tabs.selected.inactive', 'color.bg.filechooser.shortcut', 'color.bg.decompiler.message')
    bind('text', '[color]system.color.fg.control', '[color]system.color.fg.view', '[color]system.color.fg.tooltip',
         '[color]system.color.fg.selected.view', 'color.fg', 'color.fg.decompiler', 'color.fg.fieldpanel',
         'color.fg.header.active', 'color.fg.button', 'color.fg.tree.selected', 'color.fg.filterfield',
         'color.fg.decompiler.variable', 'color.fg.decompiler.message', 'color.fg.listing.fieldname',
         'color.fg.listing.function.variable', 'color.fg.listing.function.variable.assigned',

         'color.fg.plugin.terminal', 'color.fg.consoletextpane', 'color.fg.interpreterconsole')
    bind('muted', '[color]system.color.fg.disabled', 'color.fg.disabled', 'color.fg.header.inactive',
         'color.fg.messages.hint', 'color.fg.decompiler.comment', 'color.fg.listing.address', 'color.fg.listing.bytes',
         'color.fg.listing.bytes.alignment', 'color.fg.listing.comment.auto', 'color.fg.listing.comment.eol',
         'color.fg.listing.comment.pre', 'color.fg.listing.comment.post', 'color.fg.listing.comment.repeatable',
         'color.fg.listing.comment.ref.repeatable', 'color.fg.listing.collapsed', 'color.fg.listing.function.param.auto',
         'color.fg.byteviewer.boundary.crossing', 'color.cursor.unfocused')
    bind('selection', '[color]system.color.bg.selected.view', 'color.bg.selection', 'color.bg.selection.listing',
         'color.bg.tree.selected', 'color.bg.header.active', 'color.bg.widget.tabs.selected.active',
         '[laf.color]Table.selectionInactiveBackground')
    bind('current', 'color.bg.currentline', 'color.bg.currentline.listing')
    bind('match', 'color.bg.highlight', 'color.bg.highlight.listing', 'color.bg.find.highlight', 'color.bg.filterfield',
         'color.bg.decompiler.highlights.find', 'color.bg.decompiler.highlights.default',
         'color.bg.listing.highlighter.middle.mouse', 'color.bg.listing.highlighter.scoped.read',
         'color.bg.byteviewer.highlight', 'color.bg.highlight.listing.diff')
    bind('match_active', 'color.bg.find.highlight.active', 'color.bg.decompiler.highlights.find.active', 'color.bg.listing.header.active.field')
    bind('variable_highlight', 'color.bg.decompiler.current.variable', 'color.bg.decompiler.highlights.middle.mouse',
         'color.bg.listing.highlighter.scoped.write', 'color.bg.plugin.locationreferences.highlight')
    bind('error_bg', 'color.bg.listing.error', 'color.bg.formatted.field.error', 'color.bg.textfield.hint.invalid',
         'color.bg.decompiler.highlights.special')
    bind('edge', 'color.bg.table.grid', 'color.border.bevel.shadow', 'color.fg.listing.separator', 'color.fg.listing.flow.arrow.inactive')
    bind('focus', 'color.border.button.focused', 'color.cursor.focused', 'color.cursor.byteviewer.focused.non.edit')
    bind('green', 'color.fg.decompiler.keyword', 'color.fg.listing.mnemonic', 'color.fg.listing.label.local',
         'color.fg.listing.flow.arrow.selected', 'color.bg.plugin.bookmark.analysis', 'color.bg.plugin.overview.address.instruction')
    bind('grass', 'color.border.bevel.highlight', 'color.flowtype.jump.conditional')
    bind('cyan', 'color.fg.messages.normal', 'color.fg.listing.function.name', 'color.fg.listing.label.primary',
         'color.fg.listing.xref', 'color.fg.listing.xref.read', 'color.fg.listing.ext.ref.resolved',
         'color.fg.decompiler.global', 'color.fg.decompiler.external.function', 'color.fg.byteviewer.separator',
         'color.bg.plugin.bookmark.info', 'color.bg.plugin.overview.address.function', 'color.flowtype.jump.unconditional')
    bind('gold', 'color.fg.messages.warning', 'color.fg.messages.alert', 'color.fg.decompiler.constant',
         'color.fg.listing.constant', 'color.fg.listing.register', 'color.bg.plugin.bookmark.warning',
         'color.bg.plugin.overview.address.data', 'color.fg.listing.mnemonic.unimplemented')
    bind('red', 'color.fg.error', 'color.fg.decompiler.error', 'color.fg.listing.ref.bad',
         'color.fg.listing.comment.offcut', 'color.fg.listing.xref.write', 'color.fg.byteviewer.changed',
         'color.cursor.byteviewer.focused.edit', 'color.bg.plugin.bookmark.error', 'color.flowtype.fall.through',
         'color.bg.plugin.overview.address.undefined')
    bind('purple', 'color.fg.decompiler.type', 'color.fg.decompiler.special', 'color.fg.listing.function.return.type',
         'color.fg.listing.mnemonic.override', 'color.fg.listing.function.tag', 'color.bg.plugin.bookmark.note')
    bind('wood', 'color.fg.decompiler.parameter', 'color.fg.listing.function.param', 'color.fg.listing.comment.plate')
    bind('raised', 'color.bg.plugin.functiongraph.vertex.group')
    # Wire brightness describes hover/focus, not execution or simulated power.
    # Keep node fills dark enough for the Listing's syntax colors.
    bind('redstone_dark', 'color.bg.plugin.functiongraph')
    bind('redstone', 'color.bg.plugin.functiongraph.edge.fall.through')
    bind('redstone_conditional', 'color.bg.plugin.functiongraph.edge.jump.conditional')
    bind('redstone_wire', 'color.bg.plugin.functiongraph.edge.jump.unconditional')
    bind('redstone_highlight', 'color.bg.plugin.functiongraph.edge.fall.through.highlight')
    bind('redstone_lit', 'color.bg.plugin.functiongraph.edge.jump.conditional.highlight')
    bind('text', 'color.bg.plugin.functiongraph.edge.jump.unconditional.highlight',
         'color.fg.plugin.functiongraph.label.non.picked')
    bind('match_active', 'color.bg.plugin.functiongraph.vertex.entry')
    bind('error_bg', 'color.bg.plugin.functiongraph.vertex.exit')
    bind('redstone_selected', 'color.bg.plugin.functiongraph.vertex.picked')
    bind('gold', 'color.fg.plugin.functiongraph.label.picked')
    # ANSI hue meanings are retained, including bright and dim variants.
    for variant in ('normal', 'bright', 'dim'):
        for ansi, role in {'black':'muted', 'red':'red', 'green':'green', 'yellow':'gold', 'blue':'blue', 'magenta':'purple', 'cyan':'cyan', 'white':'text'}.items():
            bind(role, f'color.fg.plugin.terminal.{variant}.{ansi}')
    font_ids = ['font.monospaced', 'font.standard', 'font.standard.bold', '[font]system.font.control',
                '[font]system.font.view', '[font]system.font.menu', 'font.listing.base', 'font.listing.header',
                'font.decompiler', 'font.byteviewer', 'font.byteviewer.header', 'font.byteviewer.status',
                'font.table.base', 'font.table.fixed.width', 'font.table.header.number', 'font.plugin.console',
                'font.plugin.scripts.text.editor', 'font.plugin.terminal', 'font.widget.tabs',
                'font.widget.tabs.selected', 'font.widget.tabs.list', 'font.plugin.tabs', 'font.plugin.tabs.list',
                'font.input.hint', 'font.task.monitor.label.message', 'font.wizard.border.title']
    for key in font_ids:
        values[key] = 'Monocraft-PLAIN-16' if key in ('font.monospaced', 'font.listing.base', 'font.decompiler', 'font.byteviewer', 'font.plugin.terminal', 'font.plugin.console') else 'Monocraft-PLAIN-14'
    mapping = {
        'icon.docking.application.16': ('creeper', 16), 'icon.docking.application.128': ('creeper', 128),
        'icon.dragon.256': ('creeper', 256), 'icon.decompiler.action.provider': ('creeper', 16),
        'icon.plugin.codebrowser.provider': ('grass', 16), 'icon.plugin.byteviewer.provider': ('ore', 16),
        'icon.plugin.functiongraph.action.provider': ('repeater', 16),
        'icon.plugin.functiongraph.action.viewer.reset': ('lever', 16),
        'icon.plugin.functiongraph.action.viewer.layout': ('comparator', 16),
        'icon.plugin.scriptmanager.provider': ('enchanting', 16),
        'icon.plugin.scriptmanager.manage': ('bookshelf', 16),
        'icon.plugin.scriptmanager.api': ('book', 16),
        'icon.plugin.datatypes.provider': ('crafting', 16),
        'icon.plugin.datatypes.archive.built.in.closed': ('book', 16),
        'icon.plugin.datatypes.archive.built.in.open': ('book', 16),
        'icon.folder.closed': ('chest', 16), 'icon.folder.open': ('chest-open', 16),
        'icon.save': ('save', 16), 'icon.search': ('search', 16), 'icon.home': ('grass', 16),
        'icon.plugin.bookmark.type.analysis': ('pickaxe', 16), 'icon.plugin.navigation.bookmark.analysis': ('pickaxe', 16)
    }
    for key, (name, size) in mapping.items():
        values[key] = f'[EXTERNAL]images/overworld-{name}-{size}.png'
    return values, roles


def build_theme():
    values, roles = theme_values()
    ids = json.loads((ROOT / 'tools/ghidra-12.2-ids.json').read_text())['ids']
    unknown = sorted(set(values) - set(ids))
    if unknown: raise ValueError('Unverified upstream IDs: ' + ', '.join(unknown))
    lines = ['name = Overworld Workbench', 'lookAndFeel = Flat Dark', 'useDarkDefaults = true',
             '', '# Generated by tools/build.py. Edit palette.json or semantic assignments there.',
             '# Ghidra 12.2. Install bundled Monocraft.ttf before importing.', '']
    lines += [f'color.overworld.{key} = {value}' for key, value in PALETTE.items()]
    for prefix in ('color', 'font', 'icon'):
        lines += ['', '# ' + prefix.upper()]
        lines += [f'{k} = {v}' for k, v in sorted(values.items()) if k.startswith(prefix) or k.startswith('[' + prefix + ']') or k.startswith('[laf.' + prefix + ']')]
    content = '\n'.join(lines) + '\n'
    (ROOT / 'theme/OverworldWorkbench.theme').write_text(content)
    (ROOT / 'theme/semantic-map.json').write_text(json.dumps(roles, indent=2) + '\n')
    # Images precede the theme so a clean import can resolve external files immediately.
    archive = ROOT / 'dist/OverworldWorkbench.theme.zip'
    archive.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
        for icon in sorted({v.removeprefix('[EXTERNAL]images/') for k, v in values.items() if k.startswith('icon.')}):
            put_zip(z, 'OverworldWorkbench.theme/images/' + icon, (ICONS / icon).read_bytes())
        put_zip(z, 'OverworldWorkbench.theme/OverworldWorkbench.theme', content.encode())
    print(f'Built {archive.relative_to(ROOT)}: {len(values)} mapped values, {sum(k.startswith("icon.") for k in values)} icon assignments')
    return archive


def put_zip(z, path, content, mode=0o644):
    info = zipfile.ZipInfo(path, (2026, 1, 1, 0, 0, 0)); info.compress_type = zipfile.ZIP_DEFLATED
    info.create_system = 3  # Unix permissions must survive extraction on Linux.
    info.external_attr = (0o100000 | mode) << 16
    z.writestr(info, content)


if __name__ == '__main__':
    build_icons()
    build_theme()
