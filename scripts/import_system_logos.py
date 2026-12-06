"""Copy ES-DE's Linear theme system logos into the Android app's assets.

Usage: import_system_logos.py <es-de checkout> [--out DIR] [--check]

<es-de checkout> is the root of a checkout of https://gitlab.com/es-de/emulationstation-de
(only themes/linear-es-de/system/logos is read). --check exits 1 if --out differs from what
the checkout would produce.
"""

import argparse
import filecmp
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "android" / "app" / "src" / "main" / "assets"
DEFAULT_OUT = ASSETS / "logos"
SYSTEMS = ASSETS / "esde-systems.json"
REPO_URL = "https://gitlab.com/es-de/emulationstation-de"
LOGOS_DIR = "themes/linear-es-de/system/logos"

# System `name` -> one-line reason the logo is not redistributed. Linear's CREDITS.md only credits
# ESonline (the theme's base) and the carousel icons, and its LICENSE is MIT for the whole theme,
# so no logo is excluded.
EXCLUDED: dict[str, str] = {}


def source_md(commit: str, excluded: dict[str, str]) -> str:
    lines = [
        "# System logos",
        "",
        "Copied from ES-DE's Linear theme by `scripts/import_system_logos.py`.",
        "",
        f"- Repository: {REPO_URL}",
        f"- Path: `{LOGOS_DIR}`",
        f"- Commit: `{commit}`",
        "- License: MIT (Copyright Northwestern Software AB, Leon Styhre, Weestuarty); see the",
        "  theme's LICENSE and CREDITS.md",
        "",
        "Each logo is `<system name>.svg` in the theme, stored here as `<folder>.svg`.",
    ]
    if excluded:
        lines += ["", "Excluded:", ""]
        lines += [f"- `{name}`: {reason}" for name, reason in sorted(excluded.items())]
    return "\n".join(lines) + "\n"


def build(checkout: Path, table: dict, out: Path, commit: str, excluded: dict[str, str]) -> None:
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    logos = checkout / LOGOS_DIR
    for folder, system in sorted(table["systems"].items()):
        if system["name"] in excluded:
            continue
        src = logos / f"{system['name']}.svg"
        if src.is_file():
            shutil.copyfile(src, out / f"{folder}.svg")
    (out / "SOURCE.md").write_text(source_md(commit, excluded), encoding="utf-8")


def differs(checkout: Path, table: dict, out: Path, commit: str, excluded: dict[str, str]) -> bool:
    with tempfile.TemporaryDirectory() as tmp:
        fresh = Path(tmp) / "logos"
        build(checkout, table, fresh, commit, excluded)
        if not out.is_dir():
            return True
        cmp = filecmp.dircmp(fresh, out)
        _, mismatch, errors = filecmp.cmpfiles(fresh, out, cmp.common_files, shallow=False)
        return bool(cmp.left_only or cmp.right_only or cmp.common_dirs or mismatch or errors)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("checkout", type=Path)
    ap.add_argument("--out", type=Path, default=DEFAULT_OUT)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    table = json.loads(SYSTEMS.read_text(encoding="utf-8"))
    commit = subprocess.run(
        ["git", "-C", str(args.checkout), "rev-parse", "HEAD"],
        capture_output=True, text=True, check=True,
    ).stdout.strip()
    if args.check:
        if differs(args.checkout, table, args.out, commit, EXCLUDED):
            sys.exit(f"{args.out} differs from the checkout; rerun without --check")
        return
    build(args.checkout, table, args.out, commit, EXCLUDED)


if __name__ == "__main__":
    main()
