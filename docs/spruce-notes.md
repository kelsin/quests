# spruce notes

What was learned about spruceOS while designing this app. Paths are relative to a spruceOS
checkout unless they start with `/mnt/SDCARD`.

## App discovery

PyUI lists every `/mnt/SDCARD/App/<dir>/config.json` (`App/PyUI/main-ui/apps/miyoo/miyoo_app_finder.py`).
There is no origin check, so a third-party folder in `App/` shows up like a built-in app.

## Three app modes

1. `launch` script: PyUI exits, the script runs, PyUI restarts.
2. `launch` plus `"launchInPyUI": true`: the shell script runs as a child of PyUI.
3. `"pyuiEntry": "module:func"`: Python runs inside PyUI's process. This is what Quests uses
   (`"pyuiEntry": "quests.app:run"`).

Contract for mode 3: `App/PyUI/docs/apps_in_pyui_readme.txt`. Before returning, join threads,
remove hooks and handlers, and close files. PyUI unloads the app's modules afterwards.

## Update safety

spruce updates delete only apps listed in `APP_DELETE_LIST` (`App/-Updater/delete_files.sh`);
unknown apps survive. There is no app-download mechanism: ThemeGarden downloads themes and
Game Nursery downloads games.

## Play data

`/mnt/SDCARD/Saves/spruce/activity.jsonl`, written by `log_activity_event`
(`spruce/scripts/helperFunctions.sh`). One JSON object per line:

```
{"ts":<epoch>,"event":"START"|"STOP","app":"Roms/<SYSTEM>/<path>"|"App/<name>/launch.sh"|"PyUI","pid":N}
```

Writers: `spruce/scripts/principal.sh`, `spruce/scripts/run_app_in_pyui.sh`,
`spruce/scripts/sleep_helper.sh` (sleep writes STOP, wake writes START) and
`spruce/scripts/save_poweroff.sh`.

- A crash or battery death leaves a START with no STOP; the reader drops it.
- PyUI's `ActivityLog` (`App/PyUI/main-ui/utils/activity/activity_log.py`) pairs START with STOP
  per app. We do not import it; `App/Quests/quests/core/activity.py` does the same pairing.
- The log has paths, not titles. A game is `Roms/<SYSTEM>/<file>`.

## Recents

`get_recents_path()` is defined per device (`App/PyUI/main-ui/devices/abstract_device.py`,
overridden e.g. in `devices/trimui/trim_ui_device.py`); an example value is
`/mnt/SDCARD/Saves/pyui-recents.json`. It is capped at 1000 entries and has no timing, so it
cannot answer "played for 30 minutes".

## Achievements

The Cheevos app and `App/PyUI/main-ui/menus/games/utils/cheevos_progress.py`, when
RetroAchievements is enabled.

## Quest completion is retroactive

The app is not running during play. It evaluates the log when opened, counting sessions that
start after a quest's assignment time.

## Own state

`Saves/spruce-quests.json`, nested JSON.

## Why a separate repo

Own release cadence, and no upstream review of a design-opinionated feature. The cost is
coupling to unstable PyUI internals, hence the adapter rule (only `quests/app.py` imports PyUI)
and the daily CI against spruce `Development`.

To upstream later, add the `Quests` folder to `APP_DELETE_LIST` in `App/-Updater/delete_files.sh`
so spruce updates manage it.

## Icons

70x70 transparent PNG, single gold `#d7b45f`, about 4 px rounded strokes, no fill, about 50 px
of content. Themes may ship per-resolution copies at `icons_<res>/app/<icon>.png`; otherwise
`AppUtils.get_icon` falls back to the PNG in the app folder. `scripts/render_icon.py` (Pillow,
8x supersampled) is the icon's source; there is no SVG.

## CI target

Daily CI uses a shallow sparse clone of `spruceUI/spruceOS@Development` (`App/PyUI Themes Saves`,
tens of MB, includes `desktop.py`) rather than the latest nightly 7z (about 1.7 GB per download,
needs selective extraction and caching, and nightlies are triggered manually). Trade-off: it
tests unreleased code, so rare false alarms or misses against released builds are accepted.

## Test SD card and desktop.py

- The test SD card holds only `App/PyUI`, `App/Quests`, `Themes` and `Saves` (from
  `scripts/make-sdcard.sh`; `Themes` is copied so PyUI's in-place theme conversion for unusual
  `--res` never writes into the spruce checkout, the rest are symlinks); no `Emu/` or `spruce/` is needed.
- The Apps list is then Activity Tracker, Boxart Scraper, Quests (sorted by label), so the smoke
  path is `right,right,a` (Apps) then `down,down,a` (Quests). `scripts/smoke.py` hard-codes this.
- Native apps run under `desktop.py`. PyUI logs only WARNING and above unless
  `menuOptions."System Settings".verbosePyuiLogging.selected == "True"` in
  `<data>/Saves/spruce/spruce-config.json`; the smoke test pre-seeds that to see the app's INFO lines.
- Desktop runner docs: `App/PyUI/docs/desktop_readme.txt`.
