import random

from quests.core.activity import Interval
from quests.core.board import Completion, Ref, describe, describe_refs, refresh
from quests.core.model import SLOTS, Game, Quest
from quests.core.progress import Progress
from quests.core.strings import Strings

NOW = 10_000_000


def games(n, system="GBA", label="Game Boy Advance"):
    return [Game(f"Roms/{system}/g{i}.gba", system, f"G{i}", label) for i in range(n)]


def big_catalog():
    return games(6) + games(6, "SNES", "Super Nintendo") + games(6, "NES", "Nintendo")


class Counter:
    def __init__(self, value):
        self.value, self.calls = value, 0

    def __call__(self):
        self.calls += 1
        return self.value


def run(slots, catalog, intervals=(), recents=frozenset(), now=NOW, seed=1):
    cat, rec = Counter(catalog), Counter(recents)
    out = refresh(slots, list(intervals), cat, rec, now, random.Random(seed))
    return out, cat, rec


def test_fresh_board_fills_all_slots():
    (slots, comps), _, _ = run({}, big_catalog())
    assert set(slots) == set(SLOTS) and comps == []


def test_completion_replaces_and_records():
    g = "Roms/GBA/g0.gba"
    q = Quest(type="play_time", assigned_at=NOW - 4000)
    ivs = [Interval(g, NOW - 3000, NOW - 1000)]
    (slots, comps), _, _ = run({"play_time": q}, big_catalog(), ivs)
    assert len(comps) == 1
    c = comps[0]
    assert isinstance(c, Completion) and c.slot == "play_time" and c.quest == q
    assert c.progress.done
    assert c.record == {
        "type": "play_time", "system": None, "game": None, "title": None,
        "assigned_at": NOW - 4000, "completed_at": NOW - 3000 + 1800, "target": 1800,
        "credited": [{"game": g, "system": "GBA", "seconds": 2000}],
    }
    assert slots["play_time"].assigned_at == NOW and slots["play_time"] != q


def test_bonus_target_is_dict():
    q = Quest(type="variety", assigned_at=NOW - 5000)
    ivs = [Interval(f"Roms/GBA/g{i}.gba", NOW - 4000 + i * 700, NOW - 4000 + i * 700 + 650) for i in range(3)]
    (_, comps), _, _ = run({"bonus": q}, big_catalog(), ivs)
    assert comps[0].record["target"] == {"count": 3, "per_game_s": 600}


def test_vanished_game_reassigned_without_record():
    q = Quest(type="game_time", assigned_at=NOW - 100, game="Roms/GBA/gone.gba", system="GBA", title="Gone")
    (slots, comps), _, _ = run({"game_time": q}, big_catalog())
    assert comps == [] and slots["game_time"].game != "Roms/GBA/gone.gba"
    assert slots["game_time"].assigned_at == NOW


def test_system_below_five_reassigned():
    q = Quest(type="system_time", assigned_at=NOW - 100, system="PS", system_label="PlayStation")
    cat = big_catalog() + games(4, "PS", "PlayStation")
    (slots, comps), _, _ = run({"system_time": q}, cat)
    assert comps == [] and slots["system_time"].system != "PS"


def test_valid_quest_kept():
    cat = big_catalog()
    q = Quest(type="game_time", assigned_at=NOW - 100, game=cat[0].game, system="GBA", title="G0")
    (slots, comps), _, _ = run({"game_time": q}, cat)
    assert slots["game_time"] == q


def test_catalog_fn_called_at_most_once():
    q = Quest(type="play_time", assigned_at=NOW - 4000)
    gone = Quest(type="game_time", assigned_at=NOW - 100, game="Roms/GBA/gone.gba")
    ivs = [Interval("Roms/GBA/g0.gba", NOW - 3000, NOW - 1000)]
    (slots, comps), cat, rec = run({"play_time": q, "game_time": gone}, big_catalog(), ivs)
    assert len(comps) == 1 and cat.calls == 1 and rec.calls <= 1
    assert set(slots) == {"play_time", "system_time", "game_time", "bonus"}


def test_catalog_not_called_when_nothing_needs_it():
    full = {
        "play_time": Quest(type="play_time", assigned_at=NOW - 100),
        "system_time": Quest(type="play_time", assigned_at=NOW - 100),
        "game_time": Quest(type="play_time", assigned_at=NOW - 100),
        "bonus": Quest(type="variety", assigned_at=NOW - 100),
    }
    (slots, comps), cat, _ = run(full, big_catalog())
    assert cat.calls == 0 and slots == full and comps == []


