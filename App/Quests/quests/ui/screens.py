"""Quest screens built from PyUI views."""

from controller.controller_inputs import ControllerInput
from menus.language.language import Language
from views.grid_or_list_entry import GridOrListEntry
from views.view_creator import ViewCreator
from views.view_type import ViewType

from ..core.model import Game


def _title():
    return Language.label("questsTitle", "Quests")


def _wait(options, inputs, selected_index=0):
    view = ViewCreator.create_view(
        view_type=ViewType.ICON_AND_DESC,
        top_bar_text=_title(),
        options=options,
        selected_index=selected_index,
    )
    while True:
        selected = view.get_selection(inputs)
        if selected is not None and selected.get_input() in inputs:
            return selected


def confirm_completion(title: str, summary: str) -> None:
    _wait(
        [GridOrListEntry(primary_text=title, description=summary, value="ok")],
        [ControllerInput.A, ControllerInput.B],
    )


def show_board(rows: "list[tuple[str, str]]", selected_index: int = 0) -> "int | None":
    options = [GridOrListEntry(primary_text=t, description=d or None, value=i) for i, (t, d) in enumerate(rows)]
    selected = _wait(options, [ControllerInput.A, ControllerInput.B], selected_index)
    return selected.get_index() if selected.get_input() == ControllerInput.A else None


def prompt_suggestion(game: Game) -> str:
    options = [
        GridOrListEntry(
            primary_text=game.title,
            description=f"{game.system_label}  |  A: Start  X: Another  B: Back",
            value=game.game,
        )
    ]
    selected = _wait(options, [ControllerInput.A, ControllerInput.X, ControllerInput.B])
    return {ControllerInput.A: "start", ControllerInput.X: "another"}.get(selected.get_input(), "back")
