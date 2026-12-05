import importlib.util
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location("gen_rules", ROOT / "scripts" / "gen_rules.py")
gen_rules = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(gen_rules)


def test_generated_rules_up_to_date():
    assert gen_rules.main(["--check"]) == 0


def test_render_python_has_header_and_values():
    out = gen_rules.render_python(
        {"slots": ["play_time"], "bonus_types": ["variety"], "constants": {"PLAY_TIME_S": 1800}}
    )
    assert gen_rules.HEADER in out
    assert "PLAY_TIME_S = 1800" in out
    assert 'SLOTS = ("play_time",)' in out


def test_model_constants_match_rules_json():
    from quests.core import model

    rules = json.loads((ROOT / "rules" / "rules.json").read_text())
    for key, value in rules["constants"].items():
        assert getattr(model, key) == value
    assert model.SLOTS == tuple(rules["slots"])
    assert model.BONUS_TYPES == tuple(rules["bonus_types"])
