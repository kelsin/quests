"""Game suggestions for quests. Stdlib only."""

from typing import NamedTuple

from .model import SAMPLER_PER_GAME_S, VARIETY_PER_GAME_S, Game, Quest
from .progress import History, _system, credited, last_played


class Suggestion(NamedTuple):
    game: Game
    launch_now: bool


def _in_progress(quest, cr, catalog, recent, exclude):
    """Catalog game closest to completion among credited games, or None."""
    t = quest.type
    if t == "sampler":
        done = {_system(g) for g, s in cr.items() if s >= SAMPLER_PER_GAME_S}
        pool = {g: s for g, s in cr.items() if _system(g) not in done and s < SAMPLER_PER_GAME_S}
    elif t in ("variety", "comeback", "new_game"):
        cap = VARIETY_PER_GAME_S if t == "variety" else None
        pool = {g: s for g, s in cr.items() if cap is None or s < cap}
    else:
        pool = cr
    by_id = {x.game: x for x in catalog}
    best = [g for g in pool if g in by_id and g not in exclude]
    if not best:
        return None
    return by_id[max(best, key=lambda g: (pool[g], recent.get(g, 0)))]


def _candidates(quest, cr, intervals, catalog):
    t = quest.type
    if t == "play_time":
        return list(catalog)
    if t == "system_time":
        return [x for x in catalog if x.system == quest.system]
    if t == "game_time":
        return [x for x in catalog if x.game == quest.game]
    if t == "variety":
        return [x for x in catalog if cr.get(x.game, 0) < VARIETY_PER_GAME_S]
    if t == "sampler":
        done = {_system(g) for g, s in cr.items() if s >= SAMPLER_PER_GAME_S}
        return [x for x in catalog if _system(x.game) not in done]
    hist = History(intervals, quest.assigned_at)
    if t == "comeback":
        return [x for x in catalog if hist.comeback_eligible(x.game)]
    return [x for x in catalog if hist.never_played_before(x.game, quest.prior_recents)]


class Choices(NamedTuple):
    in_progress: "Game | None"
    candidates: "list[Game]"


def choices(
    quest: Quest,
    intervals,
    catalog: "list[Game]",
    now: int,
    exclude: frozenset = frozenset(),
) -> Choices:
    """The deterministic part of suggest(): the in-progress game, else the pool to draw from."""
    cr = credited(quest, intervals, now)
    in_progress = _in_progress(quest, cr, catalog, last_played(intervals), exclude)
    cands = [x for x in _candidates(quest, cr, intervals, catalog) if x.game not in exclude]
    return Choices(in_progress, cands)


def suggest(
    quest: Quest,
    intervals,
    catalog: "list[Game]",
    now: int,
    rng,
    exclude: frozenset = frozenset(),
) -> "Suggestion | None":
    in_progress, cands = choices(quest, intervals, catalog, now, exclude)
    if in_progress is not None:
        return Suggestion(in_progress, True)
    if not cands:
        return None
    if len(cands) == 1:
        return Suggestion(cands[0], True)
    return Suggestion(rng.choice(cands), False)
