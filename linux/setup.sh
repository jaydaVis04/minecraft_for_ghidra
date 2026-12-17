#!/bin/sh
# Install the bundled font for the current Linux user, optionally start Ghidra.
set -eu

usage() {
    cat <<'EOF'
Usage: sh linux/setup.sh [--launch] [--ghidra /path/to/ghidra-or-ghidraRun]

Installs Monocraft in ${XDG_DATA_HOME:-$HOME/.local/share}/fonts/overworld-workbench.
Installs the Overworld startup extension and persists its CodeBrowser plugin setting.
Saves the default theme in Ghidra's own user profile. Close Ghidra before setup.
Refreshes Fontconfig. No sudo or downloads required.
--launch starts Ghidra after setup with the theme and available panel skins enabled.
Launcher selection: --ghidra, GHIDRA_INSTALL_DIR, then ghidraRun on PATH.
After this one-time setup, launch ghidraRun directly on subsequent runs.
EOF
}

launch=false
ghidra_path=${GHIDRA_INSTALL_DIR:-}
while [ "$#" -gt 0 ]; do
    case "$1" in
        --launch) launch=true; shift ;;
        --ghidra)
            [ "$#" -ge 2 ] && [ -n "$2" ] || { echo '--ghidra requires a path.' >&2; exit 2; }
            ghidra_path=$2; shift 2 ;;
        -h|--help) usage; exit 0 ;;
        *) printf 'Unknown option: %s\n' "$1" >&2; usage >&2; exit 2 ;;
    esac
done

[ "$(uname -s)" = Linux ] || { echo 'This helper is for Linux. See README.md for macOS and Windows.' >&2; exit 1; }
bundle_dir=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
font_dir=${XDG_DATA_HOME:-${HOME:?HOME must be set}/.local/share}/fonts/overworld-workbench
case "$font_dir" in
    /*) ;;
    *) echo 'XDG_DATA_HOME must be an absolute path.' >&2; exit 1 ;;
esac

for asset in assets/fonts/Monocraft.ttf assets/fonts/OFL.txt dist/OverworldWorkbench.theme.zip; do
    [ -f "$bundle_dir/$asset" ] || { printf 'Missing bundle file: %s\n' "$asset" >&2; exit 1; }
done
command -v fc-cache >/dev/null 2>&1 || {
    echo 'Install your distribution’s fontconfig package (fc-cache), then rerun this helper.' >&2
    exit 1
}

if [ -z "$ghidra_path" ]; then
    ghidra_path=$(command -v ghidraRun || true)
elif [ -d "$ghidra_path" ]; then
    ghidra_path=$ghidra_path/ghidraRun
fi
[ -n "$ghidra_path" ] && [ -f "$ghidra_path" ] && [ -x "$ghidra_path" ] || {
    echo 'Cannot find executable ghidraRun. Use --ghidra /path/to/ghidra or put ghidraRun on PATH.' >&2
    exit 1
}
if [ "$launch" = true ]; then
    if [ -z "${DISPLAY:-}" ] && [ -z "${WAYLAND_DISPLAY:-}" ]; then
        echo 'Open this helper in a graphical desktop terminal to launch Ghidra. Omit --launch for font setup only.' >&2
        exit 1
    fi
fi

mkdir -p "$font_dir"
cp "$bundle_dir/assets/fonts/Monocraft.ttf" "$font_dir/Monocraft.ttf"
cp "$bundle_dir/assets/fonts/OFL.txt" "$font_dir/OFL.txt"
fc-cache -f "$font_dir"
printf '\nMonocraft installed in: %s\n' "$font_dir"
python3 "$bundle_dir/tools/install_linux.py" "$ghidra_path"
printf 'The Overworld theme and startup skins are installed for this Ghidra profile.\n'

if [ "$launch" = true ]; then
    exec "$ghidra_path"
fi
