import json
import re

from quests.core.history import load_card, record_id, stamp

REC = {"type": "play_time", "assigned_at": 1000, "completed_at": 1500}


def test_stamp_adds_v2_fields():
    out = stamp(REC, "play_time", "c1", "dev")
    assert out["v"] == 2 and out["card"] == "c1" and out["device"] == "dev"
    assert re.fullmatch(r"[0-9a-f]{32}", out["id"])
    assert out["id"] == record_id("c1", "play_time", 1000)
    assert "id" not in REC


def test_stamp_same_quest_same_id():
    assert stamp(REC, "play_time", "c1", "a")["id"] == stamp(REC, "play_time", "c1", "b")["id"]


def test_load_card_creates_and_persists(tmp_path):
    p = tmp_path / "sub" / "card.json"
    first = load_card(str(p))
    assert first["name"] == "" and first["card"]
    assert json.loads(p.read_text()) == first
    assert load_card(str(p)) == first


def test_load_card_keeps_existing(tmp_path):
    p = tmp_path / "card.json"
    p.write_text(json.dumps({"card": "abc", "name": "Anbernic"}))
    assert load_card(str(p)) == {"card": "abc", "name": "Anbernic"}


def test_load_card_corrupt_file_recreated(tmp_path):
    p = tmp_path / "card.json"
    p.write_text("{nope")
    got = load_card(str(p))
    assert got["card"] and json.loads(p.read_text())["card"] == got["card"]


def _write_lines(path, lines):
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def _rec(**kw):
    return json.dumps({**REC, **kw})


def test_read_history_newest_first(tmp_path):
    from quests.core.history import read_history
    p = tmp_path / "h.jsonl"
    _write_lines(p, [_rec(completed_at=1500), _rec(completed_at=3000), _rec(completed_at=2000)])
    assert [e.completed_at for e in read_history(str(p))] == [3000, 2000, 1500]


def test_read_history_skips_bad_lines(tmp_path):
    from quests.core.history import read_history
    p = tmp_path / "h.jsonl"
    _write_lines(p, ["", "{not json", "[1]", json.dumps({"assigned_at": 1, "completed_at": 2}),
                     json.dumps({"type": "play_time", "assigned_at": 1}),
                     json.dumps({"type": "play_time", "completed_at": 2}), _rec()])
    assert len(read_history(str(p))) == 1


def test_read_history_v1_line_has_no_id_or_device(tmp_path):
    from quests.core.history import read_history
    p = tmp_path / "h.jsonl"
    _write_lines(p, [_rec(game="a/b.gba", title="B", system="GBA", credited=[{"game": "a/b.gba", "system": "GBA", "seconds": 90}])])
    (e,) = read_history(str(p))
    assert e.id is None and e.device == ""
    assert (e.type, e.system, e.game, e.title) == ("play_time", "GBA", "a/b.gba", "B")
    assert e.credited == [("a/b.gba", 90)]


def test_read_history_v2_fields(tmp_path):
    from quests.core.history import read_history
    p = tmp_path / "h.jsonl"
    _write_lines(p, [json.dumps(stamp(REC, "play_time", "c1", "Brick"))])
    (e,) = read_history(str(p))
    assert e.id == record_id("c1", "play_time", 1000) and e.device == "Brick" and e.credited == []


def test_read_history_missing_file_is_empty(tmp_path):
    from quests.core.history import read_history
    assert read_history(str(tmp_path / "nope.jsonl")) == []


def test_entry_quest_title_uses_describe_refs(tmp_path):
    from quests.core.board import describe_refs
    from quests.core.history import entry_quest, read_history
    p = tmp_path / "h.jsonl"
    _write_lines(p, [_rec()])
    (e,) = read_history(str(p))
    q = entry_quest(e)
    assert q.type == "play_time" and q.assigned_at == 1000
    title, _ = describe_refs(q, __import__("quests.core.progress", fromlist=["x"]).evaluate(q, [], 2000))
    assert title.key == "questPlayTime"


def test_read_history_survives_invalid_utf8_mid_file(tmp_path):
    from quests.core.history import read_history
    p = tmp_path / "h.jsonl"
    p.write_bytes(_rec(completed_at=1).encode() + b"\n\xff\xfe bad\n" + _rec(completed_at=2).encode() + b"\n")
    assert [e.completed_at for e in read_history(str(p))] == [2, 1]
