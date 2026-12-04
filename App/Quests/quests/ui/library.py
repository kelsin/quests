"""The game library and file locations, read through PyUI."""

import os

from controller.controller import Controller
from devices.device import Device
from menus.games.in_game_menu_listener import InGameMenuListener
from menus.games.utils.recents_manager import RecentsManager
from menus.games.utils.rom_select_options_builder import get_rom_select_options_builder
from display.display import Display
from utils.py_ui_config import PyUiConfig

from ..core.model import Game, game_id

_DEFAULT_ACTIVITY_LOG = "/mnt/SDCARD/Saves/spruce/activity.jsonl"


def paths() -> "tuple[str, str, str]":
    """(activity log, state file, history file)."""
    activity = PyUiConfig.get_activity_log_path() or _DEFAULT_ACTIVITY_LOG
    saves = os.path.dirname(os.path.dirname(activity))
    return (
        activity,
        os.path.join(saves, "spruce-quests.json"),
        os.path.join(saves, "spruce-quests-history.jsonl"),
    )


class Library:
    def __init__(self):
        self._games: "list[Game] | None" = None
        self._roms: dict = {}

    def _include(self, name, path, display_name=""):
        return not os.path.isdir(path)

    def _collect(self, system, directory=None) -> list:
        builder = get_rom_select_options_builder()
        out = []
        for entry in builder.build_rom_list(system, self._include, subfolder=directory):
            rom = entry.get_value()
            if os.path.isdir(rom.rom_file_path):
                out.extend(self._collect(system, rom.rom_file_path))
            else:
                out.append(rom)
        return out

    def catalog(self) -> "list[Game]":
        if self._games is None:
            builder = get_rom_select_options_builder()
            games = []
            for system in Device.get_device().get_game_system_utils().get_active_systems():
                for rom in self._collect(system):
                    gid = game_id(rom.rom_file_path)
                    if gid is None or gid.count("/") < 2:
                        continue
                    self._roms[gid] = rom
                    games.append(
                        Game(gid, gid.split("/")[1], builder.resolve_display_name(rom), system.display_name)
                    )
            self._games = games
        return self._games

    def recents(self) -> frozenset:
        ids = (game_id(r.rom_file_path) for r in RecentsManager.get_recents())
        return frozenset(i for i in ids if i)

    def launch(self, game: Game) -> None:
        self.catalog()
        rom = self._roms[game.game]
        RecentsManager.add_game(rom)
        game_thread = Device.get_device().run_game(rom)
        if game_thread is not None:
            InGameMenuListener().game_launched(game_thread, rom)
            Controller.clear_input_queue()
        Display.reinitialize()
