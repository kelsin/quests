import random
import time

from utils.logger import PyUiLogger

from .core.activity import read_intervals
from .core.board import describe, refresh
from .core.model import SLOTS
from .core.progress import evaluate
from .core.store import append_history, load_state, save_state
from .core.suggest import suggest
from .ui import screens
from .ui.library import Library, paths

NO_QUEST = ("No quest available", "")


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


def _rows(slots, intervals, now):
    rows = []
    for slot in SLOTS:
        quest = slots.get(slot)
        rows.append(describe(quest, evaluate(quest, intervals, now)) if quest else NO_QUEST)
    return rows


def _pick_game(quest, intervals, library, now, rng):
    """Returns the game to launch, or None to go back to the board."""
    exclude = frozenset()
    asked_other = False
    while True:
        suggestion = suggest(quest, intervals, library.catalog(), now, rng, exclude)
        if suggestion is None:
            return None
        game = suggestion.game
        _log().info(f"Quests: suggest {game.game} launch_now={suggestion.launch_now}")
        if suggestion.launch_now and not asked_other:
            return game
        choice = screens.prompt_suggestion(game)
        if choice == "start":
            return game
        if choice == "back":
            return None
        asked_other = True
        exclude = exclude | {game.game}


def run():
    _log().info("Quests: opened")
    rng = random.Random()
    library = Library()
    activity_path, state_path, history_path = paths()

    now = int(time.time())
    intervals = read_intervals(activity_path)
    slots, completions = refresh(load_state(state_path), intervals, library.catalog, library.recents, now, rng, library.systems)
    # State first: if it can't be saved, skip history so the completion isn't appended
    # again on every open.
    saved = _save(state_path, slots)
    for completion in completions:
        _log().info(f"Quests: completed {completion.quest.type}")
        if saved:
            _append(history_path, completion.record)
    for completion in completions:
        title, _ = describe(completion.quest, completion.progress)
        screens.confirm_completion("Quest complete", title)

    index = 0
    while True:
        _log().info(f"Quests: board {len(slots)}")
        index = screens.show_board(_rows(slots, intervals, now), index)
        if index is None:
            break
        quest = slots.get(SLOTS[index])
        if quest is None:
            continue
        game = _pick_game(quest, intervals, library, now, rng)
        if game is None:
            continue
        _save(state_path, slots)
        _log().info(f"Quests: launching {game.game}")
        library.launch(game)
        break

    _log().info("Quests: closed")
