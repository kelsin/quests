import random

from quests.core.activity import Interval
from quests.core.assign import assign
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
