import json
import os

from quests.core.catalog_cache import load_cache, save_cache, signature


def test_signature_stable(tmp_path):
    (tmp_path / "a.gba").write_text("x")
    assert signature([str(tmp_path)]) == signature([str(tmp_path)])


def test_signature_changes_when_file_added_or_removed(tmp_path):
    before = signature([str(tmp_path)])
    f = tmp_path / "a.gba"
    f.write_text("x")
    os.utime(tmp_path, ns=(1, 2_000_000_000))  # mtime granularity can hide a fast add
    added = signature([str(tmp_path)])
    assert added != before
    f.unlink()
    os.utime(tmp_path, ns=(1, 3_000_000_000))
    assert signature([str(tmp_path)]) != added


def test_signature_sees_nested_folders(tmp_path):
    sub = tmp_path / "psp" / "game"
    sub.mkdir(parents=True)
    before = signature([str(tmp_path)])
    (sub / "EBOOT.PBP").write_text("x")
    os.utime(sub, ns=(1, 5_000_000_000))
    assert signature([str(tmp_path)]) != before


def test_signature_depends_on_paths(tmp_path):
    a, b = tmp_path / "a", tmp_path / "b"
    a.mkdir()
    b.mkdir()
    assert signature([str(a)]) != signature([str(b)])


def test_signature_missing_folder_is_stable(tmp_path):
    missing = str(tmp_path / "nope")
    assert signature([missing]) == signature([missing])


def test_round_trip(tmp_path):
    path = str(tmp_path / "sub" / "catalog.json")
    entries = {"/Roms/GBA": {"sig": "abc", "games": [["Roms/GBA/a.gba", "GBA", "A", "Game Boy Advance", "/Roms/GBA/a.gba"]]}}
    save_cache(path, entries)
    assert load_cache(path) == entries


def test_load_missing_or_bad_is_empty(tmp_path):
    assert load_cache(str(tmp_path / "nope.json")) == {}
    for bad in ["{not json", "[1]", '{"version": 99, "systems": {}}', '{"version": 1, "systems": [1]}']:
        p = tmp_path / "bad.json"
        p.write_text(bad)
        assert load_cache(str(p)) == {}


def test_load_drops_malformed_entries(tmp_path):
    p = tmp_path / "c.json"
    good = {"sig": "s", "games": [["g", "S", "t", "l", "/p"]]}
    p.write_text(json.dumps({"version": 1, "systems": {
        "good": good,
        "nosig": {"games": []},
        "shortrow": {"sig": "s", "games": [["g", "S"]]},
        "notdict": 5,
    }}))
    assert load_cache(str(p)) == {"good": good}
