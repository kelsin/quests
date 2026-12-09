import importlib
import sys
import types


class _Any:
    def __getattr__(self, name):
        return _Any()

    def __call__(self, *a, **k):
        return _Any()


def test_loading_and_launch_screens_precede_launch(monkeypatch):
    """run() shows Loading first and the launch screen before library.launch()."""
    events = []
    stubs = {}
    for name in ("utils", "utils.logger", "utils.py_ui_config"):
        stubs[name] = types.ModuleType(name)
    stubs["utils.logger"].PyUiLogger = _Any()
    stubs["utils.py_ui_config"].PyUiConfig = types.SimpleNamespace(get_language=lambda: "English")
    for name, mod in stubs.items():
        monkeypatch.setitem(sys.modules, name, mod)
    for name in [n for n in sys.modules if n.startswith("quests.app") or n == "quests.ui" or n.startswith("quests.ui.")]:
        monkeypatch.delitem(sys.modules, name)

    screens = types.ModuleType("quests.ui.screens")
    screens.show_loading = lambda strings: events.append("loading")
    screens.show_launching = lambda strings, title, game: events.append("launching")
    screens.show_board = lambda strings, rows, index=0: ("open", 0)
    screens.confirm_completion = lambda *a: None
    library_mod = types.ModuleType("quests.ui.library")

    game = types.SimpleNamespace(game="GBA/x.gba", title="X", system_label="GBA")

    class Library:
        catalog = recents = systems = None

        def __init__(self, cache_path=None):
            pass

        def launch_files(self):
            return {}

        def launch(self, g):
            events.append("launch")
            return True

    library_mod.Library = Library
    library_mod.paths = lambda: ("/nonexistent/a.jsonl", "/nonexistent/q.json", "/nonexistent/h.jsonl", "/nonexistent/c.json", "/nonexistent/g.json")
    monkeypatch.setitem(sys.modules, "quests.ui.screens", screens)
    monkeypatch.setitem(sys.modules, "quests.ui.library", library_mod)

    app = importlib.import_module("quests.app")
    quest = types.SimpleNamespace(type="x")
    monkeypatch.setattr(app, "refresh", lambda *a: ({"play_time": quest}, []))
    monkeypatch.setattr(app, "fold_quest", lambda q, f: q)
    monkeypatch.setattr(app, "load_state", lambda p: {})
    monkeypatch.setattr(app, "read_intervals", lambda p: [])
    monkeypatch.setattr(app, "fold_intervals", lambda i, f: i)
    monkeypatch.setattr(app, "save_state", lambda *a: None)
    monkeypatch.setattr(app, "evaluate", lambda *a: None)
    monkeypatch.setattr(app, "describe", lambda q, p, s: ("Title", ""))
    monkeypatch.setattr(app, "_rows", lambda *a: [("t", "")])
    monkeypatch.setattr(app, "_pick_game", lambda *a: game)
    app.run()
    assert events == ["loading", "launching", "launch"]


def test_game_time_quest_launches_without_scanning(monkeypatch):
    for name in ("utils", "utils.logger", "utils.py_ui_config"):
        monkeypatch.setitem(sys.modules, name, types.ModuleType(name))
    sys.modules["utils.logger"].PyUiLogger = _Any()
    sys.modules["utils.py_ui_config"].PyUiConfig = types.SimpleNamespace(get_language=lambda: "English")
    for name in [n for n in sys.modules if n.startswith("quests.app") or n == "quests.ui" or n.startswith("quests.ui.")]:
        monkeypatch.delitem(sys.modules, name)
    for name in ("quests.ui.screens", "quests.ui.library"):
        monkeypatch.setitem(sys.modules, name, types.ModuleType(name))
    sys.modules["quests.ui.library"].Library = object
    sys.modules["quests.ui.library"].paths = lambda: ()
    app = importlib.import_module("quests.app")
    from quests.core.model import Quest

    class NoScan:
        def catalog(self):
            raise AssertionError("scanned")

    quest = Quest(type="game_time", assigned_at=1, system="GBA", system_label="Game Boy Advance", game="Roms/GBA/x.gba", title="X")
    game = app._pick_game(quest, [], NoScan(), 2, None, None)
    assert (game.game, game.system, game.title, game.system_label) == ("Roms/GBA/x.gba", "GBA", "X", "Game Boy Advance")
