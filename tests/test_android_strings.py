import importlib.util
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location(
    "gen_android_strings", ROOT / "scripts" / "gen_android_strings.py"
)
gen = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(gen)

SHARED = ROOT / "App" / "Quests" / "quests" / "res" / "lang"
ANDROID = ROOT / "android" / "lang"


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def placeholders(text):
    return set(re.findall(r"\{(\w+)\}", text))


def test_android_lang_matches_english():
    english = load(ANDROID / "English.json")
    assert english
    for path in sorted(ANDROID.glob("*.json")):
        data = load(path)
        assert data.keys() == english.keys(), path.name
        for key, value in data.items():
            assert placeholders(value) == placeholders(english[key]), (path.name, key)


def test_every_language_mapped():
    shared = {p.stem for p in SHARED.glob("*.json")}
    assert {p.stem for p in ANDROID.glob("*.json")} == shared
    assert shared <= set(gen.QUALIFIERS) | {"English"}
    assert gen.qualifier("English") == "values"


def test_unmapped_language_fails():
    try:
        gen.qualifier("Klingon")
    except SystemExit:
        return
    raise AssertionError("expected SystemExit")


def test_android_escaping():
    assert gen.escape("it's") == "it\\'s"
    assert gen.escape('say "hi"') == 'say \\"hi\\"'
    assert gen.escape("@x") == "\\@x"
    assert gen.escape("?x") == "\\?x"
    assert gen.escape("50%") == "50%%"
    assert gen.escape("a\\b") == "a\\\\b"
    assert gen.escape("a\nb") == "a\\nb"
    assert gen.escape("a & <b>") == "a &amp; &lt;b&gt;"


def test_placeholder_order_from_english():
    order = gen.arg_order("{system}  |  {hint}  {system}")
    assert order == ["system", "hint"]
    # a translation that reorders placeholders keeps the English numbering
    assert gen.convert("{hint} / {system}", order) == "%2$s / %1$s"
    assert gen.convert("{mins} mn 100%", ["mins"]) == "%1$s mn 100%%"


def test_shared_and_android_keys_disjoint():
    shared = load(SHARED / "English.json")
    assert not shared.keys() & load(ANDROID / "English.json").keys()


def test_generated_up_to_date():
    assert gen.main(["--check"]) == 0
