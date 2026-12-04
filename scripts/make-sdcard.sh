#!/bin/sh
# Usage: make-sdcard.sh <spruce-checkout> <out-dir>
# Builds a minimal SD-card tree for desktop.py: App/PyUI and Emu are symlinks
# (desktop.py treats the card as read-only; Emu is only read for system configs),
# Themes and Saves are copies (PyUI may convert themes in place for unusual --res,
# and nothing may ever write through to the spruce checkout), App/Quests is a
# symlink to this repo. Emu is skipped if the checkout has none.
# <out-dir> is deleted and rebuilt, so it must be empty, absent, or a card this
# script built earlier (marked by .spruce-quests-sdcard).
set -eu

if [ $# -ne 2 ]; then
    echo "usage: $0 <spruce-checkout> <out-dir>" >&2
    exit 2
fi

repo=$(cd "$(dirname "$0")/.." && pwd)
spruce=$(cd "$1" && pwd -P)
out_arg=${2%/}

if [ ! -f "$spruce/App/PyUI/main-ui/desktop.py" ]; then
    echo "error: $spruce/App/PyUI/main-ui/desktop.py not found; is $spruce a spruceOS checkout?" >&2
    exit 1
fi

marker=.spruce-quests-sdcard
if [ -L "$out_arg" ]; then
    echo "error: out-dir $out_arg is a symlink; refusing" >&2
    exit 1
fi
if [ -d "$out_arg" ]; then
    out=$(cd "$out_arg" && pwd -P)
else
    parent=$(dirname "$out_arg")
    if [ ! -d "$parent" ]; then
        echo "error: parent of out-dir $out_arg does not exist" >&2
        exit 1
    fi
    out=$(cd "$parent" && pwd -P)/$(basename "$out_arg")
fi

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
if [ -d "$out" ] && [ -n "$(find "$out" -mindepth 1 -maxdepth 1)" ] && [ ! -f "$out/$marker" ]; then
    echo "error: $out is not empty and was not built by make-sdcard.sh; refusing to delete it" >&2
    exit 1
fi

mkdir -p "$out"
# Empty it without removing the directory itself.
find "$out" -mindepth 1 -maxdepth 1 -exec rm -rf {} +
touch "$out/$marker"
mkdir -p "$out/App"

ln -s "$spruce/App/PyUI" "$out/App/PyUI"
cp -R "$spruce/Themes" "$out/Themes"
cp -R "$spruce/Saves" "$out/Saves"
if [ -d "$spruce/Emu" ]; then
    ln -s "$spruce/Emu" "$out/Emu"
fi
ln -s "$repo/App/Quests" "$out/App/Quests"
