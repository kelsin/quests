# Quest history: on-device list and mergeable export

## Intent

Every completed quest is already appended to `Saves/quests-history.jsonl` (spruce and Android), but
nothing shows it on the device, and the file can't be merged across devices without duplicates. Kelsin
wants to browse completions on the handheld and later ingest history from many devices into the
sync-roms website.

## Goals

- A History screen on spruce and on Android: newest first, one row per completion, with the credited games under it.
- History records that merge by concatenation: each carries a stable `id`, a `card` UUID and a
  `device` name. Merge = concatenate, drop repeated `id`, sort by `completed_at`.
- `completed_at` is when the quest was actually finished, not when the app noticed.

## Non-goals

- Upload / network sync. The export is the JSONL file itself.
- Date-sharded files (about 300 bytes per line; one file stays small for years; shard later if the
  site wants incremental uploads).
- A second pretty-JSON export file.

## Anti-goals

- Writing to any spruce-owned file, or importing PyUI in `quests/core`. Reading `get-hostname.sh` is
  allowed; editing it is not.
- Changing quest rules other than the timestamp semantics below.

## Approaches

- **A. History screen + existing JSONL as the export. Chosen by Kelsin.**
- B. A plus an on-demand `quests-export.json`. Rejected for now: a second file to keep in step.
- C. A or B plus upload. Rejected: depends on a sync-roms API that doesn't exist yet.

Dedupe options: random UUID per line (only catches identical copies), or deterministic id.
Chosen: deterministic.

## Record format (version 2)

Existing fields stay. New fields:

| Field | Value |
|---|---|
| `v` | `2`. Old lines have no `v`; treat them as 1. |
| `card` | Random UUID, generated on first run, stored in `Saves/quests-card.json`. |
| `device` | The device's network name (lowercase hostname), refreshed on every completion. |
| `id` | Hex of `sha256(card + ":" + slot + ":" + assigned_at)`, truncated to 32 chars. |

- `completed_at` is the moment the quest's condition became true, found by replaying the credited
  intervals in time order (time quests: the point inside an interval where cumulative credit reaches
  the target; variety/sampler: when the last required game or system crosses its threshold). The
  record still lands in the log only when the app is opened.
- `id` does not use `completed_at`, so the timestamp fix cannot change it.
- A cloned card shares `card`; ids still differ because `assigned_at` differs.
- Quests already on the board at clone time have identical ids on both devices, so the site will dedupe one if both complete it.
- Old v1 lines are left as logged. On open, lines with no `card`/`id` are not rewritten (append-only
  stays append-only); the site treats missing `v` as v1 and derives nothing.

## Device name

- spruce: run `App/PyUI/get-hostname.sh`, take the first line. If it is missing or empty, fall back
  to `name` in `Saves/quests-card.json` (user-editable), then to blank. That script is on the unmerged
  spruce branch `claude/mdns-dynamic-hostnames-edc32b`, so older installs hit the fallback.
- Android: `Settings.Global.device_name`; if unset, sanitized `Build.MODEL` (same rule as the
  android-mdns app).
- Stored lowercase. The History screen shows it as stored.
- Renames: old lines keep the old `device`; the site groups by `card` and shows the latest `device`.

## History screen (spruce and Android)

Same content on both. Reached from the board. Reads `quests-history.jsonl` via `quests/core` (new reader, stdlib only,
skips bad lines, tolerates v1). Row: quest title and completion date. Detail: type, assigned to
completed, credited games with minutes. All text through `Strings` keys in every language file;
regenerate Android strings afterwards. Empty state has its own string.

Android: a Compose screen reading the same file through its `core` package (plain Kotlin, no
`android.*` imports; add a history reader beside `Store.kt`), reached from the board, using the
same string keys (regenerated into Android strings).

## Constraints

- `rules/` changes first (`RULES.md`, `rules.json`, `cases/`), regenerate `rules.py` and `Rules.kt`
  via `scripts/gen_rules.py`, update tests in both apps.
- PyUI imports only in `app.py` and `ui/`. `quests/core` stays stdlib only.
- Python 3.10. Conventional commits; no hand edits to `version.txt` / `CHANGELOG.md`.

## Left to the builder

- Replay algorithm for finish time, as long as the semantics above hold and the rules cases cover
  every quest type.
- History screen layout, paging, and how detail is shown.
- Where `card` and `device` are resolved (a small module used by `app.py`; core takes them as inputs).
- Android wiring of `card`, `device`, `id`, the new `completed_at`, and the History screen's layout.
