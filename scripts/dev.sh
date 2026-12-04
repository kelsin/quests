#!/bin/sh
# Usage: dev.sh [spruce-checkout=~/src/spruceOS [desktop.py args...]]
# desktop.py args are only forwarded after the checkout path, e.g.
#   dev.sh ~/src/spruceOS --res 1280x720
set -eu

repo=$(cd "$(dirname "$0")/.." && pwd)
spruce=${1:-$HOME/src/spruceOS}
[ $# -gt 0 ] && shift

"$repo/scripts/make-sdcard.sh" "$spruce" "$repo/.scratch/dev/sd"
mkdir -p "$repo/.scratch/dev/data"
cd "$repo"
exec uv run python "$spruce/App/PyUI/main-ui/desktop.py" \
    --sdcard "$repo/.scratch/dev/sd" --data "$repo/.scratch/dev/data" "$@"
