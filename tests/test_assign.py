import random

import pytest

from quests.core.activity import Interval
from quests.core.assign import assign, choices
from quests.core.model import SLOTS, Game, Quest

NOW = 10_000_000


def games(n, system="GBA", label="Game Boy Advance"):
    return [Game(f"Roms/{system}/g{i}.gba", system, f"G{i}", label) for i in range(n)]


def run(slot, catalog, intervals=(), recents=frozenset(), seed=1, previous=None):
    return assign(slot, catalog, list(intervals), recents, NOW, random.Random(seed), previous)


def test_empty_catalog_returns_none_for_every_slot():
    for slot in SLOTS:
        assert run(slot, []) is None


def test_system_time_needs_five_games():
    assert run("system_time", games(4)) is None
    q = run("system_time", games(5))
    assert q.system == "GBA" and q.system_label == "Game Boy Advance"


def test_no_immediate_repeat_game():
    cat = games(2)
    prev = Quest(type="game_time", assigned_at=1, game=cat[0].game)
    for seed in range(20):
        assert run("game_time", cat, seed=seed, previous=prev).game == cat[1].game


def test_single_game_repeat_allowed():
    cat = games(1)
    prev = Quest(type="game_time", assigned_at=1, game=cat[0].game)
    q = run("game_time", cat, previous=prev)
    assert q.game == cat[0].game and q.title == "G0" and q.system == "GBA"
    assert q.system_label == "Game Boy Advance"


def test_bonus_avoids_previous_type():
    cat = games(3, "GBA") + games(3, "GB") + games(3, "NES")
    prev = Quest(type="variety", assigned_at=1)
    for seed in range(20):
        assert run("bonus", cat, seed=seed, previous=prev).type != "variety"


def test_bonus_only_eligible_types():
    cat = games(2)
    for seed in range(20):
        assert run("bonus", cat, seed=seed).type == "new_game"


def test_new_game_stores_prior_recents():
    cat = games(2)
    played = Interval(cat[0].game, NOW - 100, NOW - 50)
    q = run("bonus", cat, [played], frozenset({cat[0].game, "Roms/GB/zzz.gb"}))
    assert q.type == "new_game"
    assert q.prior_recents == ("Roms/GB/zzz.gb",)


def test_assigned_at_is_now():
    assert run("play_time", games(1)).assigned_at == NOW


def test_nothing_eligible_bonus_returns_none():
    cat = games(2)
    ivs = [Interval(g.game, NOW - 100, NOW - 50) for g in cat]
    assert run("bonus", cat, ivs) is None


def test_bonus_comeback_positive():
    cat = games(2)
    stale = Interval(cat[0].game, NOW - 40 * 86400, NOW - 40 * 86400 + 600)
    fresh = Interval(cat[1].game, NOW - 100, NOW - 50)
    types = {run("bonus", cat, [stale, fresh], seed=s).type for s in range(40)}
    assert types == {"comeback"}


def test_bonus_comeback_not_when_recent():
    cat = games(2)
    ivs = [Interval(g.game, NOW - 10 * 86400, NOW - 10 * 86400 + 600) for g in cat]
    assert run("bonus", cat, ivs) is None


def test_bonus_eligibility_scales():
    import time

    cat = games(3000)
    old = NOW - 60 * 86400
    ivs = [Interval(cat[i % 3000].game, old + i, old + i + 5) for i in range(5000)]
    t = time.perf_counter()
    q = run("bonus", cat, ivs)
    assert q is not None
    assert time.perf_counter() - t < 1.0


def ch(slot, catalog, previous=None):
    return choices(slot, catalog, [], frozenset(), NOW, previous)


def test_choices_system_time_lists_systems_with_five_games():
    cat = games(5) + games(1, "SFC", "Super Nintendo")
    assert ch("system_time", cat) == ["GBA"]


def test_choices_avoid_previous_game():
    cat = games(2)
    prev = Quest(type="game_time", assigned_at=1, game=cat[0].game)
    assert ch("game_time", cat, prev) == [cat[1].game]


def test_choices_single_game_keeps_previous():
    cat = games(1)
    prev = Quest(type="game_time", assigned_at=1, game=cat[0].game)
    assert ch("game_time", cat, prev) == [cat[0].game]


def test_choices_empty_catalog_is_empty():
    for slot in SLOTS:
        assert ch(slot, []) == []


def test_choices_play_time_and_unknown_slot():
    assert ch("play_time", games(1)) == ["play_time"]
    with pytest.raises(ValueError):
        ch("nope", games(1))
