"""Run the Quests app headless under PyUI's desktop.py and check it works.

Usage: uv run python scripts/smoke.py --spruce <checkout> [--work <dir>]
"""

import argparse
import json
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image, ImageChops

REPO = Path(__file__).resolve().parent.parent
# Apps > Quests, dismiss the seeded play_time completion, view the board, open that
# row's suggestion (after a look at History on X), start it (desktop.py logs "not launching" and returns, so the app
# closes itself and PyUI is back on the Apps list).
SCRIPT = (
    "right,right,a,wait:6,shot:apps,down,down,a,wait:6,a,wait:3,shot:board,"
    "x,wait:3,shot:history,b,wait:3,a,wait:6,shot:suggest,a,wait:6,shot:back"
)
# Fixture ROMs (empty files). These systems have no BIOS requirement and PyUI lists
# them as active on DESKTOP once they have ROMs (checked by spiking
# get_active_systems): GBA gets 6 games (system_time needs a system with >= 5),
# SFC and MD one each (variety/sampler want several systems).
FIXTURE_ROMS = {"GBA": ("gba", 6), "SFC": ("sfc", 1), "MD": ("md", 1)}
WORK_MARKER = ".quests-smoke"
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

    sd, data, shots, roms = work / "sd", work / "data", work / "shots", work / "Roms"
    subprocess.run(
        [str(REPO / "scripts" / "make-sdcard.sh"), str(spruce), str(sd)], check=True
    )

    # Verbose logging so the INFO markers reach pyui.log.
    config = json.loads((spruce / "Saves/spruce/spruce-config.json").read_text())
    config["menuOptions"]["System Settings"]["verbosePyuiLogging"]["selected"] = "True"
    config_out = data / "Saves/spruce/spruce-config.json"
    config_out.parent.mkdir(parents=True)
    config_out.write_text(json.dumps(config, indent=2))

    # The folder must be named Roms: game ids are the path after "Roms/".
    for system, (ext, count) in FIXTURE_ROMS.items():
        (roms / system).mkdir(parents=True)
        for n in range(1, count + 1):
            (roms / system / f"Game {system} {n}.{ext}").touch()
    # A game in a subfolder must reach the catalog: the seeded game_time quest below
    # names it and survives the app's vanished-game check only if it is found.
    (roms / "GBA" / "Sub").mkdir()
    (roms / "GBA" / "Sub" / "Game GBA Sub.gba").touch()
    SUB_GAME = "Roms/GBA/Sub/Game GBA Sub.gba"

    # A play_time quest assigned 2 h ago and a 1900 s session an hour ago: it is
    # complete when the app opens. Both files live in the work dir's data folder.
    now = int(time.time())
    quests_state = data / "Saves/quests.json"
    quests_state.write_text(json.dumps({
        "version": 1,
        "slots": {
            "play_time": {"type": "play_time", "assigned_at": now - 7200},
            "game_time": {"type": "game_time", "assigned_at": now - 7200, "system": "GBA",
                          "system_label": "Game Boy Advance", "game": SUB_GAME, "title": "Game GBA Sub"},
        },
    }))
    session = "Roms/GBA/Game GBA 1.gba"
    activity = data / "Saves/spruce/activity.jsonl"
    activity.write_text("".join(
        json.dumps({"ts": ts, "event": event, "app": session, "pid": 1}) + "\n"
        for ts, event in ((now - 3600, "START"), (now - 3600 + 1900, "STOP"))
    ))

    try:
        result = subprocess.run(
            [
                sys.executable,
                str(spruce / "App/PyUI/main-ui/desktop.py"),
                "--headless",
                "--res", "640x480",
                "--sdcard", str(sd),
                "--roms", str(roms),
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

    pngs = {name: shots / f"{name}.png" for name in ("apps", "board", "history", "suggest", "back")}
    for name, path in pngs.items():
        if not path.is_file():
            fail(f"missing screenshot {path}")

    log_path = data / "logs" / "pyui.log"
    log = log_path.read_text(errors="replace") if log_path.is_file() else ""
    failed = re.search(r"^.*App quests\.app:run in .* failed.*$", log, re.M)
    if failed:
        fail(f"app failed: {failed.group(0)}")
    for marker in (
        "Quests: opened",
        "Quests: completed play_time",
        "Quests: board 4",
        "Quests: suggest ",
        "Quests: launching ",
        "Desktop: not launching",
        "Quests: closed",
    ):
        if marker not in log:
            fail(f"{log_path} lacks {marker!r}")

    history_path = data / "Saves/quests-history.jsonl"
    history = history_path.read_text() if history_path.is_file() else ""
    lines = [line for line in history.splitlines() if line.strip()]
    if len(lines) != 1 or json.loads(lines[0]).get("type") != "play_time":
        fail(f"{history_path} should hold one play_time record, got: {history!r}")
    record = json.loads(lines[0])
    if record.get("v") != 2 or not record.get("card") or not record.get("id"):
        fail(f"history record lacks v == 2, card and id: {record!r}")

    try:
        kept = json.loads(quests_state.read_text())["slots"]["game_time"]["game"]
    except (OSError, ValueError, KeyError):
        kept = None
    if kept != SUB_GAME:
        fail(f"subfolder game was not in the catalog: game_time quest became {kept!r}")

    if same_below_bar(pngs["board"], pngs["apps"]):
        fail("board.png is identical to apps.png below the top bar")
    if same_below_bar(pngs["history"], pngs["board"]):
        fail("history.png is identical to board.png: X did not open History")
    if same_below_bar(pngs["suggest"], pngs["history"]):
        fail("suggest.png is identical to history.png: B did not return and A open a suggestion")
    # PyUI keeps the selection on Quests when returning, so back.png can't be
    # compared to apps.png; it must at least have left the Quests screens.
    if same_below_bar(pngs["back"], pngs["board"]):
        fail("back.png is identical to board.png: the app did not close after launching")

    print("SMOKE OK")


if __name__ == "__main__":
    main()
