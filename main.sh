#!/bin/sh
# Default entry point: Linux font setup and Ghidra launch.
set -eu
bundle_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)
exec sh "$bundle_dir/linux/setup.sh" --launch "$@"
