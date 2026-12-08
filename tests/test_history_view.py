import json
from pathlib import Path

from quests.core.history_view import game_name, history_view, minutes, when
from quests.core.strings import Strings


LANG = Path(__file__).resolve().parent.parent / "App/Quests/quests/res/lang/English.json"


def _S():
    return Strings(json.loads(LANG.read_text(encoding="utf-8")))


def _write(tmp_path, *records):
    p = tmp_path / "h.jsonl"
    p.write_text("".join(json.dumps(r) + "\n" for r in records), encoding="utf-8")
    return str(p)


V1 = {"type": "play_time", "assigned_at": 1000, "completed_at": 5000,
      "credited": [{"game": "Roms/GBA/Sub/Cool Game.gba", "seconds": 125}]}


def test_v1_line_has_no_device_row(tmp_path):
    s = _S()
    rows, details = history_view(_write(tmp_path, V1), s)
    assert rows == [(details[0][0], when(5000))]
    assert details[0][1] == s.get("historyDates", assigned=when(1000), completed=when(5000))
    assert details[0][2] == s.get("historyGame", title="Cool Game", mins=2)
    assert len(details[0]) == 3


def test_v2_line_shows_device(tmp_path):
    rec = {**V1, "v": 2, "card": "c", "id": "i", "device": "Brick"}
    _, details = history_view(_write(tmp_path, rec), _S())
    assert details[0][1] == "Brick" and len(details[0]) == 4


def test_unknown_type_is_skipped(tmp_path):
    rows, details = history_view(_write(tmp_path, {**V1, "type": "bogus"}, V1), _S())
    assert len(rows) == 1 and len(details) == 1


def test_minutes_rule():
    assert (minutes(0), minutes(1), minutes(59), minutes(60), minutes(125)) == (0, 1, 1, 1, 2)


def test_game_name_strips_folders_and_extension():
    assert game_name("Roms\\GBA\\a b.gba") == "a b" and game_name("Roms/PSP/Game/") == "Game"
