# Exporting quest history (for sync-roms)

Paste this file into a sync-roms session to add History support. Each device writes an
append-only JSONL file of completed quests; the site merges the files from all devices.

## 1. Get the files

**spruce handheld**: `/mnt/SDCARD/Saves/quests-history.jsonl`. Pull it from the SD card (or
over SSH/the file share sync-roms already uses for `Saves/`). `Saves/quests-card.json` holds
`{"card": "<uuid>", "name": ...}` for this device; not needed for the merge.

**Android**: the app mirrors its history to its external files dir after each completion (and
at startup if the mirror is missing or shorter), so it can be pulled on **release builds**:

```sh
adb pull /sdcard/Android/data/io.github.kelsin.quests/files/history.jsonl android-history.jsonl
```

Works on Android 11+ (minSdk 30). Untested on vendor ROMs that restrict `Android/data`. The
private copy (`filesDir/history.jsonl`) remains the source of truth; the mirror is a
best-effort whole-file copy. sync-roms `config apply` can run this pull while the device is
connected.

## 2. Merge

```sh
uv run python scripts/merge_history.py merged.jsonl pocketnova-history.jsonl android-history.jsonl
```

Concatenate, drop repeats, sort by `completed_at`. Safe to re-run on overlapping or repeated
pulls: merging the same file twice changes nothing.

- v2 lines carry `id`: dedupe on `id`.
- v1 lines (no `v`, no `id`) dedupe on `(assigned_at, completed_at, type, game, system)`.
- Skip blank/corrupt lines (a partly written last line is possible). Read as UTF-8, tolerate bad bytes.

## 3. Record format

One JSON object per line:

| Field | Meaning |
|---|---|
| `v` | `2`; absent = v1 (no `card`/`device`/`id`) |
| `id` | `sha256(card + ":" + slot + ":" + assigned_at)` hex, first 32 chars; unique per quest assignment |
| `card` | per-install UUID; group a device's lines by this |
| `device` | hostname at completion time (lowercase), e.g. `pocketnova`; show the latest per `card` |
| `type` | `play_time`, `system_time`, `game_time`, `bonus`, `variety`, `sampler` |
| `system`, `game`, `title` | nullable; `game` is `Roms/<SYS>/<file>`; `title` can be null (derive from `game`) |
| `assigned_at`, `completed_at` | Unix seconds; `completed_at` is when the goal was actually reached, not when the app was opened |
| `target` | thresholds, e.g. `{"count":..,"per_game_s":..}` or time targets |
| `credited` | `[{"game","system","seconds"}]` play that counted toward the quest |

Notes: unknown `type` values should be ignored, not fatal. A card cloned to a second device
shares `card` and the ids of quests already on the board, so a quest finished on both dedupes
to one. Old v1 lines are never rewritten.
