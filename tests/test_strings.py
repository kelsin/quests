import json
import os
import string

import pytest

from quests.core.strings import Strings

LANG_DIR = Strings.DEFAULT_DIR
with open(os.path.join(LANG_DIR, "English.json"), encoding="utf-8") as _f:
    ENGLISH = json.load(_f)


def write(tmp_path, name, content):
    (tmp_path / "English.json").write_text(json.dumps(ENGLISH), encoding="utf-8")
    (tmp_path / f"{name}.json").write_text(content, encoding="utf-8")
    return str(tmp_path)


def fields(text):
    return {f for _, f, _, _ in string.Formatter().parse(text) if f is not None}


def test_english_values():
    s = Strings.english(LANG_DIR)
    assert s.get("title") == "Quests"
    assert s.get("minLeft", mins=5) == "5 min left"
    assert s.get("promptDesc", system="GBA", hint="x") == "GBA  |  x"


def test_translation_used(tmp_path):
    d = write(tmp_path, "Fake", json.dumps({"start": "Inicio", "minLeft": "{mins} mn"}))
    s = Strings.load(d, "Fake")
    assert s.get("start") == "Inicio"
    assert s.get("minLeft", mins=3) == "3 mn"
    assert s.get("back") == "Back"


def test_mismatched_placeholders_fall_back(tmp_path):
    d = write(tmp_path, "Fake", json.dumps({"minLeft": "{count} mn", "gameLeft": "left"}))
    s = Strings.load(d, "Fake")
    assert s.get("minLeft", mins=3) == "3 min left"
    assert s.get("gameLeft", count=1) == "1 game left"


@pytest.mark.parametrize("bad", ["{mins:{count}} x", "{mins:zz} x"])
def test_unformattable_translation_falls_back(tmp_path, bad):
    d = write(tmp_path, "Fake", json.dumps({"minLeft": bad}))
    assert Strings.load(d, "Fake").get("minLeft", mins=3) == "3 min left"


@pytest.mark.parametrize("name", ["../x", "a/b", "a\\b", "..", "/etc/x"])
def test_unsafe_language_name_is_english(tmp_path, name):
    d = write(tmp_path, "Fake", json.dumps({"start": "Inicio"}))
    (tmp_path.parent / "x.json").write_text(json.dumps({"start": "Escaped"}), encoding="utf-8")
    assert Strings.load(d, name).get("start") == "Start"


def test_non_string_value_ignored(tmp_path):
    d = write(tmp_path, "Fake", json.dumps({"start": 5}))
    assert Strings.load(d, "Fake").get("start") == "Start"


@pytest.mark.parametrize("content", ["{not json", "[1, 2]", '"str"'])
def test_bad_file_falls_back(tmp_path, content):
    d = write(tmp_path, "Fake", content)
    assert Strings.load(d, "Fake").get("start") == "Start"


def test_missing_and_none_language(tmp_path):
    d = write(tmp_path, "Fake", "{}")
    assert Strings.load(d, "Nope").get("start") == "Start"
    assert Strings.load(d, None).get("start") == "Start"


def test_unknown_key():
    assert Strings.english(LANG_DIR).get("nope") == "nope"


LANG_FILES = sorted(f for f in os.listdir(LANG_DIR) if f.endswith(".json"))


@pytest.mark.parametrize("name", LANG_FILES)
def test_language_file_matches_english(name):
    with open(os.path.join(LANG_DIR, name), encoding="utf-8") as f:
        data = json.load(f)
    assert set(data) == set(ENGLISH)
    for key, value in data.items():
        assert isinstance(value, str)
        assert fields(value) == fields(ENGLISH[key]), key
