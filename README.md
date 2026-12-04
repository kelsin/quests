# spruce-quests

[![CI](https://github.com/kelsin/spruce-quests/actions/workflows/ci.yml/badge.svg)](https://github.com/kelsin/spruce-quests/actions/workflows/ci.yml)
[![spruce Development smoke](https://github.com/kelsin/spruce-quests/actions/workflows/spruce-dev.yml/badge.svg)](https://github.com/kelsin/spruce-quests/actions/workflows/spruce-dev.yml)

"Quests" is an app for [spruceOS](https://github.com/spruceUI/spruceOS) handhelds. The goal is
to assign quests ("play X for 30 minutes", "play 3 SNES games this week") and mark them done
from on-device play data. This is the skeleton: an empty Quests screen (B returns), an icon,
a reader for spruce's play log, and CI that keeps the app working against spruce `Development`.
No quest types exist yet.

It is a native PyUI app (`pyuiEntry`), so it runs inside PyUI's own process.

## Install

Copy the `App/Quests` folder to the `App/` folder of the SD card, so it ends up as
`/mnt/SDCARD/App/Quests`. spruce updates leave apps it does not know about alone.

## Develop

Requires [uv](https://docs.astral.sh/uv/) and a local spruceOS checkout (default `~/src/spruceOS`).
spruce is only read, never modified.

```sh
uv sync                                  # Python 3.10, pytest, pillow, pysdl2
scripts/dev.sh [spruce-checkout]         # windowed PyUI desktop with Quests installed
uv run python scripts/render_icon.py     # regenerate App/Quests/quests.png
```

`scripts/dev.sh` builds a test SD card under `.scratch/dev/` (`scripts/make-sdcard.sh`; symlinks,
except `Themes` which is copied) and runs spruce's `desktop.py` against it. Extra arguments go to
`desktop.py` but only after the checkout path: `scripts/dev.sh ~/src/spruceOS --res 1280x720`.

## Test

```sh
uv run pytest                                                  # unit tests
uv run python scripts/smoke.py --spruce ~/src/spruceOS         # headless PyUI smoke test
```

The smoke test builds a card with fixture ROMs (6 GBA, 1 SFC, 1 MD) and seeds a
`play_time` quest plus a 1900 s play session. It opens Apps, then Quests, dismisses the
completion confirm, opens the `play_time` row's game suggestion, then backs out. It fails
on an app error in `pyui.log`, a missing `Quests:` marker (completed, board, suggest,
closed), a history file without one `play_time` record, or screens that do not change. Screenshots (`apps`, `board`, `suggest`, `back`) land in
`.scratch/smoke/shots/`.

## CI

- **CI** (`.github/workflows/ci.yml`): every push and pull request runs the unit tests on
  Python 3.10 and checks that `App/Quests/quests/core` imports no PyUI modules.
- **spruce Development smoke** (`.github/workflows/spruce-dev.yml`): daily, and on demand,
  sparse-clones `spruceUI/spruceOS@Development` and runs the smoke test. Screenshots and
  `pyui.log` are uploaded as an artifact.

A red daily run can mean spruce `Development` changed something the app depends on (PyUI
internals are not a stable API) or that our own app change broke it: push CI does not run the
smoke test. Run `scripts/smoke.py` locally to tell which. Look at the uploaded `pyui.log` and
screenshots, then fix `App/Quests/quests/app.py`, the one module that imports PyUI.

GitHub disables scheduled workflows after 60 days without repo activity; re-enable the daily
run from the Actions tab.

## Layout

```
App/Quests/              the app, copied to the SD card
  config.json            app registration for PyUI
  quests.png             icon, rendered by scripts/render_icon.py
  quests/app.py          entry point; the only module that imports PyUI
  quests/core/           PyUI-free logic (activity.jsonl reader)
scripts/                 dev.sh, make-sdcard.sh, smoke.py, render_icon.py
tests/                   pytest for quests/core and the app folder
.github/workflows/       ci.yml, spruce-dev.yml
docs/spruce-notes.md     what we learned about spruce, and why the repo is shaped this way
```

See [docs/spruce-notes.md](docs/spruce-notes.md) for the research behind the design.

## License

MIT, see [LICENSE](LICENSE).