def test_describe_texts():
    def p(**kw):
        d = dict(done=False, remaining_s=None, remaining_count=None, credited={})
        d.update(kw)
        return Progress(**d)

    assert describe(Quest(type="play_time", assigned_at=0), p(remaining_s=1080)) == (
        "Play any game for 30 min", "18 min left")
    assert describe(Quest(type="play_time", assigned_at=0), p(remaining_s=61))[1] == "2 min left"
    assert describe(Quest(type="play_time", assigned_at=0), p(remaining_s=60))[1] == "1 min left"
    assert describe(Quest(type="system_time", assigned_at=0, system="GBA", system_label="Game Boy Advance"),
                    p(remaining_s=1200))[0] == "Play 20 min of Game Boy Advance"
    assert describe(Quest(type="game_time", assigned_at=0, game="x", title="Kirby"),
                    p(remaining_s=600))[0] == "Play Kirby for 10 min"
    v = Quest(type="variety", assigned_at=0)
    assert describe(v, p(remaining_count=2)) == ("Play 3 games, 10 min each", "2 games left")
    assert describe(v, p(remaining_count=1))[1] == "1 game left"
    s = Quest(type="sampler", assigned_at=0)
    assert describe(s, p(remaining_count=1)) == ("Play 3 systems, 10 min each", "1 system left")
    assert describe(s, p(remaining_count=2))[1] == "2 systems left"
    assert describe(Quest(type="comeback", assigned_at=0), p(remaining_s=1200))[0] == (
        "Play a game you haven't in 30 days for 20 min")
    assert describe(Quest(type="new_game", assigned_at=0), p(remaining_s=1200))[0] == (
        "Play a game you've never played for 20 min")


def test_describe_uses_given_strings(tmp_path):
    import json

    (tmp_path / "English.json").write_text(
        json.dumps({"questPlayTime": "Juega {mins} min", "minLeft": "{mins} min restantes"}), encoding="utf-8")
    s = Strings.load(str(tmp_path), None)
    prog = Progress(done=False, remaining_s=600, remaining_count=None, credited={})
    assert describe(Quest(type="play_time", assigned_at=0), prog, s) == ("Juega 30 min", "10 min restantes")


def test_describe_refs_game_time():
    prog = Progress(done=False, remaining_s=601, remaining_count=None, credited={})
    q = Quest(type="game_time", assigned_at=0, game="x", title="Kirby")
    assert describe_refs(q, prog) == (
        Ref("questGameTime", {"title": "Kirby", "mins": 10}), Ref("minLeft", {"mins": 11}))


def test_describe_refs_done():
    prog = Progress(done=True, remaining_s=0, remaining_count=None, credited={})
    assert describe_refs(Quest(type="play_time", assigned_at=0), prog)[1] == Ref("done", {})


def test_describe_refs_sampler_singular():
    prog = Progress(done=False, remaining_s=None, remaining_count=1, credited={})
    assert describe_refs(Quest(type="sampler", assigned_at=0), prog)[1] == Ref("systemLeft", {"count": 1})


def test_tiny_library_no_crash():
    (slots, _), _, _ = run({}, games(1))
    assert slots["play_time"] and slots["game_time"] and "system_time" not in slots
    assert slots["bonus"].type == "new_game"


def test_empty_library_no_crash():
    (slots, comps), _, _ = run({}, [])
    assert slots == {} and comps == []


def test_empty_catalog_keeps_named_quests():
    cat_quest = Quest(type="game_time", assigned_at=NOW - 100, game="Roms/GBA/g0.gba", system="GBA")
    sys_quest = Quest(type="system_time", assigned_at=NOW - 100, system="GBA")
    kept = {"game_time": cat_quest, "system_time": sys_quest}
    (slots, comps), _, _ = run(kept, [])
    assert slots == kept and comps == []


def test_systems_fn_limits_vanished_check():
    q = Quest(type="game_time", assigned_at=NOW - 100, game="Roms/GBA/g0.gba", system="GBA")
    seen = []

    def systems_fn(names):
        seen.append(names)
        return [g for g in big_catalog() if g.system in names]

    cat = Counter(big_catalog())
    (slots, _) = refresh({"game_time": q}, [], cat, Counter(frozenset()), NOW, random.Random(1), systems_fn)
    assert seen == [frozenset({"GBA"})] and cat.calls == 1  # catalog only to fill empty slots
    assert slots["game_time"] == q


def test_systems_fn_vanished_system_reassigned():
    q = Quest(type="system_time", assigned_at=NOW - 100, system="PS")
    (slots, _) = refresh(
        {"system_time": q}, [], lambda: big_catalog(), lambda: frozenset(), NOW, random.Random(1),
        lambda names: [],
    )
    assert slots["system_time"].system != "PS"
