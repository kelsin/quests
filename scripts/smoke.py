"""Run the Quests app headless under PyUI's desktop.py and check it works.

Usage: uv run python scripts/smoke.py --spruce <checkout> [--work <dir>]
"""

import argparse
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageChops

REPO = Path(__file__).resolve().parent.parent
SCRIPT = (
    "right,right,a,wait:6,shot:apps,down,down,a,wait:6,shot:quests,b,wait:6,shot:back"
)
WORK_MARKER = ".spruce-quests-smoke"
TOP_BAR = 60  # rows holding the clock, which changes between shots


def fail(reason):
    print(f"SMOKE FAIL: {reason}")
    sys.exit(1)


def same_below_bar(a, b):
    ia = Image.open(a).convert("RGB")
    ib = Image.open(b).convert("RGB")
    if ia.size != ib.size:
        return False
    box = (0, TOP_BAR, ia.width, ia.height)
    return ImageChops.difference(ia.crop(box), ib.crop(box)).getbbox() is None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--spruce", required=True, type=Path)
    parser.add_argument("--work", type=Path, default=REPO / ".scratch" / "smoke")
    args = parser.parse_args()

    spruce = args.spruce.expanduser().resolve()
    work = args.work.resolve()
    if work.exists() and not work.is_dir():
        fail(f"{work} exists and is not a directory")
    if work.exists() and any(work.iterdir()) and not (work / WORK_MARKER).exists():
        fail(f"{work} is not empty and was not created by smoke.py; refusing to delete it")
    shutil.rmtree(work, ignore_errors=True)
    work.mkdir(parents=True)
    (work / WORK_MARKER).touch()

    sd, data, shots = work / "sd", work / "data", work / "shots"
    subprocess.run(
        [str(REPO / "scripts" / "make-sdcard.sh"), str(spruce), str(sd)], check=True
    )

    # Verbose logging so the INFO markers reach pyui.log.
    config = json.loads((spruce / "Saves/spruce/spruce-config.json").read_text())
    config["menuOptions"]["System Settings"]["verbosePyuiLogging"]["selected"] = "True"
    config_out = data / "Saves/spruce/spruce-config.json"
    config_out.parent.mkdir(parents=True)
    config_out.write_text(json.dumps(config, indent=2))

    try:
        result = subprocess.run(
            [
                sys.executable,
                str(spruce / "App/PyUI/main-ui/desktop.py"),
                "--headless",
                "--res", "640x480",
                "--sdcard", str(sd),
                "--data", str(data),
                "--out", str(shots),
                "--script", SCRIPT,
            ],
            timeout=180,
        )
    except subprocess.TimeoutExpired:
        fail("desktop.py timed out after 180s")
    if result.returncode != 0:
        fail(f"desktop.py exited with {result.returncode}")

    pngs = {name: shots / f"{name}.png" for name in ("apps", "quests", "back")}
    for name, path in pngs.items():
        if not path.is_file():
            fail(f"missing screenshot {path}")

    log_path = data / "logs" / "pyui.log"
    log = log_path.read_text(errors="replace") if log_path.is_file() else ""
    failed = re.search(r"^.*App quests\.app:run in .* failed.*$", log, re.M)
    if failed:
        fail(f"app failed: {failed.group(0)}")
    for marker in ("Quests: opened", "Quests: closed"):
        if marker not in log:
            fail(f"{log_path} lacks {marker!r}")

    if same_below_bar(pngs["quests"], pngs["apps"]):
        fail("quests.png is identical to apps.png below the top bar")
    # PyUI keeps the selection on Quests when returning, so back.png can't be
    # compared to apps.png; it must at least have left the Quests screen.
    if same_below_bar(pngs["back"], pngs["quests"]):
        fail("back.png is identical to quests.png: B did not leave the app")

    print("SMOKE OK")


if __name__ == "__main__":
    main()
