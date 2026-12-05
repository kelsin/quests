import importlib.util
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location(
    "import_system_logos", ROOT / "scripts" / "import_system_logos.py"
)
imp = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(imp)

TABLE = {
    "source": "x",
    "systems": {
        "gba": {"name": "gba", "fullname": "Game Boy Advance", "extensions": []},
        "psp": {"name": "psp", "fullname": "Sony PSP", "extensions": []},
        "genesis": {"name": "genesis", "fullname": "Sega Genesis", "extensions": []},
    },
}


def fake_checkout(tmp_path: Path, names) -> Path:
    logos = tmp_path / "es-de" / imp.LOGOS_DIR
    logos.mkdir(parents=True)
    for name in names:
        (logos / f"{name}.svg").write_text(f"<svg>{name}</svg>")
    return tmp_path / "es-de"


def run(tmp_path, names, excluded=frozenset()):
    out = tmp_path / "out"
    imp.build(fake_checkout(tmp_path, names), TABLE, out, "abc123", excluded)
    return out


def test_copies_only_table_systems(tmp_path):
    out = run(tmp_path, ["gba", "psp", "unrelated"])
    assert sorted(p.name for p in out.glob("*.svg")) == ["gba.svg", "psp.svg"]
    assert (out / "gba.svg").read_text() == "<svg>gba</svg>"
    assert "abc123" in (out / "SOURCE.md").read_text()


def test_excluded_not_copied(tmp_path):
    out = run(tmp_path, ["gba", "psp"], {"psp": "trademark only"})
    assert [p.name for p in out.glob("*.svg")] == ["gba.svg"]
    source = (out / "SOURCE.md").read_text()
    assert "psp" in source and "trademark only" in source


def test_check_detects_drift(tmp_path):
    checkout = fake_checkout(tmp_path, ["gba"])
    out = tmp_path / "out"
    imp.build(checkout, TABLE, out, "abc123", {})
    assert imp.differs(checkout, TABLE, out, "abc123", {}) is False
    (out / "gba.svg").write_text("changed")
    assert imp.differs(checkout, TABLE, out, "abc123", {}) is True
