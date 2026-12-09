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

from ..core.catalog_cache import load_cache, save_cache, signature
from ..core.model import Game, fold_id, game_id
from .timing import timed

_DEFAULT_ACTIVITY_LOG = "/mnt/SDCARD/Saves/spruce/activity.jsonl"


def paths() -> "tuple[str, str, str, str, str]":
    """(activity log, state file, history file, card file, catalog cache)."""
    activity = PyUiConfig.get_activity_log_path() or _DEFAULT_ACTIVITY_LOG
    saves = os.path.dirname(os.path.dirname(activity))
    return (
        activity,
        os.path.join(saves, "quests.json"),
        os.path.join(saves, "quests-history.jsonl"),
        os.path.join(saves, "quests-card.json"),
        os.path.join(saves, "quests-catalog.json"),
    )


class Library:
    def __init__(self, cache_path=None):
        self._games: "list[Game] | None" = None
        self._origin: dict = {}  # game id -> (game system, ROM path)
        self._cache_path = cache_path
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

    def _scan_system(self, builder, system) -> "list[tuple[Game, str]]":
        found = []
        for rom in self._collect(system):
            gid = game_id(rom.rom_file_path)
            if gid is None or gid.count("/") < 2:
                continue
            found.append((Game(gid, gid.split("/")[1], builder.resolve_display_name(rom), system.display_name), rom.rom_file_path))
        return found

    def _scan(self, names=None) -> "list[Game]":
        """Games of the active systems, or only those whose ROM folder is in `names`.

        A system whose folders are unchanged since the last scan comes from the cache.
        """
        wanted = [
            system
            for system in Device.get_device().get_game_system_utils().get_active_systems()
            if names is None or any(os.path.basename(p) in names for p in system.folder_paths)
        ]
        cache = load_cache(self._cache_path) if self._cache_path else {}
        games = []
        pending = []
        for system in wanted:
            key = "|".join(system.folder_paths)
            with timed(f"signature {system.display_name}"):
                sig = signature(system.folder_paths)
            entry = cache.get(key)
            if entry is not None and entry["sig"] == sig:
                for row in entry["games"]:
                    games.append(Game(*row[:4]))
                    self._origin[row[0]] = (system, row[4])
            else:
                pending.append((system, key, sig))
        if pending:
            builder = get_rom_select_options_builder()
            for system, key, sig in pending:
                with timed(f"scan {system.display_name}"):
                    found = self._scan_system(builder, system)
                for game, path in found:
                    self._origin[game.game] = (system, path)
                    games.append(game)
                cache[key] = {"sig": sig, "games": [[*g, p] for g, p in found]}
            if self._cache_path:
                try:
                    save_cache(self._cache_path, cache)
                except OSError as e:
                    PyUiLogger.get_logger().warning(f"Quests: could not save catalog cache: {e}")
        return games

    def catalog(self) -> "list[Game]":
        if self._games is None:
            with timed("catalog"):
                self._games = self._scan()
        return self._games

    def systems(self, names) -> "list[Game]":
        """Games of just the named ROM folders (not kept in memory)."""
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
        if game.game not in self._origin:
            self.systems([game.system])  # just the game's system, not the whole library
        if game.game not in self._origin:
            self.catalog()
        system, path = self._origin[game.game]
        if not os.path.exists(path):
            PyUiLogger.get_logger().warning(f"Quests: ROM missing for {game.game}")
            return False
        rom = RomInfo(system, path)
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
