"""Quest screens built from PyUI views."""

from contextlib import contextmanager

from controller.controller import Controller
from controller.controller_inputs import ControllerInput
from display.display import Display
from menus.common.bottom_bar import BottomBarHint
from views.grid_or_list_entry import GridOrListEntry
from views.view_creator import ViewCreator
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


@contextmanager
def loading(strings):
    """Show a loading message while a long scan blocks; keeps the screensaver off meanwhile."""
    Display.display_message(strings.get("loading"))
    Controller.hold_screensaver(True)
    try:
        yield
    finally:
        Controller.hold_screensaver(False)


def confirm_completion(strings, title: str, summary: str) -> None:
    _wait(
        strings,
        [GridOrListEntry(primary_text=title, description=summary, value="ok")],
        [ControllerInput.A, ControllerInput.B],
    )


def show_board(strings, rows: "list[tuple[str, str]]", selected_index: int = 0) -> "int | None":
    options = [GridOrListEntry(primary_text=t, description=d or None, value=i) for i, (t, d) in enumerate(rows)]
    selected = _wait(strings, options, [ControllerInput.A, ControllerInput.B], selected_index)
    return selected.get_index() if selected.get_input() == ControllerInput.A else None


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
