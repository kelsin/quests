from controller.controller_inputs import ControllerInput
from menus.language.language import Language
from utils.logger import PyUiLogger
from views.grid_or_list_entry import GridOrListEntry
from views.view_creator import ViewCreator
from views.view_type import ViewType


def run():
    PyUiLogger.get_logger().info("Quests: opened")

    view = ViewCreator.create_view(
        view_type=ViewType.ICON_AND_DESC,
        top_bar_text=Language.label("questsTitle", "Quests"),
        options=[
            GridOrListEntry(
                primary_text=Language.label("questsNone", "No quests yet"),
                value=None,
            )
        ],
        selected_index=0,
    )

    while True:
        selected = view.get_selection([ControllerInput.B])
        if selected is not None and selected.get_input() == ControllerInput.B:
            break

    PyUiLogger.get_logger().info("Quests: closed")
