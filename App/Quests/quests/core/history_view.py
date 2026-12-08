"""History rows and detail lines for display. Stdlib only."""

import os
import time

from .board import describe_refs
from .history import entry_quest, read_history
from .model import QUEST_TYPES
from .progress import evaluate


def game_name(game_id: str) -> str:
    return os.path.splitext(game_id.replace("\\", "/").rstrip("/").rsplit("/", 1)[-1])[0]


def when(ts: int) -> str:
    return time.strftime("%Y-%m-%d %H:%M", time.localtime(ts))


def minutes(seconds: int) -> int:
    """Whole minutes, but at least 1 for any play at all."""
    return max(1, seconds // 60) if seconds > 0 else 0


def history_view(history_path: str, strings) -> "tuple[list[tuple[str, str]], list[list[str]]]":
    """(rows of (title, when), detail lines per row), newest first; unknown quest types are skipped."""
    rows, details = [], []
    for e in read_history(history_path):
        if e.type not in QUEST_TYPES:
            continue
        quest = entry_quest(e)
        ref, _ = describe_refs(quest, evaluate(quest, [], e.completed_at))
        title = strings.get(ref.key, **ref.args)
        rows.append((title, when(e.completed_at)))
        lines = [title]
        if e.device:
            lines.append(e.device)
        lines.append(strings.get("historyDates", assigned=when(e.assigned_at), completed=when(e.completed_at)))
        lines += [strings.get("historyGame", title=game_name(g), mins=minutes(s)) for g, s in e.credited]
        details.append(lines)
    return rows, details
