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
