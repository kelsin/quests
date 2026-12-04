"""Reader for spruce's play log.

The log is a JSON Lines file, one object per line:

    {"ts": <epoch seconds>, "event": "START" | "STOP",
     "app": "Roms/<SYSTEM>/<path>" | "App/<name>/launch.sh" | "PyUI", "pid": N}

Sleep writes a STOP and wake writes a START, so one play session may span several
intervals. A crash or battery death leaves a START with no STOP; such starts are dropped.
Stdlib only.
"""

import json
import os
from typing import NamedTuple

DEVICE_PATH = "/mnt/SDCARD/Saves/spruce/activity.jsonl"


class Interval(NamedTuple):
    app: str
    start: int
    stop: int


def _parse(line: bytes):
    try:
        obj = json.loads(line.decode("utf-8", errors="replace"))
    except ValueError:
        return None
    if not isinstance(obj, dict):
        return None
    ts, event, app = obj.get("ts"), obj.get("event"), obj.get("app")
    if isinstance(ts, bool) or not isinstance(ts, (int, float)):
        return None
    if not event or not isinstance(event, str) or not app or not isinstance(app, str):
        return None
    return ts, event, app


def read_intervals(path: "str | os.PathLike") -> "list[Interval]":
    try:
        with open(path, "rb") as f:
            data = f.read()
    except FileNotFoundError:
        return []
    events = [e for e in map(_parse, data.splitlines()) if e]
    events.sort(key=lambda e: e[0])  # stable: ties keep file order
    open_starts: dict = {}
    intervals = []
    for ts, event, app in events:
        if event == "START":
            open_starts[app] = ts
        elif event == "STOP":
            start = open_starts.pop(app, None)
            if start is not None and ts > start:
                intervals.append(Interval(app, int(start), int(ts)))
    return intervals
