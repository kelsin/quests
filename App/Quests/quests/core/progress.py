"""Quest progress and crediting. Stdlib only."""

from typing import NamedTuple

from .activity import Interval
from .model import (
    COMEBACK_ABSENCE_S,
    COMEBACK_S,
    GAME_TIME_S,
    NEW_GAME_S,
    PLAY_TIME_S,
    SAMPLER_COUNT,
    SAMPLER_PER_GAME_S,
    SYSTEM_TIME_S,
    VARIETY_COUNT,
    VARIETY_PER_GAME_S,
    Quest,
    game_id,
)

_TARGETS = {"play_time": PLAY_TIME_S, "system_time": SYSTEM_TIME_S, "game_time": GAME_TIME_S}


class Progress(NamedTuple):
    done: bool
    remaining_s: "int | None"
    remaining_count: "int | None"
    credited: "dict[str, int]"


def _system(game: str) -> str:
    return game.split("/")[1] if game.count("/") >= 2 else ""


def last_played(intervals: "list[Interval]") -> "dict[str, int]":
    out: dict = {}
    for i in intervals:
        g = game_id(i.app)
        if g is not None and i.stop > out.get(g, 0):
            out[g] = i.stop
    return out


class History:
    """One pass over the intervals logged before `assigned_at`, for O(1) per-game checks."""

    def __init__(self, intervals: "list[Interval]", assigned_at: int):
        self.assigned_at = assigned_at
        self.last_stop: dict = {}
        for i in intervals:
            if i.start >= assigned_at:
                continue
            g = game_id(i.app)
            if g is not None and i.stop > self.last_stop.get(g, 0):
                self.last_stop[g] = i.stop

    def comeback_eligible(self, game: str) -> bool:
        stop = self.last_stop.get(game)
        return stop is not None and stop <= self.assigned_at - COMEBACK_ABSENCE_S

    def never_played_before(self, game: str, prior_recents) -> bool:
        return game not in prior_recents and game not in self.last_stop


def comeback_eligible(game: str, intervals, assigned_at: int) -> bool:
    return History(intervals, assigned_at).comeback_eligible(game)


def never_played_before(game: str, intervals, assigned_at: int, prior_recents) -> bool:
    return History(intervals, assigned_at).never_played_before(game, prior_recents)


def credited(quest: Quest, intervals: "list[Interval]", now: int) -> "dict[str, int]":
    per_game: dict = {}
    for i in intervals:
        g = game_id(i.app)
        if g is None or i.start < quest.assigned_at or i.start > now:
            continue
        secs = min(i.stop, now) - i.start
        if secs <= 0:
            continue
        per_game[g] = per_game.get(g, 0) + secs
    t = quest.type
    if t == "system_time":
        return {g: s for g, s in per_game.items() if _system(g) == quest.system}
    if t == "game_time":
        return {g: s for g, s in per_game.items() if g == quest.game}
    if t == "comeback":
        hist = History(intervals, quest.assigned_at)
        return {g: s for g, s in per_game.items() if hist.comeback_eligible(g)}
    if t == "new_game":
        hist = History(intervals, quest.assigned_at)
        return {g: s for g, s in per_game.items() if hist.never_played_before(g, quest.prior_recents)}
    return per_game


def evaluate(quest: Quest, intervals: "list[Interval]", now: int) -> Progress:
    cr = credited(quest, intervals, now)
    t = quest.type
    if t in _TARGETS:
        left = max(0, _TARGETS[t] - sum(cr.values()))
        return Progress(left == 0, left, None, cr)
    if t == "variety":
        left = max(0, VARIETY_COUNT - sum(1 for s in cr.values() if s >= VARIETY_PER_GAME_S))
        return Progress(left == 0, None, left, cr)
    if t == "sampler":
        systems = {_system(g) for g, s in cr.items() if s >= SAMPLER_PER_GAME_S}
        left = max(0, SAMPLER_COUNT - len(systems))
        return Progress(left == 0, None, left, cr)
    # comeback / new_game: one game must reach the threshold
    target = COMEBACK_S if t == "comeback" else NEW_GAME_S
    left = max(0, target - max(cr.values(), default=0))
    return Progress(left == 0, left, None, cr)


def finished_at(quest: Quest, intervals: "list[Interval]", now: int) -> "int | None":
    """Smallest integer t in [assigned_at, now] at which the quest is done; None if not done at now."""
    if not evaluate(quest, intervals, now).done:
        return None
    lo, hi = min(quest.assigned_at, now), now
    while lo < hi:
        mid = (lo + hi) // 2
        if evaluate(quest, intervals, mid).done:
            hi = mid
        else:
            lo = mid + 1
    return lo
