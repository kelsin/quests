#!/bin/sh
# Usage: make-sdcard.sh <spruce-checkout> <out-dir>
# Builds a minimal SD-card tree for desktop.py: App/PyUI and Saves are symlinks
# (desktop.py treats the card as read-only), Themes is a copy (PyUI may convert
# themes in place for unusual --res), App/Quests is a symlink to this repo.
# <out-dir> is deleted and rebuilt, so it must be empty, absent, or a card this
# script built earlier (marked by .spruce-quests-sdcard).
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

marker=.spruce-quests-sdcard
mkdir -p "$out"
out=$(cd "$out" && pwd)

case "$out/" in
    "$spruce"/* )
        echo "error: out-dir $out is inside the spruce checkout $spruce" >&2
        exit 1
        ;;
esac
case "$spruce/" in
    "$out"/* )
        echo "error: spruce checkout $spruce is inside (or equal to) out-dir $out" >&2
        exit 1
        ;;
esac
if [ -n "$(find "$out" -mindepth 1 -maxdepth 1)" ] && [ ! -f "$out/$marker" ]; then
    echo "error: $out is not empty and was not built by make-sdcard.sh; refusing to delete it" >&2
    exit 1
fi

# Empty it without removing the directory itself.
find "$out" -mindepth 1 -maxdepth 1 -exec rm -rf {} +
touch "$out/$marker"
mkdir -p "$out/App"

ln -s "$spruce/App/PyUI" "$out/App/PyUI"
cp -R "$spruce/Themes" "$out/Themes"
ln -s "$spruce/Saves" "$out/Saves"
ln -s "$repo/App/Quests" "$out/App/Quests"
