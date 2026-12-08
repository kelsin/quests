"""History record identity. Stdlib only."""

import hashlib
import json
import os
import tempfile
import uuid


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
