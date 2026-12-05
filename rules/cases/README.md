# Rule conformance cases

Language-neutral cases for the quest rules in `rules/rules.json`. The Python tests
(`tests/test_rules_cases.py`) and the Kotlin port run the same files. Cases use JSON values only.

Layout: `rules/cases/<area>/<topic>.json`, each `{"cases": [ ... ]}`. Every case has a `name`
(snake_case, unique within its area). Areas: `progress`, `assign`, `board`, `folding`,
`describe`, `suggest`.

## Shared encodings

- time: int epoch seconds
- interval: `[app, start, stop]`
- game: `[id, system, title, system_label]`
- quest: `Quest.to_json()` shape (`type`, `assigned_at`, and when set `system`, `system_label`,
  `game`, `title`, `prior_recents`)
- `null` where Python has `None`

## Areas

- `progress`: `quest`, `intervals`, `now`, `expect: {done, remaining_s, remaining_count,
  credited: {game: seconds}}`.
- `assign`: `slot`, `catalog`, `intervals`, `recents: [str]`, `now`, `previous: quest|null`,
  `expect: {choices: [str], prior_recents?: [str]}`. `prior_recents` is the sorted result of
  `prior(intervals, recents)`.
- `board`: `slots: {slot: quest}`, `intervals`, `catalog`, `recents`, `now`,
  `expect: {completed: [slot], kept: [slot], filled: [slot], records?: [record]}`.
  `completed` is the completed slots in slot order; each `kept` slot holds its original quest
  unchanged; `filled` is every slot holding a quest afterwards; `records` are the completion
  records (`completed_at` is `now`). Expectations never depend on the random pick.
- `folding`: `kind` (`game_id` or `fold_id`), `input: str`, `launch_files?: {system: file}`,
  `expect: str|null`.
- `describe`: `quest`, `progress: {done, remaining_s, remaining_count}`,
  `expect: {title: {key, args}, status: {key, args}}`.
- `suggest`: `quest`, `intervals`, `catalog`, `now`, `exclude: [str]`,
  `expect: {in_progress: str|null, candidates: [str]}` (game ids).

## Order

`expect.choices` (assign) and `expect.candidates` (suggest) are compared as sets: implementations
return options in the order their random pick draws from, so order is not part of the contract.
Runners sort both sides before comparing. Every other list is compared in order.
