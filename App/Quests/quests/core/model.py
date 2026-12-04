"""Quest data model and constants. Stdlib only."""

from dataclasses import dataclass, replace
from typing import NamedTuple

from .activity import Interval

PLAY_TIME_S = 1800
SYSTEM_TIME_S = 1200
GAME_TIME_S = 600
VARIETY_COUNT = 3
VARIETY_PER_GAME_S = 600
SAMPLER_COUNT = 3
SAMPLER_PER_GAME_S = 600
COMEBACK_S = 1200
COMEBACK_ABSENCE_S = 2592000
NEW_GAME_S = 1200
MIN_SYSTEM_GAMES = 5

SLOTS = ("play_time", "system_time", "game_time", "bonus")
BONUS_TYPES = ("variety", "sampler", "comeback", "new_game")
QUEST_TYPES = SLOTS[:3] + BONUS_TYPES


class Game(NamedTuple):
    game: str  # Roms-relative id
    system: str
    title: str
    system_label: str


@dataclass(frozen=True)
class Quest:
    type: str
    assigned_at: int
    system: str | None = None
    system_label: str | None = None
    game: str | None = None
    title: str | None = None
    prior_recents: tuple[str, ...] = ()

    def to_json(self) -> dict:
        d = {"type": self.type, "assigned_at": self.assigned_at}
        for key in ("system", "system_label", "game", "title"):
            value = getattr(self, key)
            if value is not None:
                d[key] = value
        if self.prior_recents:
            d["prior_recents"] = list(self.prior_recents)
        return d

    @staticmethod
    def from_json(d: dict) -> "Quest":
        if not isinstance(d, dict):
            raise ValueError("quest must be an object")
        qtype = d.get("type")
        if qtype not in QUEST_TYPES:
            raise ValueError(f"bad quest type: {qtype!r}")
        assigned_at = d.get("assigned_at")
        if isinstance(assigned_at, bool) or not isinstance(assigned_at, int):
            raise ValueError("assigned_at must be an int")
        strs = {}
        for key in ("system", "system_label", "game", "title"):
            value = d.get(key)
            if value is not None and not isinstance(value, str):
                raise ValueError(f"{key} must be a string")
            strs[key] = value
        recents = d.get("prior_recents", [])
        if not isinstance(recents, list) or not all(isinstance(r, str) for r in recents):
            raise ValueError("prior_recents must be a list of strings")
        return Quest(type=qtype, assigned_at=assigned_at, prior_recents=tuple(recents), **strs)


def game_id(path: str) -> str | None:
    """Roms-relative id from a path with a 'Roms' directory (last one), else None.

    'Roms/' must start the path or follow a '/', so '.../MyRoms/x' is not a match.
    """
    idx = path.rfind("/Roms/")
    if idx >= 0:
        return path[idx + 1 :]
    return path if path.startswith("Roms/") else None


def fold_id(gid: str, launch_files: "dict[str, str]") -> str:
    """Fold a folder-launched game's logged file id to its folder id.

    'Roms/<SYS>/.../<dir>/<launch_file>' becomes 'Roms/<SYS>/.../<dir>' when
    launch_files maps <SYS> to <launch_file>. At least one directory must sit
    between <SYS> and the file, so 'Roms/<SYS>/<launch_file>' is left alone.
    """
    parts = gid.split("/")
    if len(parts) < 4 or parts[0] != "Roms":
        return gid
    if launch_files.get(parts[1]) != parts[-1]:
        return gid
    return "/".join(parts[:-1])


def fold_intervals(intervals, launch_files: "dict[str, str]") -> "list[Interval]":
    """Apply fold_id to every 'Roms/' interval; other apps pass through unchanged."""
    return [
        iv._replace(app=fold_id(iv.app, launch_files)) if iv.app.startswith("Roms/") else iv
        for iv in intervals
    ]


def fold_quest(quest: Quest, launch_files: "dict[str, str]") -> Quest:
    """Fold a saved quest's game and prior_recents ids (v0.1.0 saved inner files)."""
    game = fold_id(quest.game, launch_files) if quest.game else quest.game
    recents = tuple(fold_id(r, launch_files) for r in quest.prior_recents)
    if game == quest.game and recents == quest.prior_recents:
        return quest
    return replace(quest, game=game, prior_recents=recents)
