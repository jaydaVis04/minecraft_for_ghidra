#!/usr/bin/env python3
"""Compile and load using an installed Ghidra; keep all application state temporary."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import platform
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--ghidra', type=Path, required=True, help='Installation containing Ghidra/ and ghidraRun')
    parser.add_argument('--java-home', type=Path, required=True, help='JDK supported by that Ghidra release')
    parser.add_argument('--gui', action='store_true', help='Also open a temporary CodeBrowser and test the background panel')
    args = parser.parse_args()
    jars = sorted(args.ghidra.resolve().joinpath('Ghidra').rglob('*.jar'))
    if not jars:
        parser.error('No Ghidra JARs found under --ghidra')
    output = []
    with tempfile.TemporaryDirectory(prefix='overworld-runtime-') as directory:
        temp = Path(directory)
        classes = temp/'classes'
        classes.mkdir()
        classpath = os.pathsep.join(map(str, [classes, *jars]))
        compile_result = subprocess.run([str(args.java_home/'bin/javac'), '-proc:none', '-cp', classpath,
                         '-d', str(classes), str(ROOT/'ghidra_scripts/OpenOverworldWorkbench.java'),
                         str(ROOT/'ghidra_scripts/ToggleMinecraftListingSkin.java'), str(ROOT/'ghidra_scripts/OpenOverworldWelcome.java'), str(ROOT/'tools/ListingSkinCheck.java'),
                         str(ROOT/'tools/GhidraRuntimeCheck.java')], capture_output=True, text=True, timeout=90)
        output.append(compile_result.stdout + compile_result.stderr)
        status = compile_result.returncode
        if status == 0:
            output.append('PASS: background and Listing skin scripts and runtime harness compiled against installed Ghidra\n')
            command = [str(args.java_home/'bin/java'), '-Djava.awt.headless=' + str(not args.gui).lower(),
                       '-Dapplication.settingsdir=' + str(temp/'settings'),
                       '-Dapplication.cachedir=' + str(temp/'cache'),
                       '-Dapplication.tempdir=' + str(temp/'tmp'),
                       '-cp', classpath, 'GhidraRuntimeCheck', str(args.ghidra.resolve()), str(ROOT), str(temp)]
            if args.gui: command.append('--gui')
            try:
                result = subprocess.run(command, capture_output=True, text=True, timeout=150)
                status = result.returncode
                output.append(result.stdout + result.stderr)
            except subprocess.TimeoutExpired as error:
                status = 124
                output.append('Runtime check timed out after 150 seconds.\n')
                for partial in (error.stdout, error.stderr):
                    if partial: output.append(partial.decode(errors='replace') if isinstance(partial, bytes) else partial)
        log = '\n'.join(output)
        name = 'runtime-gui' if args.gui else 'runtime-check'
        (ROOT/f'validation/{name}.log').write_text(log)
        report = {'status': 'passed' if status == 0 else 'failed', 'host': platform.system(),
                  'exit_code': status,
                  'gui_test_requested': args.gui, 'checks': [line for line in log.splitlines() if line.startswith('PASS:')],
                  'theme_zip_sha256': hashlib.sha256((ROOT/'dist/OverworldWorkbench.theme.zip').read_bytes()).hexdigest()}
        (ROOT/f'validation/{name}.json').write_text(json.dumps(report, indent=2) + '\n')
        print(log)
        raise SystemExit(status)


if __name__ == '__main__': main()
