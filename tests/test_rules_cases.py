"""Runs the shared rule conformance cases in rules/cases (see rules/cases/README.md)."""

import json
import random
import re
from pathlib import Path

import pytest

from quests.core import assign, board, history, model, suggest
from quests.core.activity import Interval
from quests.core.model import Game, Quest
from quests.core.progress import Progress, evaluate, finished_at

CASES_DIR = Path(__file__).resolve().parent.parent / "rules" / "cases"
RULES_MD = CASES_DIR.parent / "RULES.md"

REQUIRED = {
    "progress": """new_game_start_at_assignment_not_history start_at_assignment_counts started_before_assignment future_interval_ignored
        clipped_at_now non_rom_app_ignored absolute_path_normalized zero_length_interval_ignored
        play_time_sums_games system_time_filters_system game_time_filters_game
        variety_needs_600_each sampler_counts_systems comeback_needs_30_day_absence
        comeback_single_game_threshold new_game_excludes_logged_and_prior_recents
        independent_crediting_play_time independent_crediting_game_time
        comeback_straddling_interval_is_history new_game_straddling_interval_is_history""",
    "assign": """system_time_avoids_previous empty_catalog_play_time empty_catalog_system_time empty_catalog_game_time
        empty_catalog_bonus system_time_needs_five_games game_time_avoids_previous
        single_game_repeat_allowed bonus_avoids_previous_type bonus_only_eligible_types
        bonus_comeback_eligible bonus_comeback_not_when_recent new_game_prior_recents""",
    "board": """fresh_board_fills_all completion_records_and_replaces vanished_game_replaced
        system_below_five_replaced valid_quest_kept empty_catalog_keeps_named_quests
        empty_library_no_slots""",
    "finish": """single_interval_crosses_mid sum_of_games_crosses_on_second_game
        interval_before_assignment_never_counts not_done_is_null comeback_single_game_not_sum
        variety_third_game_crossing sampler_third_system_crossing
        system_time_ignores_other_system game_time_ignores_other_game
        new_game_excludes_game_played_before_assignment""",
    "folding": """game_id_absolute game_id_relative game_id_myroms_not_matched fold_psp_folder
        fold_direct_child_untouched fold_other_system_untouched""",
    "describe": """play_time system_time game_time variety sampler comeback new_game done
        variety_plural sampler_singular""",
    "suggest": """in_progress_preferred sampler_skips_done_systems exclude_respected
        game_time_single_candidate""",
    "history": "id_basic id_differs_by_assigned_at id_differs_by_slot",
}


def load_cases():
    out = []
    for path in sorted(CASES_DIR.glob("*/*.json")):
        for case in json.loads(path.read_text(encoding="utf-8"))["cases"]:
            out.append((path.parent.name, case))
    return out


CASES = load_cases()


def _iv(rows):
    return [Interval(*r) for r in rows]


def _game(row):
    return Game(*row)


def _quest(d):
    return Quest.from_json(d)


def run_progress(c):
    p = evaluate(_quest(c["quest"]), _iv(c["intervals"]), c["now"])
    assert {
        "done": p.done,
        "remaining_s": p.remaining_s,
        "remaining_count": p.remaining_count,
        "credited": p.credited,
    } == c["expect"]


def run_assign(c):
    ex = c["expect"]
    previous = _quest(c["previous"]) if c["previous"] else None
    got = assign.choices(
        c["slot"], [_game(g) for g in c["catalog"]], _iv(c["intervals"]),
        frozenset(c["recents"]), c["now"], previous,
    )
    assert sorted(got) == sorted(ex["choices"])
    if "prior_recents" in ex:
        prior = assign.prior(_iv(c["intervals"]), frozenset(c["recents"]))
        assert sorted(prior) == ex["prior_recents"]


def run_board(c):
    slots = {s: _quest(q) for s, q in c["slots"].items()}
    out, comps = board.refresh(
        slots, _iv(c["intervals"]), lambda: [_game(g) for g in c["catalog"]],
        lambda: frozenset(c["recents"]), c["now"], random.Random(0),
    )
    ex = c["expect"]
    assert [x.slot for x in comps] == ex["completed"]
    assert [s for s in out if out[s] == slots.get(s)] == ex["kept"]
    assert list(out) == ex["filled"]
    if "records" in ex:
        assert [x.record for x in comps] == ex["records"]


def run_finish(c):
    assert finished_at(_quest(c["quest"]), _iv(c["intervals"]), c["now"]) == c["expect"]


def run_folding(c):
    if c["kind"] == "game_id":
        got = model.game_id(c["input"])
    else:
        got = model.fold_id(c["input"], c.get("launch_files", {}))
    assert got == c["expect"]


def run_describe(c):
    p = c["progress"]
    prog = Progress(p["done"], p["remaining_s"], p["remaining_count"], {})
    title, status = board.describe_refs(_quest(c["quest"]), prog)
    assert {"title": {"key": title.key, "args": title.args},
            "status": {"key": status.key, "args": status.args}} == c["expect"]


def run_suggest(c):
    got = suggest.choices(
        _quest(c["quest"]), _iv(c["intervals"]), [_game(g) for g in c["catalog"]], c["now"],
        frozenset(c["exclude"]),
    )
    ex = c["expect"]
    assert (got.in_progress.game if got.in_progress else None) == ex["in_progress"]
    assert sorted(g.game for g in got.candidates) == sorted(ex["candidates"])


def run_history(c):
    assert history.record_id(c["card"], c["slot"], c["assigned_at"]) == c["expect"]


RUNNERS = {
    "progress": run_progress, "assign": run_assign, "board": run_board,
    "folding": run_folding, "finish": run_finish, "describe": run_describe, "suggest": run_suggest,
    "history": run_history,
}


@pytest.mark.parametrize("area,case", CASES, ids=[f"{a}/{c['name']}" for a, c in CASES])
def test_case(area, case):
    RUNNERS[area](case)


def test_case_names_unique():
    names = [f"{a}/{c['name']}" for a, c in CASES]
    assert len(names) == len(set(names))


def test_required_cases_present():
    have = {f"{a}/{c['name']}" for a, c in CASES}
    missing = [f"{a}/{n}" for a, names in REQUIRED.items() for n in names.split()
               if f"{a}/{n}" not in have]
    assert not missing


def test_rules_md_mentions_every_case():
    text = RULES_MD.read_text(encoding="utf-8")
    cited = set()
    for para in re.findall(r"^Cases:.*?(?:\n\n|\Z)", text, re.S | re.M):
        cited.update(re.findall(r"`([^`]+)`", para))
    assert cited == {c["name"] for _, c in CASES}
