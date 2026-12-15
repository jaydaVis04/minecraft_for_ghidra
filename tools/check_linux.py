#!/usr/bin/env python3
"""Exercise Linux setup with isolated fonts and stub OS commands; no host font changes."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    results = []
    with tempfile.TemporaryDirectory(prefix='overworld linux ') as directory:
        temp = Path(directory)
        bundle = temp / 'bundle with spaces'
        for relative in ('main.sh', 'linux/setup.sh', 'assets/fonts/Monocraft.ttf',
                         'assets/fonts/OFL.txt', 'dist/OverworldWorkbench.theme.zip'):
            target = bundle / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / relative, target)
        commands = temp / 'commands'
        commands.mkdir()

        def stub(name, body):
            path = commands / name
            path.write_text('#!/bin/sh\n' + body + '\n')
            path.chmod(0o755)
            return path

        stub('uname', 'echo Linux')
        stub('fc-cache', 'printf "%s\\n" "$@" > "$OVERWORLD_TEST_CACHE"')
        launcher = stub('ghidraRun', 'printf "launched\\n" > "$OVERWORLD_TEST_LAUNCH"')
        env = dict(os.environ, PATH=str(commands) + os.pathsep + os.environ['PATH'],
                   XDG_DATA_HOME=str(temp / 'user data'), DISPLAY=':test', WAYLAND_DISPLAY='',
                   GHIDRA_INSTALL_DIR='', OVERWORLD_TEST_CACHE=str(temp/'cache-call'),
                   OVERWORLD_TEST_LAUNCH=str(temp/'launch-call'))

        def run(script='main.sh', *args, changes=None, success=True):
            active = env | (changes or {})
            result = subprocess.run(['sh', str(bundle/script), *args], env=active,
                                    cwd=temp, capture_output=True, text=True, timeout=15)
            assert (result.returncode == 0) == success, result.stdout + result.stderr
            return result

        run()
        installed = temp/'user data/fonts/overworld-workbench/Monocraft.ttf'
        assert installed.read_bytes() == (ROOT/'assets/fonts/Monocraft.ttf').read_bytes()
        assert (temp/'cache-call').read_text().splitlines() == ['-f', str(installed.parent)]
        assert (temp/'launch-call').read_text() == 'launched\n'
        results.append('Default main.sh: PATH discovery, font bytes, cache refresh, launch, paths with spaces')

        install = temp/'Ghidra install with spaces'
        install.mkdir()
        shutil.copy2(launcher, install/'ghidraRun')
        run('main.sh', '--ghidra', str(install))
        run('main.sh', '--ghidra', str(install/'ghidraRun'))
        run(changes={'GHIDRA_INSTALL_DIR': str(install)})
        run('main.sh', '--ghidra', str(install), changes={'GHIDRA_INSTALL_DIR': '/missing'})
        results.append('Explicit directory/file and environment discovery; explicit path takes precedence')

        (temp/'launch-call').unlink()
        run('linux/setup.sh', changes={'DISPLAY': '', 'WAYLAND_DISPLAY': ''})
        assert not (temp/'launch-call').exists()
        run(changes={'DISPLAY': '', 'WAYLAND_DISPLAY': ''}, success=False)
        run('main.sh', '--ghidra', '/missing', success=False)
        run('main.sh', '--ghidra', success=False)
        run('main.sh', '--unknown', success=False)
        run(changes={'XDG_DATA_HOME': 'relative/path'}, success=False)
        assert not (temp/'launch-call').exists()
        results.append('Setup-only is repeatable without a display; invalid paths/options/display fail clearly')

        stub('uname', 'echo Darwin')
        run(success=False)
        run('main.sh', '--help')
        results.append('Non-Linux execution is rejected; help works on every platform')

    report = {'status': 'passed', 'method': 'POSIX shell integration tests with stub Linux/Fontconfig/Ghidra commands',
              'host': os.uname().sysname, 'native_linux_desktop_tested': False, 'checks': results}
    (ROOT/'validation/linux-check.json').write_text(json.dumps(report, indent=2) + '\n')
    print('\n'.join('PASS: ' + check for check in results))


if __name__ == '__main__':
    main()
