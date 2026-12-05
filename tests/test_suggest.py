import random

from quests.core.activity import Interval
from quests.core.model import Game, Quest
from quests.core.suggest import choices, suggest

NOW = 10_000_000
ASSIGNED = 9_000_000
DAY = 86400


def g(path, title=None):
    system = path.split("/")[1]
    return Game(path, system, title or path, system)


A, B, C, D = (g("Roms/GBA/a.gba"), g("Roms/GBA/b.gba"), g("Roms/GB/c.gb"), g("Roms/NES/d.nes"))
CATALOG = [A, B, C, D]


def iv(game, secs, start=ASSIGNED + 100):
    return Interval(game.game if isinstance(game, Game) else game, start, start + secs)


def q(type, **kw):
    return Quest(type=type, assigned_at=ASSIGNED, **kw)


def rng():
    return random.Random(1)


def test_game_time_launches_now():
    s = suggest(q("game_time", game=B.game), [], CATALOG, NOW, rng())
    assert s.game == B and s.launch_now


def test_play_time_most_credited_launches_now():
    ivs = [iv(A, 100), iv(B, 500, ASSIGNED + 1000)]
    s = suggest(q("play_time"), ivs, CATALOG, NOW, rng())
    assert s.game == B and s.launch_now


def test_play_time_tie_breaks_on_recent():
    ivs = [iv(A, 300, ASSIGNED + 5000), iv(B, 300, ASSIGNED + 100)]
    s = suggest(q("play_time"), ivs, CATALOG, NOW, rng())
    assert s.game == A and s.launch_now


def test_play_time_nothing_played_random_prompt():
    s = suggest(q("play_time"), [], CATALOG, NOW, rng())
    assert s.game in CATALOG and not s.launch_now


def test_variety_prefers_partial_game():
    ivs = [iv(A, 100), iv(B, 400, ASSIGNED + 1000)]
    s = suggest(q("variety"), ivs, CATALOG, NOW, rng())
    assert s.game == B and s.launch_now


def test_variety_skips_completed_games():
    ivs = [iv(A, 700), iv(B, 200, ASSIGNED + 1000)]
    s = suggest(q("variety"), ivs, CATALOG, NOW, rng())
    assert s.game == B
    s = suggest(q("variety"), [iv(A, 700)], [A, C], NOW, rng())
    assert s.game == C


def test_sampler_skips_counted_systems():
    ivs = [iv(A, 700), iv(B, 100, ASSIGNED + 1000)]  # GBA counted via A
    for seed in range(10):
        s = suggest(q("sampler"), ivs, CATALOG, NOW, random.Random(seed))
        assert s.game.system != "GBA"
    s = suggest(q("sampler"), [iv(A, 700), iv(C, 50)], CATALOG, NOW, rng())
    assert s.game == C and s.launch_now


def test_new_game_only_eligible():
    old = Interval(A.game, ASSIGNED - 1000, ASSIGNED - 500)
    ivs = [old]
    for seed in range(10):
        s = suggest(q("new_game"), ivs, [A, B], NOW, random.Random(seed))
        assert s.game == B and s.launch_now


def test_comeback_only_eligible():
    old = Interval(A.game, ASSIGNED - 40 * DAY, ASSIGNED - 40 * DAY + 100)
    recent = Interval(B.game, ASSIGNED - DAY, ASSIGNED - DAY + 100)
    s = suggest(q("comeback"), [old, recent], CATALOG, NOW, rng())
    assert s.game == A and s.launch_now


def test_exclude_rerolls_and_none_when_exhausted():
    quest = q("play_time")
    ex = frozenset({A.game, B.game, C.game})
    s = suggest(quest, [], CATALOG, NOW, rng(), ex)
    assert s.game == D and s.launch_now
    assert suggest(quest, [], CATALOG, NOW, rng(), ex | {D.game}) is None


def test_partial_game_missing_from_catalog_falls_back():
    ivs = [iv("Roms/GBA/gone.gba", 500)]
    s = suggest(q("play_time"), ivs, [A, B], NOW, rng())
    assert s.game in (A, B) and not s.launch_now


def test_comeback_suggest_scales():
    import time

    cat = [Game(f"Roms/GBA/g{i}.gba", "GBA", f"G{i}", "GBA") for i in range(3000)]
    old = ASSIGNED - 60 * DAY
    ivs = [Interval(cat[i % 3000].game, old + i, old + i + 5) for i in range(5000)]
    quest = q("comeback")
    t = time.perf_counter()
    s = suggest(quest, ivs, cat, NOW, random.Random(1))
    assert s is not None and s.game in cat
    assert time.perf_counter() - t < 1.0


def test_choices_prefers_in_progress():
    c = choices(q("play_time"), [iv(B, 500)], CATALOG, NOW)
    assert c.in_progress == B


def test_choices_candidates_sorted_and_excluded():
    c = choices(q("play_time"), [], CATALOG, NOW, frozenset({B.game}))
    assert c.in_progress is None
    assert c.candidates == [A, C, D]
