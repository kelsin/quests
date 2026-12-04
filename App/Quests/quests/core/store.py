"""State and history persistence. Stdlib only. Never raises on bad input files."""

import json
import os
import tempfile

from .model import SLOTS, Quest


def load_state(path: str) -> dict[str, Quest]:
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        raw = data["slots"]
        if not isinstance(raw, dict):
            return {}
    except (OSError, ValueError, KeyError, TypeError):
        return {}
    slots = {}
    for slot, d in raw.items():
        if slot not in SLOTS:
            continue
        try:
            slots[slot] = Quest.from_json(d)
        except ValueError:
            continue
    return slots


def save_state(path: str, slots: dict[str, Quest]) -> None:
    directory = os.path.dirname(path) or "."
    os.makedirs(directory, exist_ok=True)
    payload = {"version": 1, "slots": {s: q.to_json() for s, q in slots.items()}}
    fd, tmp = tempfile.mkstemp(dir=directory, prefix=".quests-", suffix=".tmp")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            json.dump(payload, f)
            f.flush()
            os.fsync(f.fileno())
        os.replace(tmp, path)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise


def append_history(path: str, record: dict) -> None:
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "a", encoding="utf-8") as f:
        f.write(json.dumps(record) + "\n")
