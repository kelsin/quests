"""History record identity. Stdlib only."""

import hashlib
import json
import os
import tempfile
import uuid
from typing import NamedTuple

from .model import Quest


def record_id(card: str, slot: str, assigned_at: int) -> str:
    return hashlib.sha256(f"{card}:{slot}:{assigned_at}".encode()).hexdigest()[:32]


def _write_card(path: str, data: dict) -> None:
    directory = os.path.dirname(path) or "."
    os.makedirs(directory, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=directory, prefix=".quests-", suffix=".tmp")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            json.dump(data, f)
        os.replace(tmp, path)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise


def load_card(path: str) -> dict:
    """The SD card's identity; created (and persisted when possible) if missing or invalid."""
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        card = data["card"]
        if isinstance(card, str) and card:
            name = data.get("name")
            return {"card": card, "name": name if isinstance(name, str) else ""}
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        pass
    data = {"card": str(uuid.uuid4()), "name": ""}
    try:
        _write_card(path, data)
    except OSError:
        pass
    return data


def stamp(record: dict, slot: str, card: str, device: str) -> dict:
    return {**record, "v": 2, "card": card, "device": device,
            "id": record_id(card, slot, record["assigned_at"])}


class Entry(NamedTuple):
    id: "str | None"
    completed_at: int
    assigned_at: int
    type: str
    system: "str | None"
    game: "str | None"
    title: "str | None"
    device: str
    credited: "list[tuple[str, int]]"


def _opt_str(value) -> "str | None":
    return value if isinstance(value, str) else None


def _entry(d) -> "Entry | None":
    if not isinstance(d, dict):
        return None
    qtype, done, assigned = d.get("type"), d.get("completed_at"), d.get("assigned_at")
    if not isinstance(qtype, str) or isinstance(done, bool) or not isinstance(done, int) \
            or isinstance(assigned, bool) or not isinstance(assigned, int):
        return None
    credited = []
    raw = d.get("credited")
    for c in raw if isinstance(raw, list) else []:
        if isinstance(c, dict) and isinstance(c.get("game"), str) and isinstance(c.get("seconds"), (int, float)):
            credited.append((c["game"], int(c["seconds"])))
    return Entry(_opt_str(d.get("id")), done, assigned, qtype, _opt_str(d.get("system")),
                 _opt_str(d.get("game")), _opt_str(d.get("title")), _opt_str(d.get("device")) or "", credited)


def read_history(path: str) -> "list[Entry]":
    """Completed quests, newest first. Skips blank, corrupt and incomplete lines."""
    entries = []
    try:
        with open(path, encoding="utf-8") as f:
            for line in f:
                try:
                    entry = _entry(json.loads(line))
                except ValueError:
                    continue
                if entry:
                    entries.append(entry)
    except (OSError, UnicodeDecodeError):
        pass
    entries.sort(key=lambda e: e.completed_at, reverse=True)
    return entries


def entry_quest(e: Entry) -> Quest:
    return Quest(type=e.type, assigned_at=e.assigned_at, system=e.system, game=e.game, title=e.title)
