import importlib.util
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location(
    "gen_esde_systems", ROOT / "scripts" / "gen_esde_systems.py"
)
gen = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(gen)

XML = (ROOT / "tests" / "fixtures" / "es_systems_android.xml").read_text()


def test_parse_folder_from_path():
    systems = gen.parse(XML)["systems"]
    assert set(systems) == {"androidapps", "gba", "psp"}
    assert systems["psp"]["name"] == "psp"
    assert systems["psp"]["fullname"] == "Sony PlayStation Portable"


def test_extensions_lowercased_unique():
    assert gen.parse(XML)["systems"]["gba"]["extensions"] == [
        ".agb",
        ".gba",
        ".bin",
        ".7z",
        ".zip",
    ]


def test_render_sorted_and_stable():
    out = gen.render(gen.parse(XML))
    assert out.endswith("}\n")
    assert out == gen.render(gen.parse(XML))
    assert out.index('"androidapps"') < out.index('"gba"') < out.index('"psp"')
    assert out.index('"extensions"') < out.index('"fullname"') < out.index('"name"')
    assert '\n  "systems": {' in out
