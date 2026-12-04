from quests.core.activity import Interval
from quests.core.model import Quest, fold_id, fold_intervals, fold_quest

LAUNCH = {"PSP": "EBOOT.PBP", "EASYRPG": "RPG_RT.ldb", "COCO": "xroar"}


def test_psp_folder_game_folds_to_directory():
    assert fold_id("Roms/PSP/Games/Foo/EBOOT.PBP", LAUNCH) == "Roms/PSP/Games/Foo"


def test_easyrpg_nested_subfolder_folds():
    assert fold_id("Roms/EASYRPG/A/B/Game/RPG_RT.ldb", LAUNCH) == "Roms/EASYRPG/A/B/Game"


def test_other_system_with_same_basename_not_folded():
    assert fold_id("Roms/GBA/Foo/EBOOT.PBP", LAUNCH) == "Roms/GBA/Foo/EBOOT.PBP"


def test_launch_file_directly_under_system_not_folded():
    assert fold_id("Roms/PSP/EBOOT.PBP", LAUNCH) == "Roms/PSP/EBOOT.PBP"


def test_plain_rom_not_folded():
    assert fold_id("Roms/GBA/a.gba", LAUNCH) == "Roms/GBA/a.gba"


def test_empty_launch_table_is_noop():
    assert fold_id("Roms/PSP/Games/Foo/EBOOT.PBP", {}) == "Roms/PSP/Games/Foo/EBOOT.PBP"


def test_fold_intervals_folds_roms_apps_only():
    ivs = [
        Interval("Roms/PSP/Games/Foo/EBOOT.PBP", 1, 2),
        Interval("Roms/GBA/a.gba", 3, 4),
        Interval("App/Quests/launch.sh", 5, 6),
        Interval("PyUI", 7, 8),
    ]
    assert fold_intervals(ivs, LAUNCH) == [
        Interval("Roms/PSP/Games/Foo", 1, 2),
        Interval("Roms/GBA/a.gba", 3, 4),
        Interval("App/Quests/launch.sh", 5, 6),
        Interval("PyUI", 7, 8),
    ]


def test_fold_intervals_empty_table_is_noop():
    assert fold_intervals([], LAUNCH) == []
    ivs = [Interval("Roms/PSP/Games/Foo/EBOOT.PBP", 1, 2)]
    assert fold_intervals(ivs, {}) == ivs


def test_fold_quest_folds_game_and_prior_recents():
    q = Quest("new_game", 5, game="Roms/PSP/Games/Foo/EBOOT.PBP",
              prior_recents=("Roms/PSP/Games/Foo/EBOOT.PBP", "Roms/GBA/a.gba"))
    out = fold_quest(q, LAUNCH)
    assert out.game == "Roms/PSP/Games/Foo"
    assert out.prior_recents == ("Roms/PSP/Games/Foo", "Roms/GBA/a.gba")
    assert out.type == "new_game" and out.assigned_at == 5


def test_fold_quest_unchanged_returns_same_object():
    q = Quest("game_time", 5, game="Roms/GBA/a.gba", prior_recents=("Roms/GBA/b.gba",))
    assert fold_quest(q, LAUNCH) is q
    q2 = Quest("play_time", 5)
    assert fold_quest(q2, LAUNCH) is q2
    assert fold_quest(Quest("game_time", 5, game="Roms/PSP/G/EBOOT.PBP"), {}).game == "Roms/PSP/G/EBOOT.PBP"
