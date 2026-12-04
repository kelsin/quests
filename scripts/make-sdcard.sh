#!/bin/sh
# Usage: make-sdcard.sh <spruce-checkout> <out-dir>
# Builds a minimal SD-card tree of symlinks for desktop.py.
set -eu

if [ $# -ne 2 ]; then
    echo "usage: $0 <spruce-checkout> <out-dir>" >&2
    exit 2
fi

repo=$(cd "$(dirname "$0")/.." && pwd)
spruce=$(cd "$1" && pwd)
out=$2

if [ ! -f "$spruce/App/PyUI/main-ui/desktop.py" ]; then
    echo "error: $spruce/App/PyUI/main-ui/desktop.py not found; is $spruce a spruceOS checkout?" >&2
    exit 1
fi

rm -rf "$out"
mkdir -p "$out/App"
out=$(cd "$out" && pwd)

ln -s "$spruce/App/PyUI" "$out/App/PyUI"
ln -s "$spruce/Themes" "$out/Themes"
ln -s "$spruce/Saves" "$out/Saves"
ln -s "$repo/App/Quests" "$out/App/Quests"
