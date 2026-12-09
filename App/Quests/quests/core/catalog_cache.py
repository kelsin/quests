"""On-disk cache of the game catalog, one entry per ROM system. Stdlib only.

An entry is {"sig": <signature of the system's folders>, "games": [[game, system, title,
system_label, rom_path], ...]}. The signature changes when a file or folder is added,
removed or renamed anywhere under the system's folders, so a stale entry is rebuilt.
"""

import hashlib
import json
import os
import tempfile

VERSION = 1


def signature(paths: "list[str]") -> str:
    """Hash of the path and mtime of every directory under `paths`."""
    h = hashlib.sha1()
    for root in paths:
        for dirpath, _dirs, _files in os.walk(root):
            try:
                mtime = os.stat(dirpath).st_mtime_ns
            except OSError:
                mtime = 0
            h.update(f"{dirpath}\0{mtime}\n".encode("utf-8", errors="replace"))
        h.update(f"end\0{root}\n".encode("utf-8", errors="replace"))
    return h.hexdigest()


def _valid(entry) -> bool:
    if not isinstance(entry, dict) or not isinstance(entry.get("sig"), str):
        return False
    games = entry.get("games")
    return isinstance(games, list) and all(
        isinstance(row, list) and len(row) == 5 and all(isinstance(x, str) for x in row) for row in games
    )


def load_cache(path: str) -> dict:
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        if data["version"] != VERSION or not isinstance(data["systems"], dict):
            return {}
    except (OSError, ValueError, KeyError, TypeError):
        return {}
    return {k: v for k, v in data["systems"].items() if _valid(v)}


def save_cache(path: str, entries: dict) -> None:
    directory = os.path.dirname(path) or "."
    os.makedirs(directory, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=directory, prefix=".quests-", suffix=".tmp")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            json.dump({"version": VERSION, "systems": entries}, f)
        os.replace(tmp, path)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise
