import json
import os

import pytest

from quests.core.model import Quest, game_id
from quests.core.store import append_history, load_state, save_state


def _slots():
    return {
        "play_time": Quest(type="play_time", assigned_at=100),
        "system_time": Quest(
            type="system_time", assigned_at=100, system="GBA", system_label="Game Boy Advance"
        ),
    }


def test_round_trip(tmp_path):
    p = str(tmp_path / "s.json")
    slots = _slots()
    slots["bonus"] = Quest(
        type="comeback", assigned_at=100, game="Roms/GB/k.gb", title="Kirby",
        system="GB", prior_recents=("Roms/GB/a.gb", "Roms/GB/b.gb"),
    )
    save_state(p, slots)
    assert load_state(p) == slots


def test_missing_file_is_empty(tmp_path):
    assert load_state(str(tmp_path / "nope.json")) == {}


def test_truncated_file_is_empty(tmp_path):
    p = tmp_path / "s.json"
    p.write_text('{"version": 1, "slo')
    assert load_state(str(p)) == {}


def test_bad_quest_dropped_others_kept(tmp_path):
    p = tmp_path / "s.json"
    p.write_text(json.dumps({"version": 1, "slots": {
        "play_time": {"type": "play_time", "assigned_at": 5},
        "game_time": {"type": "game_time"},
        "bonus": "junk",
        "weird": {"type": "play_time", "assigned_at": 5},
    }}))
    assert load_state(str(p)) == {"play_time": Quest(type="play_time", assigned_at=5)}


def test_save_is_atomic_no_temp_left(tmp_path):
    p = tmp_path / "s.json"
    save_state(str(p), _slots())
    assert os.listdir(tmp_path) == ["s.json"]
    assert json.loads(p.read_text())["version"] == 1


def test_history_appends_lines(tmp_path):
    p = str(tmp_path / "sub" / "h.jsonl")
    append_history(p, {"a": 1})
    append_history(p, {"b": 2})
    with open(p) as f:
        assert [json.loads(l) for l in f.read().splitlines()] == [{"a": 1}, {"b": 2}]


def test_from_json_rejects_bad():
    with pytest.raises(ValueError):
        Quest.from_json({"type": "nope", "assigned_at": 1})


def test_game_id():
    assert game_id("/mnt/SDCARD/Roms/GBA/a.gba") == "Roms/GBA/a.gba"
    assert game_id("/x/Roms/y/Roms/GB/b.gb") == "Roms/GB/b.gb"
    assert game_id("App/RandomGame/launch.sh") is None
