"""Board refresh and quest descriptions. Stdlib only."""

from typing import Callable, NamedTuple

from .assign import assign
from .model import (
    COMEBACK_ABSENCE_S,
    COMEBACK_S,
    GAME_TIME_S,
    MIN_SYSTEM_GAMES,
    NEW_GAME_S,
    PLAY_TIME_S,
    SAMPLER_COUNT,
    SAMPLER_PER_GAME_S,
    SLOTS,
    SYSTEM_TIME_S,
    VARIETY_COUNT,
    VARIETY_PER_GAME_S,
    Game,
    Quest,
)
from .progress import Progress, evaluate

_TIME_TARGETS = {
    "play_time": PLAY_TIME_S,
    "system_time": SYSTEM_TIME_S,
    "game_time": GAME_TIME_S,
    "comeback": COMEBACK_S,
    "new_game": NEW_GAME_S,
}


class Completion(NamedTuple):
    slot: str
    quest: Quest
    progress: Progress
    record: dict


def _target(quest: Quest):
    if quest.type == "variety":
        return {"count": VARIETY_COUNT, "per_game_s": VARIETY_PER_GAME_S}
    if quest.type == "sampler":
        return {"count": SAMPLER_COUNT, "per_game_s": SAMPLER_PER_GAME_S}
    return _TIME_TARGETS[quest.type]


def _record(quest: Quest, progress: Progress, now: int) -> dict:
    return {
        "type": quest.type,
        "system": quest.system,
        "game": quest.game,
        "title": quest.title,
        "assigned_at": quest.assigned_at,
        "completed_at": now,
        "target": _target(quest),
        "credited": [
            {"game": g, "system": g.split("/")[1] if g.count("/") >= 2 else "", "seconds": s}
            for g, s in sorted(progress.credited.items())
        ],
    }


def refresh(
    slots: "dict[str, Quest]",
    intervals,
    catalog_fn: "Callable[[], list[Game]]",
    recents_fn: "Callable[[], frozenset[str]]",
    now: int,
    rng,
) -> "tuple[dict[str, Quest], list[Completion]]":
    cache: dict = {}

    def catalog():
        if "c" not in cache:
            cache["c"] = catalog_fn()
        return cache["c"]

    def recents():
        if "r" not in cache:
            cache["r"] = recents_fn()
        return cache["r"]

    def new(slot, previous=None):
        return assign(slot, catalog(), intervals, recents(), now, rng, previous)

    out: dict = {}
    completions: list = []
    for slot in SLOTS:
        quest = slots.get(slot)
        if quest is None:
            continue
        progress = evaluate(quest, intervals, now)
        if progress.done:
            completions.append(Completion(slot, quest, progress, _record(quest, progress, now)))
            replacement = new(slot, quest)
            if replacement is not None:
                out[slot] = replacement
        else:
            out[slot] = quest

    kept = {s for s in out if out[s] is slots.get(s)}
    if any(out[s].type in ("game_time", "system_time") for s in kept):
        cat = catalog()
        ids = {g.game for g in cat}
        per_system: dict = {}
        for g in cat:
            per_system[g.system] = per_system.get(g.system, 0) + 1
        for slot in SLOTS:
            if slot not in kept:
                continue
            quest = out[slot]
            gone = (quest.type == "game_time" and quest.game not in ids) or (
                quest.type == "system_time" and per_system.get(quest.system, 0) < MIN_SYSTEM_GAMES
            )
            if gone:
                del out[slot]
                replacement = new(slot, quest)
                if replacement is not None:
                    out[slot] = replacement

    for slot in SLOTS:
        if slot not in out:
            replacement = new(slot)
            if replacement is not None:
                out[slot] = replacement
    return {s: out[s] for s in SLOTS if s in out}, completions


def _minutes(seconds: int) -> int:
    return -(-seconds // 60)


def _plural(n: int, noun: str) -> str:
    return f"{n} {noun}" if n == 1 else f"{n} {noun}s"


def describe(quest: Quest, progress: Progress) -> "tuple[str, str]":
    t = quest.type
    if t == "variety":
        title = f"Play {VARIETY_COUNT} games, {VARIETY_PER_GAME_S // 60} min each"
    elif t == "sampler":
        title = f"Play {SAMPLER_COUNT} systems, {SAMPLER_PER_GAME_S // 60} min each"
    else:
        mins = _minutes(_TIME_TARGETS[t])
        if t == "play_time":
            title = f"Play any game for {mins} min"
        elif t == "system_time":
            title = f"Play {mins} min of {quest.system_label or quest.system}"
        elif t == "game_time":
            title = f"Play {quest.title} for {mins} min"
        elif t == "comeback":
            title = f"Play a game you haven't in {COMEBACK_ABSENCE_S // 86400} days for {mins} min"
        else:
            title = f"Play a game you've never played for {mins} min"
    if progress.done:
        return title, "Done"
    if progress.remaining_count is not None:
        noun = "game" if t == "variety" else "system"
        return title, f"{_plural(progress.remaining_count, noun)} left"
    return title, f"{_minutes(progress.remaining_s or 0)} min left"
