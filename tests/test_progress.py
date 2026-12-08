from quests.core.activity import Interval
from quests.core.model import Quest
from quests.core.progress import (
    comeback_eligible,
    credited,
    evaluate,
    finished_at,
    last_played,
    never_played_before,
)

NOW = 10_000_000
ASSIGNED = 9_000_000
DAY = 86400
A, B, C = "Roms/GBA/a.gba", "Roms/GBA/b.gba", "Roms/GB/c.gb"


def iv(app, secs, start=ASSIGNED + 100):
    return Interval(app, start, start + secs)


def q(type, **kw):
    return Quest(type=type, assigned_at=ASSIGNED, **kw)


def test_started_before_assignment_not_credited():
    ivs = [Interval(A, ASSIGNED - 60, ASSIGNED + 3600)]
    assert credited(q("play_time"), ivs, NOW) == {}


def test_future_interval_ignored():
    ivs = [Interval(A, NOW + 10, NOW + 900)]
    assert credited(q("play_time"), ivs, NOW) == {}
    p = evaluate(q("play_time"), ivs, NOW)
    assert p.remaining_s == 1800 and not p.done


def test_non_rom_apps_ignored():
    ivs = [iv("PyUI", 900), iv("App/X/launch.sh", 900)]
    assert credited(q("play_time"), ivs, NOW) == {}


def test_subfolder_and_absolute_paths_normalized():
    ivs = [iv("Roms/GBA/Sub/x.gba", 100), iv("/mnt/SDCARD/Roms/GBA/Sub/x.gba", 50)]
    assert credited(q("play_time"), ivs, NOW) == {"Roms/GBA/Sub/x.gba": 150}


def test_play_time_sums_across_games():
    p = evaluate(q("play_time"), [iv(A, 900), iv(B, 900)], NOW)
    assert p.done and p.remaining_s == 0


def test_system_time_filters_system():
    quest = q("system_time", system="GBA")
    ivs = [iv(A, 600), iv(C, 900)]
    assert credited(quest, ivs, NOW) == {A: 600}
    assert evaluate(quest, ivs, NOW).remaining_s == 600


def test_game_time_filters_game():
    quest = q("game_time", game=A)
    ivs = [iv(A, 300), iv(B, 900)]
    assert credited(quest, ivs, NOW) == {A: 300}
    assert evaluate(quest, ivs, NOW).remaining_s == 300


def test_variety_needs_600_per_game():
    p = evaluate(q("variety"), [iv(A, 600), iv(B, 600), iv(C, 599)], NOW)
    assert not p.done and p.remaining_count == 1


def test_sampler_counts_systems_not_games():
    p = evaluate(q("sampler"), [iv(A, 600), iv(B, 600), iv(C, 600)], NOW)
    assert not p.done and p.remaining_count == 1


def test_comeback_requires_30_day_absence():
    old = [Interval(A, ASSIGNED - 40 * DAY, ASSIGNED - 31 * DAY)]
    assert comeback_eligible(A, old, ASSIGNED)
    recent = [Interval(A, ASSIGNED - 40 * DAY, ASSIGNED - 29 * DAY)]
    assert not comeback_eligible(A, recent, ASSIGNED)
    assert not comeback_eligible(A, [], ASSIGNED)
    # latest pre-assignment stop is what counts
    mixed = old + [Interval(A, ASSIGNED - 10 * DAY, ASSIGNED - 9 * DAY)]
    assert not comeback_eligible(A, mixed, ASSIGNED)


def test_new_game_excludes_logged_and_prior_recents():
    ivs = [Interval(A, ASSIGNED - 500, ASSIGNED - 100)]
    assert not never_played_before(A, ivs, ASSIGNED, ())
    assert not never_played_before(B, ivs, ASSIGNED, (B,))
    assert never_played_before(B, ivs, ASSIGNED, ())


def test_new_game_credits_only_eligible_games():
    ivs = [Interval(A, ASSIGNED - 500, ASSIGNED - 100), iv(A, 1200), iv(B, 1200)]
    quest = q("new_game", prior_recents=(C,))
    assert credited(quest, ivs, NOW) == {B: 1200}
    assert evaluate(quest, ivs, NOW).done


def test_comeback_single_game_threshold():
    old = DAY * 40
    ivs = [
        Interval(A, ASSIGNED - old, ASSIGNED - old + 60),
        Interval(B, ASSIGNED - old, ASSIGNED - old + 60),
        iv(A, 700),
        iv(B, 700),
    ]
    p = evaluate(q("comeback"), ivs, NOW)
    assert not p.done and p.remaining_s == 500


def test_independent_crediting():
    ivs = [iv(A, 1800)]
    assert evaluate(q("play_time"), ivs, NOW).done
    assert evaluate(q("system_time", system="GBA"), ivs, NOW).done
    assert evaluate(q("game_time", game=A), ivs, NOW).done


def test_last_played():
    ivs = [Interval(A, 1, 5), Interval(A, 6, 9), Interval(B, 2, 3), Interval("PyUI", 1, 99)]
    assert last_played(ivs) == {A: 9, B: 3}


def test_game_id_needs_roms_directory():
    from quests.core.model import game_id

    assert game_id("Roms/GBA/a.gba") == "Roms/GBA/a.gba"
    assert game_id("/mnt/SDCARD/Roms/GBA/Sub/x.gba") == "Roms/GBA/Sub/x.gba"
    assert game_id("/mnt/SDCARD/Roms/PORTS/MyRoms/x") == "Roms/PORTS/MyRoms/x"
    assert game_id("MyRoms/GBA/a.gba") is None
    assert game_id("PyUI") is None


def test_finished_at_is_none_when_not_done():
    assert finished_at(q("play_time"), [iv(A, 600)], NOW) is None


def test_finished_at_not_after_now():
    ivs = [iv(A, 3600)]
    t = finished_at(q("play_time"), ivs, ASSIGNED + 100 + 2000)
    assert t == ASSIGNED + 100 + 1800
    assert finished_at(q("play_time"), ivs, ASSIGNED + 100 + 1799) is None
