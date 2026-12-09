import random
import time

from utils.logger import PyUiLogger
from utils.py_ui_config import PyUiConfig

from .core.activity import read_intervals
from .core.board import describe, refresh
from .core.history import load_card, stamp
from .core.history_view import history_view
from .core.model import SLOTS, Game, fold_intervals, fold_quest
from .core.progress import evaluate
from .core.strings import Strings
from .core.store import append_history, load_state, save_state
from .core.suggest import suggest
from .device import device_name
from .ui import screens
from .ui.library import Library, paths
from .ui.timing import timed


def _log():
    return PyUiLogger.get_logger()


def _save(state_path, slots):
    try:
        save_state(state_path, slots)
    except OSError as e:
        _log().warning(f"Quests: could not save state: {e}")
        return False
    return True


def _append(history_path, record):
    try:
        append_history(history_path, record)
    except OSError as e:
        _log().warning(f"Quests: could not append history: {e}")


def _strings():
    try:
        return Strings.load(Strings.DEFAULT_DIR, PyUiConfig.get_language())
    except Exception as e:
        _log().warning(f"Quests: could not load strings, using English: {e}")
        return Strings.english(Strings.DEFAULT_DIR)


def _rows(slots, intervals, now, strings):
    rows = []
    for slot in SLOTS:
        quest = slots.get(slot)
        rows.append(describe(quest, evaluate(quest, intervals, now), strings) if quest else (strings.get("noQuest"), ""))
    return rows


def _pick_game(quest, intervals, library, now, rng, strings):
    """Returns the game to launch, or None to go back to the board."""
    if quest.type == "game_time" and quest.game and quest.system and quest.title:
        # The quest names its game and the open-time check already found it: no scan needed.
        return Game(quest.game, quest.system, quest.title, quest.system_label or quest.system)
    exclude = frozenset()
    asked_other = False
    screens.show_loading(strings)  # the first catalog scan can take a while
    while True:
        with timed("suggest"):
            suggestion = suggest(quest, intervals, library.catalog(), now, rng, exclude)
        if suggestion is None:
            return None
        game = suggestion.game
        _log().info(f"Quests: suggest {game.game} launch_now={suggestion.launch_now}")
        if suggestion.launch_now and not asked_other:
            return game
        choice = screens.prompt_suggestion(strings, game)
        if choice == "start":
            return game
        if choice == "back":
            return None
        asked_other = True
        exclude = exclude | {game.game}


def run():
    _log().info("Quests: opened")
    opened = time.monotonic()
    with timed("strings"):
        strings = _strings()
    screens.show_loading(strings)
    rng = random.Random()
    activity_path, state_path, history_path, card_path, catalog_path = paths()
    library = Library(catalog_path)

    now = int(time.time())
    with timed("launch_files"):
        launch_files = library.launch_files()
    with timed("activity"):
        intervals = fold_intervals(read_intervals(activity_path), launch_files)
    loaded = {slot: fold_quest(q, launch_files) for slot, q in load_state(state_path).items()}
    with timed("refresh"):
        slots, completions = refresh(loaded, intervals, library.catalog, library.recents, now, rng, library.systems)
    # State first: if it can't be saved, skip history so the completion isn't appended
    # again on every open.
    saved = _save(state_path, slots)
    if completions and saved:
        card = load_card(card_path)
        device = device_name(card["name"])
    for completion in completions:
        _log().info(f"Quests: completed {completion.quest.type}")
        if saved:
            _append(history_path, stamp(completion.record, completion.slot, card["card"], device))
    for completion in completions:
        title, _ = describe(completion.quest, completion.progress, strings)
        screens.confirm_completion(strings, strings.get("questComplete"), title)

    _log().warning(f"Quests: time to board {(time.monotonic() - opened) * 1000:.0f}ms")
    index = 0
    while True:
        _log().info(f"Quests: board {len(slots)}")
        action, index = screens.show_board(strings, _rows(slots, intervals, now, strings), index)
        if action == "back":
            break
        if action == "history":
            screens.show_history(strings, *history_view(history_path, strings))
            continue
        quest = slots.get(SLOTS[index])
        if quest is None:
            continue
        game = _pick_game(quest, intervals, library, now, rng, strings)
        if game is None:
            continue
        screens.show_launching(strings, describe(quest, evaluate(quest, intervals, now), strings)[0], game)
        if saved:
            _save(state_path, slots)
        else:
            _log().warning("Quests: state could not be saved at open; skipping pre-launch save")
        _log().info(f"Quests: launching {game.game}")
        if library.launch(game):
            break
        _log().warning(f"Quests: could not launch {game.game}; back to board")

    _log().info("Quests: closed")
