"""Quest assignment. Stdlib only."""

import random

from .activity import Interval
from .model import BONUS_TYPES, MIN_SYSTEM_GAMES, Game, Quest, game_id
from .progress import comeback_eligible, never_played_before


def _pick(rng: random.Random, options: list, previous_value, key=lambda x: x):
    """Random choice from options, avoiding previous_value when another exists."""
    others = [o for o in options if key(o) != previous_value]
    return rng.choice(others or options)


def _game_quest(qtype: str, g: Game, now: int, **kw) -> Quest:
    return Quest(
        type=qtype, assigned_at=now, system=g.system, system_label=g.system_label,
        game=g.game, title=g.title, **kw,
    )


def _bonus_type(catalog, intervals, recents, now, rng, previous):
    prior = _prior(intervals, recents)
    eligible = []
    for t in BONUS_TYPES:
        if t == "variety":
            ok = len(catalog) >= 3
        elif t == "sampler":
            ok = len({g.system for g in catalog}) >= 3
        elif t == "comeback":
            ok = any(comeback_eligible(g.game, intervals, now) for g in catalog)
        else:
            ok = any(never_played_before(g.game, intervals, now, prior) for g in catalog)
        if ok:
            eligible.append(t)
    if not eligible:
        return None, prior
    return _pick(rng, eligible, previous.type if previous else None), prior


def _prior(intervals, recents) -> frozenset:
    logged = {game_id(i.app) for i in intervals}
    return frozenset(r for r in (game_id(x) or x for x in recents) if r not in logged)


def assign(
    slot: str,
    catalog: "list[Game]",
    intervals: "list[Interval]",
    recents: "frozenset[str]",
    now: int,
    rng: random.Random,
    previous: "Quest | None" = None,
) -> "Quest | None":
    if not catalog:
        return None
    catalog = sorted(catalog)
    if slot == "play_time":
        return Quest(type="play_time", assigned_at=now)
    if slot == "system_time":
        by_system: dict = {}
        for g in catalog:
            by_system.setdefault(g.system, []).append(g)
        systems = sorted(s for s, gs in by_system.items() if len(gs) >= MIN_SYSTEM_GAMES)
        if not systems:
            return None
        s = _pick(rng, systems, previous.system if previous else None)
        return Quest(
            type="system_time", assigned_at=now, system=s, system_label=by_system[s][0].system_label
        )
    if slot == "game_time":
        g = _pick(rng, catalog, previous.game if previous else None, key=lambda x: x.game)
        return _game_quest("game_time", g, now)
    if slot == "bonus":
        qtype, prior = _bonus_type(catalog, intervals, recents, now, rng, previous)
        if qtype is None:
            return None
        if qtype == "new_game":
            return Quest(type=qtype, assigned_at=now, prior_recents=tuple(sorted(prior)))
        return Quest(type=qtype, assigned_at=now)
    raise ValueError(f"unknown slot: {slot!r}")
