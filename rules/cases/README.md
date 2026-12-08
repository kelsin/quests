# Rule conformance cases

Language-neutral cases for the quest rules in `rules/rules.json`. The Python tests
(`tests/test_rules_cases.py`) and the Kotlin port run the same files. Cases use JSON values only.

Layout: `rules/cases/<area>/<topic>.json`, each `{"cases": [ ... ]}`. Every case has a `name`
(snake_case, unique within its area). Areas: `progress`, `assign`, `board`, `folding`,
`describe`, `suggest`, `finish`, `history`.

## Shared encodings

- time: int epoch seconds
- interval: `[app, start, stop]`
- game: `[id, system, title, system_label]`
- quest: `Quest.to_json()` shape (`type`, `assigned_at`, and when set `system`, `system_label`,
  `game`, `title`, `prior_recents`)
- `null` where Python has `None`
- record (board `records`): an object with exactly the keys `type`, `system`, `game`, `title`,
  `assigned_at`, `completed_at`, `target`, `credited`. `system`, `game` and `title` are always
  present, as explicit `null` when the quest has no value (unlike the quest encoding, which omits
  them). `target` is an int (seconds) for `play_time`, `system_time`, `game_time`, `comeback` and
  `new_game`, and `{"count": int, "per_game_s": int}` for `variety` and `sampler`. `credited` is a
  list of `{"game": id, "system": str, "seconds": int}` sorted by game id; `system` is the second
  `/`-separated path segment of the id, or `""` when the id has fewer than two `/`.

## Areas

- `progress`: `quest`, `intervals`, `now`, `expect: {done, remaining_s, remaining_count,
  credited: {game: seconds}}`.
- `assign`: `slot`, `catalog`, `intervals`, `recents: [str]`, `now`, `previous: quest|null`,
  `expect: {choices: [str], prior_recents?: [str]}`. `choices` holds, per slot: `play_time` ->
  `["play_time"]`; `system_time` -> system codes (ROM folder names); `game_time` -> game ids;
  `bonus` -> bonus type names (`variety`, `sampler`, `comeback`, `new_game`). It is empty when
  nothing can be assigned. `prior_recents` is the sorted result of
  `prior(intervals, recents)`.
- `board`: `slots: {slot: quest}`, `intervals`, `catalog`, `recents`, `now`,
  `expect: {completed: [slot], kept: [slot], filled: [slot], records?: [record]}`.
  `completed` is the completed slots in slot order; `kept` is exactly the slots whose quest is
  unchanged, listed in slot order; `filled` is every slot holding a quest afterwards, in slot order;
  `records` are the completion records (`completed_at` is the quest's `finished_at`). Expectations never depend on the random pick.
- `finish`: `quest`, `intervals`, `now`, `expect: int|null` (the quest's `finished_at`).
- `folding`: `kind` (`game_id` or `fold_id`), `input: str`, `launch_files?: {system: file}`,
  `expect: str|null`.
- `describe`: `quest`, `progress: {done, remaining_s, remaining_count}`,
  `expect: {title: {key, args}, status: {key, args}}`.
- `suggest`: `quest`, `intervals`, `catalog`, `now`, `exclude: [str]`,
  `expect: {in_progress: str|null, candidates: [str]}` (game ids).
- `history`: `card: str`, `slot: str`, `assigned_at: int`, `expect: str` (the record `id`).

## Order

`expect.choices` (assign) and `expect.candidates` (suggest) are compared as sets: implementations
return options in the order their random pick draws from, so order is not part of the contract.
Runners sort both sides before comparing. Every other list is compared in order.
