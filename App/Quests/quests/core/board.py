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
from .progress import Progress, evaluate, finished_at
from .strings import Strings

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


def _record(quest: Quest, progress: Progress, finished: int) -> dict:
    return {
        "type": quest.type,
        "system": quest.system,
        "game": quest.game,
        "title": quest.title,
        "assigned_at": quest.assigned_at,
        "completed_at": finished,
        "target": _target(quest),
        "credited": [
            {"game": g, "system": g.split("/")[1] if g.count("/") >= 2 else "", "seconds": s}
            for g, s in sorted(progress.credited.items())
        ],
    }


def _named_system(quest: Quest) -> "str | None":
    if quest.type == "system_time":
        return quest.system
    if quest.game and quest.game.count("/") >= 2:
        return quest.game.split("/")[1]
    return quest.system


def refresh(
    slots: "dict[str, Quest]",
    intervals,
    catalog_fn: "Callable[[], list[Game]]",
    recents_fn: "Callable[[], frozenset[str]]",
    now: int,
    rng,
    systems_fn: "Callable[[frozenset], list[Game]] | None" = None,
) -> "tuple[dict[str, Quest], list[Completion]]":
    """systems_fn(names) lists only the games in those systems; it keeps the vanished-quest
    check from scanning the whole library. Without it that check filters catalog_fn()."""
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
            completions.append(Completion(slot, quest, progress, _record(quest, progress, finished_at(quest, intervals, now))))
            replacement = new(slot, quest)
            if replacement is not None:
                out[slot] = replacement
        else:
            out[slot] = quest

    kept = {s for s in out if out[s] is slots.get(s)}
    named = {s: _named_system(out[s]) for s in kept if out[s].type in ("game_time", "system_time")}
    if named:
        names = frozenset(n for n in named.values() if n)
        listing = systems_fn(names) if systems_fn else [g for g in catalog() if g.system in names]
        # An unreadable card lists nothing; that must not look like every quest vanishing.
        if not listing and not catalog():
            kept = set()
        ids = {g.game for g in listing}
        per_system: dict = {}
        for g in listing:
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


class Ref(NamedTuple):
    key: str
    args: dict


def describe_refs(quest: Quest, progress: Progress) -> "tuple[Ref, Ref]":
    t = quest.type
    if t == "variety":
        title = Ref("questVariety", {"count": VARIETY_COUNT, "mins": VARIETY_PER_GAME_S // 60})
    elif t == "sampler":
        title = Ref("questSampler", {"count": SAMPLER_COUNT, "mins": SAMPLER_PER_GAME_S // 60})
    else:
        mins = _minutes(_TIME_TARGETS[t])
        if t == "play_time":
            title = Ref("questPlayTime", {"mins": mins})
        elif t == "system_time":
            title = Ref("questSystemTime", {"mins": mins, "system": quest.system_label or quest.system})
        elif t == "game_time":
            title = Ref("questGameTime", {"title": quest.title, "mins": mins})
        elif t == "comeback":
            title = Ref("questComeback", {"days": COMEBACK_ABSENCE_S // 86400, "mins": mins})
        else:
            title = Ref("questNewGame", {"mins": mins})
    if progress.done:
        return title, Ref("done", {})
    if progress.remaining_count is not None:
        count = progress.remaining_count
        noun = "game" if t == "variety" else "system"
        key = f"{noun}Left" if count == 1 else f"{noun}sLeft"
        return title, Ref(key, {"count": count})
    return title, Ref("minLeft", {"mins": _minutes(progress.remaining_s or 0)})


def describe(quest: Quest, progress: Progress, strings: "Strings | None" = None) -> "tuple[str, str]":
    strings = strings or Strings.english(Strings.DEFAULT_DIR)
    title, status = describe_refs(quest, progress)
    return strings.get(title.key, **title.args), strings.get(status.key, **status.args)
