"""Quest screens built from PyUI views."""

from controller.controller_inputs import ControllerInput
from display.display import Display
from menus.common.bottom_bar import BottomBarHint
from menus.language.language import Language
from views.grid_or_list_entry import GridOrListEntry
from views.view_creator import ViewCreator
from themes.theme import Theme
from views.view_type import ViewType

from ..core.model import Game


def _wait(strings, options, inputs, selected_index=0, hints=None):
    view = ViewCreator.create_view(
        view_type=ViewType.ICON_AND_DESC,
        top_bar_text=strings.get("title"),
        options=options,
        selected_index=selected_index,
    )
    if hints:
        view.set_bottom_bar_hints_provider(hints)
    while True:
        selected = view.get_selection(inputs)
        if selected is not None and selected.get_input() in inputs:
            return selected


def show_loading(strings) -> None:
    Display.display_message(strings.get("loading"), 0)


def show_launching(strings, quest_title: str, game: Game) -> None:
    Display.display_message_multiline([quest_title, strings.get("launching", game=game.title), game.system_label], 0)


def confirm_completion(strings, title: str, summary: str) -> None:
    _wait(
        strings,
        [GridOrListEntry(primary_text=title, description=summary, value="ok")],
        [ControllerInput.A, ControllerInput.B],
    )


def show_board(strings, rows: "list[tuple[str, str]]", selected_index: int = 0) -> "tuple[str, int]":
    """Returns ("open", index), ("history", index) or ("back", index)."""
    options = [GridOrListEntry(primary_text=t, description=d or None, value=i) for i, (t, d) in enumerate(rows)]
    # Passing hints replaces PyUI's defaults, so restate its A/B hints beside ours.
    hints = [
        BottomBarHint(ControllerInput.A, Language.label("confirmText", Theme.confirm_text())),
        BottomBarHint(ControllerInput.X, strings.get("history")),
        BottomBarHint(ControllerInput.B, Language.label("backText", Theme.back_text())),
    ]
    selected = _wait(
        strings, options, [ControllerInput.A, ControllerInput.X, ControllerInput.B], selected_index, hints=lambda entry: hints
    )
    action = {ControllerInput.A: "open", ControllerInput.X: "history"}.get(selected.get_input(), "back")
    return action, selected.get_index()


def show_history(strings, rows: "list[tuple[str, str]]", details: "list[list[str]]") -> None:
    """rows are (title, when); details[i] are the lines shown when row i is selected."""
    if not rows:
        confirm_completion(strings, strings.get("history"), strings.get("historyEmpty"))
        return
    options = [GridOrListEntry(primary_text=t, description=d, value=i) for i, (t, d) in enumerate(rows)]
    index = 0
    while True:
        selected = _wait(strings, options, [ControllerInput.A, ControllerInput.B], index)
        if selected.get_input() != ControllerInput.A:
            return
        index = selected.get_index()
        lines = [GridOrListEntry(primary_text=line, description=None, value=n) for n, line in enumerate(details[index])]
        _wait(strings, lines, [ControllerInput.A, ControllerInput.B])


def prompt_suggestion(strings, game: Game) -> str:
    options = [
        GridOrListEntry(
            primary_text=game.title,
            description=strings.get("promptDesc", system=game.system_label, hint=strings.get("promptHint")),
            value=game.game,
        )
    ]
    hints = [
        BottomBarHint(ControllerInput.A, strings.get("start")),
        BottomBarHint(ControllerInput.X, strings.get("another")),
        BottomBarHint(ControllerInput.B, strings.get("back")),
    ]
    selected = _wait(strings, options, [ControllerInput.A, ControllerInput.X, ControllerInput.B], hints=hints)
    return {ControllerInput.A: "start", ControllerInput.X: "another"}.get(selected.get_input(), "back")
