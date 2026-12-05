"""Quest assignment. Stdlib only."""

import random

from .activity import Interval
from .model import BONUS_TYPES, MIN_SYSTEM_GAMES, SLOTS, Game, Quest, game_id
from .rules import SAMPLER_COUNT, VARIETY_COUNT
from .progress import History


def _avoiding(options: list, previous_value) -> list:
    """options without previous_value, unless that leaves nothing."""
    others = [o for o in options if o != previous_value]
    return others or options


def _game_quest(qtype: str, g: Game, now: int, **kw) -> Quest:
    return Quest(
        type=qtype, assigned_at=now, system=g.system, system_label=g.system_label,
        game=g.game, title=g.title, **kw,
    )


def _eligible_bonus(catalog, intervals, recents, now) -> list:
    prior_ = prior(intervals, recents)
    hist = History(intervals, now)
    eligible = []
    for t in BONUS_TYPES:
        if t == "variety":
            ok = len(catalog) >= VARIETY_COUNT
        elif t == "sampler":
            ok = len({g.system for g in catalog}) >= SAMPLER_COUNT
        elif t == "comeback":
            ok = any(hist.comeback_eligible(g.game) for g in catalog)
        else:
            ok = any(hist.never_played_before(g.game, prior_) for g in catalog)
        if ok:
            eligible.append(t)
    return eligible


def prior(intervals, recents) -> frozenset:
    logged = {game_id(i.app) for i in intervals}
    return frozenset(r for r in (game_id(x) or x for x in recents) if r not in logged)


def choices(
    slot: str,
    catalog: "list[Game]",
    intervals: "list[Interval]",
    recents: "frozenset[str]",
    now: int,
    previous: "Quest | None" = None,
) -> "list[str]":
    """The values assign() picks from, after the avoid-previous filter."""
    if slot not in SLOTS:
        raise ValueError(f"unknown slot: {slot!r}")
    if not catalog:
        return []
    catalog = sorted(catalog)
    if slot == "play_time":
        return ["play_time"]
    if slot == "system_time":
        counts: dict = {}
        for g in catalog:
            counts[g.system] = counts.get(g.system, 0) + 1
        systems = sorted(s for s, n in counts.items() if n >= MIN_SYSTEM_GAMES)
        return _avoiding(systems, previous.system if previous else None)
    if slot == "game_time":
        return _avoiding([g.game for g in catalog], previous.game if previous else None)
    return _avoiding(
        _eligible_bonus(catalog, intervals, recents, now), previous.type if previous else None
    )


def assign(
    slot: str,
    catalog: "list[Game]",
    intervals: "list[Interval]",
    recents: "frozenset[str]",
    now: int,
    rng: random.Random,
    previous: "Quest | None" = None,
) -> "Quest | None":
    opts = choices(slot, catalog, intervals, recents, now, previous)
    if not opts:
        return None
    pick = rng.choice(opts)
    if slot == "play_time":
        return Quest(type="play_time", assigned_at=now)
    catalog = sorted(catalog)
    if slot == "system_time":
        label = next(g.system_label for g in catalog if g.system == pick)
        return Quest(type="system_time", assigned_at=now, system=pick, system_label=label)
    if slot == "game_time":
        return _game_quest("game_time", next(g for g in catalog if g.game == pick), now)
    if pick == "new_game":
        return Quest(
            type=pick, assigned_at=now, prior_recents=tuple(sorted(prior(intervals, recents)))
        )
    return Quest(type=pick, assigned_at=now)
