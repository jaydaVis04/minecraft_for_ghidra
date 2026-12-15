#!/usr/bin/env python3
"""Static release checks. This does not replace importing the theme in Ghidra."""
from pathlib import Path
import hashlib
import json
import re
import struct
import zipfile
import zlib
from build import ROOT, PALETTE


def luminance(value):
    v = [int(value[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    v = [x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in v]
    return sum(a * b for a, b in zip(v, (0.2126, 0.7152, 0.0722)))


def contrast(a, b):
    values = sorted((luminance(a), luminance(b)))
    return (values[1] + 0.05) / (values[0] + 0.05)


def entries(content):
    result = {}
    for line in content.splitlines():
        if not line.strip() or line.startswith('#'): continue
        key, val = map(str.strip, line.split('=', 1))
        assert key not in result, f'Duplicate property {key}'
        result[key] = val
    return result


def png_pixels(data):
    assert data[:8] == b'\x89PNG\r\n\x1a\n', 'Not a PNG'
    width, height, depth, color = struct.unpack('>IIBB', data[16:26])
    assert depth == 8 and color == 6, 'Icons must be RGBA8'
    pos = 8; chunks = []
    while pos < len(data):
        size = struct.unpack('>I', data[pos:pos+4])[0]
        if data[pos+4:pos+8] == b'IDAT': chunks.append(data[pos+8:pos+8+size])
        pos += size + 12
    raw = zlib.decompress(b''.join(chunks))
    stride = width * 4 + 1
    assert len(raw) == stride * height
    assert all(raw[y*stride] == 0 for y in range(height)), 'Generator should use unfiltered rows'
    pixels = [tuple(raw[y*stride+1+x*4:y*stride+5+x*4]) for y in range(height) for x in range(width)]
    return width, height, pixels


def main():
    path = ROOT / 'theme/OverworldWorkbench.theme'
    values = entries(path.read_text())
    assert values['lookAndFeel'] == 'Flat Dark'
    assert values['useDarkDefaults'] == 'true'
    assert 'Look and Feel' not in values
    ids = json.loads((ROOT / 'tools/ghidra-12.2-ids.json').read_text())['ids']
    for key, value in values.items():
        assert key in ids or key.startswith('color.overworld.') or key in ('name','lookAndFeel','useDarkDefaults'), key
        if value.startswith('color.overworld.'): assert value in values, value
        if key.startswith('font.') or key.startswith('[font]'):
            assert re.fullmatch(r'Monocraft-PLAIN-(14|16)', value), value
    archive = ROOT / 'dist/OverworldWorkbench.theme.zip'
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None
        names = z.namelist()
        assert len(set(names)) == len(names)
        assert not any('..' in Path(n).parts or n.startswith('/') for n in names)
        theme_names = [n for n in names if n.endswith('.theme')]
        assert len(theme_names) == 1
        assert z.read(theme_names[0]) == path.read_bytes()
        assert names[-1] == theme_names[0], 'Icons must be available before theme parsing'
        for key, value in values.items():
            if key.startswith('icon.'):
                assert value.startswith('[EXTERNAL]images/'), value
                name = 'OverworldWorkbench.theme/' + value.removeprefix('[EXTERNAL]')
                assert name in names, name
                w, h, pixels = png_pixels(z.read(name))
                target_size = int(Path(name).stem.rsplit('-', 1)[1])
                assert w == h == target_size
                assert {p[3] for p in pixels} <= {0,255}, 'Blurred icon alpha'
                assert len(set(pixels)) <= 16, 'Icon palette drift'
    foregrounds = ('text','muted','green','grass','cyan','gold','red','purple','wood','blue')
    backgrounds = ('canvas','panel','selection','current','match','match_active','variable_highlight','error_bg',
                   'redstone_dark','redstone_selected','enchanting_obsidian')
    ratios = {f'{fg}/{bg}':round(contrast(PALETTE[fg],PALETTE[bg]),3) for fg in foregrounds for bg in backgrounds}
    failures = {key:value for key,value in ratios.items() if value < 4.5}
    assert not failures, f'Insufficient foreground contrast: {failures}'
    focus = {bg: round(contrast(PALETTE['focus'], PALETTE[bg]), 3) for bg in ('canvas','panel','raised','selection')}
    assert min(focus.values()) >= 3
    graph_prefix = 'color.bg.plugin.functiongraph.edge.'
    graph_colors = {key: PALETTE[value.removeprefix('color.overworld.')] for key, value in values.items() if key.startswith(graph_prefix)}
    assert len(graph_colors) == 6 and len(set(graph_colors.values())) == 6, 'Flow types and highlights need distinct colors'
    graph_contrast = {key: round(contrast(value, PALETTE['redstone_dark']), 3) for key, value in graph_colors.items()}
    assert min(graph_contrast.values()) >= 3, 'Redstone wires must be visible against the graph canvas'
    for asset in (ROOT/'assets/icons/export').glob('*.png'):
        width, height, pixels = png_pixels(asset.read_bytes())
        assert width == height == int(asset.stem.rsplit('-', 1)[1])
        assert len(set(pixels)) <= 16 and {p[3] for p in pixels} <= {0, 255}, asset
    font = ROOT / 'assets/fonts/Monocraft.ttf'
    assert font.read_bytes()[:4] in (b'\x00\x01\x00\x00',b'OTTO')
    provenance = json.loads((ROOT / 'assets/fonts/source.json').read_text())
    assert hashlib.sha256(font.read_bytes()).hexdigest() == provenance['sha256']
    report = {'target':'Ghidra 12.2 property manifest','status':'static checks passed; see runtime-check.json for actual importer checks',
              'mapped_properties':len(values)-3-len(PALETTE), 'archive_members':len(names),
              'minimum_text_contrast':min(ratios.values()),'focus_contrast':focus,
              'contrast_pairs':ratios, 'graph_edge_contrast':graph_contrast, 'font_sha256':provenance['sha256'],
              'theme_zip_sha256':hashlib.sha256(archive.read_bytes()).hexdigest()}
    (ROOT/'validation').mkdir(exist_ok=True)
    (ROOT/'validation/report.json').write_text(json.dumps(report,indent=2)+'\n')
    print(f'PASS: IDs, references, ZIP layout, icon dimensions/alpha/palettes, font checksum; {len(ratios)} text pairs >=4.5:1.')
    print(f'Minimum text contrast: {min(ratios.values()):.3f}:1. Runtime results are recorded separately.')


if __name__ == '__main__': main()
