"""The game library and file locations, read through PyUI."""

import os

from controller.controller import Controller
from devices.device import Device
from menus.games.in_game_menu_listener import InGameMenuListener
from menus.games.utils.recents_manager import RecentsManager
from menus.games.utils.rom_info import RomInfo
from menus.games.utils.rom_select_options_builder import get_rom_select_options_builder
from display.display import Display
from utils.logger import PyUiLogger
from utils.py_ui_config import PyUiConfig

from ..core.model import Game, fold_id, game_id
from .timing import timed

_DEFAULT_ACTIVITY_LOG = "/mnt/SDCARD/Saves/spruce/activity.jsonl"


def paths() -> "tuple[str, str, str, str]":
    """(activity log, state file, history file, card file)."""
    activity = PyUiConfig.get_activity_log_path() or _DEFAULT_ACTIVITY_LOG
    saves = os.path.dirname(os.path.dirname(activity))
    return (
        activity,
        os.path.join(saves, "quests.json"),
        os.path.join(saves, "quests-history.jsonl"),
        os.path.join(saves, "quests-card.json"),
    )


class Library:
    def __init__(self):
        self._games: "list[Game] | None" = None
        self._roms: dict = {}
        self._launch_files: "dict[str, str] | None" = None

    @staticmethod
    def _include(name, path, display_name=""):
        # build_rom_list applies this filter to folder entries too; rejecting them
        # would stop _collect from ever recursing into subfolders.
        return True

    def _collect(self, system, directory=None) -> list:
        builder = get_rom_select_options_builder()
        out = []
        for entry in builder.build_rom_list(system, self._include, subfolder=directory):
            rom = entry.get_value()
            launch_file = rom.game_system.game_system_config.subfolder_launch_file()
            if os.path.isdir(rom.rom_file_path) and launch_file and os.path.isfile(os.path.join(rom.rom_file_path, launch_file)):
                out.append(rom)
            elif os.path.isdir(rom.rom_file_path):
                out.extend(self._collect(system, rom.rom_file_path))
            else:
                out.append(rom)
        return out

    def _scan(self, names=None) -> "list[Game]":
        """Games of the active systems, or only those whose ROM folder is in `names`."""
        builder = get_rom_select_options_builder()
        games = []
        for system in Device.get_device().get_game_system_utils().get_active_systems():
            if names is not None and not any(os.path.basename(p) in names for p in system.folder_paths):
                continue
            with timed(f"scan {system.display_name}"):
                roms = self._collect(system)
            for rom in roms:
                gid = game_id(rom.rom_file_path)
                if gid is None or gid.count("/") < 2:
                    continue
                self._roms[gid] = rom
                games.append(Game(gid, gid.split("/")[1], builder.resolve_display_name(rom), system.display_name))
        return games

    def catalog(self) -> "list[Game]":
        if self._games is None:
            with timed("catalog"):
                self._games = self._scan()
        return self._games

    def systems(self, names) -> "list[Game]":
        """Games of just the named ROM folders (not cached)."""
        with timed("systems"):
            return self._scan(frozenset(names))

    def launch_files(self) -> "dict[str, str]":
        """ROM folder name -> launch file, for active systems that launch a folder."""
        if self._launch_files is None:
            found = {}
            for system in Device.get_device().get_game_system_utils().get_active_systems():
                launch_file = system.game_system_config.subfolder_launch_file()
                if launch_file:
                    for folder in system.folder_paths:
                        found[os.path.basename(folder)] = launch_file
            self._launch_files = found
        return self._launch_files

    def recents(self) -> frozenset:
        launch_files = self.launch_files()
        ids = (fold_id(i, launch_files) for i in (game_id(r.rom_file_path) for r in RecentsManager.get_recents()) if i)
        return frozenset(i for i in ids if i)

    def launch(self, game: Game) -> bool:
        """Launch the game; False (nothing launched) if a folder game's launch file is gone."""
        if game.game not in self._roms:
            self.systems([game.system])  # just the game's system, not the whole library
        if game.game not in self._roms:
            self.catalog()
        rom = self._roms[game.game]
        if os.path.isdir(rom.rom_file_path):
            # Mirrors roms_menu_common.launched_via_special_case: run the folder's launch file.
            launch_file = rom.game_system.game_system_config.subfolder_launch_file()
            target = os.path.join(rom.rom_file_path, launch_file) if launch_file else None
            if not target or not os.path.isfile(target):
                PyUiLogger.get_logger().warning(f"Quests: launch file missing for {game.game}")
                return False
            RecentsManager.add_game(rom)
            rom = RomInfo(rom.game_system, target)
        else:
            RecentsManager.add_game(rom)
        game_thread = Device.get_device().run_game(rom)
        if game_thread is not None:
            InGameMenuListener().game_launched(game_thread, rom)
            Controller.clear_input_queue()
        Display.reinitialize()
        return True
