#!/usr/bin/env python3
"""Bundle the theme separately from fonts/art, which Ghidra's theme importer cannot install."""
import hashlib
import json
import zipfile
from build import ROOT, put_zip

report = json.loads((ROOT / 'validation/report.json').read_text())
theme = ROOT / 'dist/OverworldWorkbench.theme.zip'
assert hashlib.sha256(theme.read_bytes()).hexdigest() == report['theme_zip_sha256'], 'Run validation on the current theme first'
files = [ROOT/'README.md', ROOT/'MINECRAFT_GHIDRA_THEME_SPEC.md', ROOT/'main.sh', theme,
         ROOT/'previews/theme-preview.png', ROOT/'previews/listing-skin-preview.png', ROOT/'previews/redstone-graph-preview.png',
         ROOT/'previews/enchanting-script-manager-preview.png']
for directory in ('assets/fonts', 'assets/backgrounds', 'assets/icons', 'ghidra_scripts', 'extension', 'theme', 'tools', 'linux', 'validation'):
    files += sorted((ROOT/directory).rglob('*'))
destination = ROOT / 'dist/OverworldWorkbench-bundle.zip'
with zipfile.ZipFile(destination, 'w', zipfile.ZIP_DEFLATED) as archive:
    for path in files:
        if path.is_file() and '__pycache__' not in path.parts and path.suffix not in ('.class', '.log'):
            put_zip(archive, 'OverworldWorkbench/' + path.relative_to(ROOT).as_posix(), path.read_bytes(),
                    mode=0o755 if path.suffix == '.sh' else 0o644)
print(f'Packaged {destination.relative_to(ROOT)} ({destination.stat().st_size:,} bytes)')
