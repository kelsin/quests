# Quest rules

The single definition of the Quests rules. `rules.json` holds the constants named here,
`cases/` holds the conformance cases cited here (format: `cases/README.md`). Every
implementation (the spruceOS Python app, the planned Android port) must pass every case.

All times are int epoch seconds; all durations are seconds.

## Inputs

- **Interval**: `[app, start, stop]`, one stretch of play from spruce's `activity.jsonl`
  (pairing START/STOP log lines into intervals is outside these rules). `app` is a path.
- **Game**: `[id, system, title, system_label]` from the ROM library. `id` is a game id (see
  "Game ids and folding") with at least two `/`; `system` is its second `/`-separated segment,
  the ROM folder name (for example `GBA`).
- **Catalog**: the list of games on the card. **Recents**: ids from spruce's recently-played
  list. **Now**: the time the rules are evaluated (the app runs them when it opens).

Input preparation (not normative, not covered by cases): the rules start from game ids. How an
app derives them from its own play log and library is app-specific. The spruce app folds
interval `app` paths that start with `Roms/`, recents, and saved quests' `game` and
`prior_recents` with `fold_id` before applying the rules; its catalog ids are already folder
ids. The planned Android port will emit `Roms/<system>/<path>` ids directly.

## Slots and quest types

There are four slots, always processed in this order (`slots` in `rules.json`): `play_time`,
`system_time`, `game_time`, `bonus`. Each slot holds at most one quest. The first three slots
hold a quest of the same type; the `bonus` slot holds one of the `bonus_types`: `variety`,
`sampler`, `comeback`, `new_game`.

A quest records `type` and `assigned_at` (the `now` it was assigned). `system_time` quests also
record `system` and `system_label`; `game_time` quests record `game`, `system`, `system_label`
and `title`; `new_game` quests record `prior_recents`. Other types record none of these.

Cases: `fresh_board_fills_all`, `two_completions_in_slot_order`, `tiny_library_slots`.

## Targets

| type | done when | constants |
|---|---|---|
| `play_time` | credited seconds over all games total at least the target | `PLAY_TIME_S` |
| `system_time` | credited seconds over games in the quest's system total at least the target | `SYSTEM_TIME_S` |
| `game_time` | credited seconds on the quest's game total at least the target | `GAME_TIME_S` |
| `variety` | at least `VARIETY_COUNT` games each have at least `VARIETY_PER_GAME_S` credited | `VARIETY_COUNT`, `VARIETY_PER_GAME_S` |
| `sampler` | games with at least `SAMPLER_PER_GAME_S` credited each come from at least `SAMPLER_COUNT` distinct systems | `SAMPLER_COUNT`, `SAMPLER_PER_GAME_S` |
| `comeback` | one comeback-eligible game alone has at least the target credited | `COMEBACK_S` |
| `new_game` | one never-played game alone has at least the target credited | `NEW_GAME_S` |

Progress is `done`, plus either `remaining_s` (time types, `comeback`, `new_game`) or
`remaining_count` (`variety`, `sampler`); the other is `null`. Both floor at 0, and `done` is
`remaining == 0`.

- `remaining_s` = target minus the sum of credited seconds (`comeback`, `new_game`: minus the
  largest single game's credited seconds, which is 0 when nothing is credited).
- `remaining_count` = count minus the qualifying games (`variety`) or distinct systems
  (`sampler`). For `sampler` one game must reach `SAMPLER_PER_GAME_S` on its own; seconds of
  several games in one system are not added together. A game's system here is the second
  `/`-separated segment of its id (`""` when the id has fewer than two `/`).

Cases: `play_time_sums_games`, `system_time_filters_system`, `game_time_filters_game`,
`game_time_done`, `variety_needs_600_each`, `variety_done`, `sampler_counts_systems`,
`sampler_done`, `comeback_single_game_threshold`, `new_game_done`.

## Crediting

`credited` maps game id to seconds for one quest:

1. Convert each interval's `app` to a game id; drop intervals whose `app` has none (non-ROM
   apps such as `PyUI` or `App/X/launch.sh`).
2. Keep an interval only when `assigned_at <= start <= now`. Play that started before the
   assignment never counts, even the part after it; play that starts after `now` does not count.
3. Its seconds are `min(stop, now) - start` (clipped at `now`). Drop it when that is `<= 0`
   (zero-length intervals, and an interval starting exactly at `now`).
4. Sum seconds per game id.
5. Filter by type: `system_time` keeps ids whose system segment (as in Targets) equals the
   quest's `system`; `game_time` keeps only the quest's `game`; `comeback` keeps
   comeback-eligible ids; `new_game` keeps never-played ids; the others keep all.

Every quest is credited independently: one interval counts in full toward every quest it
qualifies for.

Cases: `start_at_assignment_counts`, `started_before_assignment`, `future_interval_ignored`,
`clipped_at_now`, `non_rom_app_ignored`, `absolute_path_normalized`,
`zero_length_interval_ignored`, `independent_crediting_play_time`,
`independent_crediting_game_time`, `independent_crediting_system_time`.

## Game ids and folding

**Game id** of a path: the part from the last `Roms/` that starts the path or follows a `/`, to
the end. A path with no such `Roms/` has no game id (it is not a game).
`/mnt/SDCARD/Roms/GBA/x.gba` -> `Roms/GBA/x.gba`; `MyRoms/GBA/a.gba` -> none.

**Folding**: folder-launched games (PSP, EasyRPG, CoCo) log an inner launch file. Given a table
`system -> launch file name`, an id `Roms/<SYS>/<dir...>/<file>` with at least one directory
between `<SYS>` and `<file>`, where the table maps `<SYS>` to exactly `<file>`, folds to the
id without its last segment. Every other id is unchanged. Where an app applies folding is
input preparation (see Inputs).

Cases: `game_id_absolute`, `game_id_relative`, `game_id_last_roms_wins`,
`game_id_myroms_not_matched`, `game_id_inner_myroms_kept`, `game_id_non_rom_app`,
`fold_psp_folder`, `fold_nested_easyrpg`, `fold_direct_child_untouched`,
`fold_other_system_untouched`, `fold_plain_rom_untouched`, `fold_empty_table_noop`.

## Finish time

`finished_at(quest, intervals, now)` is the smallest integer `t` in `[assigned_at, now]` such
that evaluating the quest at `now = t` is done; `null` when the quest is not done at `now`.
It is well defined because credit never decreases as `t` grows. Board completion records use it
as `completed_at`; their `credited` is still evaluated at `now`.

Cases: `single_interval_crosses_mid`, `sum_of_games_crosses_on_second_game`,
`interval_before_assignment_never_counts`, `not_done_is_null`, `comeback_single_game_not_sum`,
`variety_third_game_crossing`, `sampler_third_system_crossing`,
`system_time_ignores_other_system`, `game_time_ignores_other_game`,
`new_game_excludes_game_played_before_assignment`.

## Comeback and new-game history

History at time `t` looks only at intervals with `start < t` (with a game id), and records
each game's latest `stop` among them. An interval that starts before `t` and ends after it
still counts as history.

- **Comeback-eligible** at `t`: the game has history and its latest stop is
  `<= t - COMEBACK_ABSENCE_S` (exactly 30 days counts; a game never played is not eligible).
- **Never played** at `t` with a set `prior`: the game has no history and is not in `prior`.
- **prior(intervals, recents)**: the recents (each converted to a game id when it has one,
  otherwise kept as is) that are not the game id of any interval at all.

For crediting a quest, `t` is the quest's `assigned_at` and `prior` is its saved
`prior_recents`. For assignment and suggestion candidates see the sections below.

Cases: `comeback_needs_30_day_absence`, `comeback_latest_pre_assignment_stop_counts`,
`comeback_exactly_30_days_eligible`, `comeback_just_under_30_days_not_eligible`,
`comeback_straddling_interval_is_history`, `new_game_straddling_interval_is_history`,
`new_game_start_at_assignment_not_history`,
`new_game_excludes_logged_and_prior_recents`, `new_game_prior_recents`.

## Assignment eligibility and avoid-previous

Assigning a slot picks one value at random from its choices; the pick is not part of the
contract, only the set of choices is. An empty catalog gives no choices for any slot, including
`play_time`. No choices means the slot stays empty.

- `play_time`: `["play_time"]`.
- `system_time`: every system with at least `MIN_SYSTEM_GAMES` catalog games (by the game's
  `system` field). The quest's `system_label` is taken from a catalog game of that system.
- `game_time`: every catalog game id. The quest copies the game's `system`, `system_label` and
  `title`.
- `bonus`: each bonus type whose condition holds at `now`:
  - `variety`: the catalog has at least `VARIETY_COUNT` games;
  - `sampler`: the catalog has games in at least `SAMPLER_COUNT` distinct
    systems;
  - `comeback`: some catalog game is comeback-eligible at `now`;
  - `new_game`: some catalog game is never played at `now` with `prior(intervals, recents)`.
  A new `new_game` quest saves that `prior` set, sorted, as `prior_recents`.

**Avoid-previous**: when a slot is refilled because its quest completed or vanished, the
previous quest's value is removed from the choices (its `system` for `system_time`, `game` for
`game_time`, `type` for `bonus`), unless that would leave no choices, in which case the
choices are unchanged. A slot filled from empty has no previous quest.

Cases: `play_time_single_choice`, `system_time_needs_five_games`, `system_time_all_below_five`,
`game_time_all_games`, `game_time_avoids_previous`, `single_game_repeat_allowed`,
`empty_catalog_play_time`, `empty_catalog_system_time`, `empty_catalog_game_time`,
`empty_catalog_bonus`, `bonus_all_types_eligible`, `bonus_avoids_previous_type`,
`bonus_only_eligible_types`, `bonus_nothing_eligible`, `bonus_previous_only_option_kept`,
`bonus_comeback_eligible`, `bonus_comeback_not_when_recent`, `system_time_avoids_previous`.

## Board refresh

Refresh takes the saved slots, intervals, catalog, recents and `now`, and returns the new slots
and the completions. Steps, each in slot order:

1. **Completion**: evaluate each saved quest at `now`. A done quest produces a completion
   (in slot order) with a record (shape: `cases/README.md`, `completed_at` = `finished_at`, below) and its
   slot is refilled with avoid-previous. Other quests are kept.
2. **Vanished quests**: kept `game_time` and `system_time` quests are checked against the
   catalog. A `game_time` quest vanished when its `game` is not a catalog id; a `system_time`
   quest vanished when its `system` has fewer than `MIN_SYSTEM_GAMES` catalog games. A vanished
   quest is replaced with avoid-previous (no completion). Quests assigned in step 1 are not
   checked.
3. **Empty-catalog guard**: when the catalog is empty (an unreadable card lists nothing), step 2
   is skipped and every kept quest stays.
4. **Filling**: every slot still empty is assigned with no previous quest; it stays empty
   when there are no choices.

The new slots are listed in slot order.

Cases: `fresh_board_fills_all`, `completion_records_and_replaces`,
`bonus_completion_record_target`, `two_completions_in_slot_order`, `vanished_game_replaced`,
`system_below_five_replaced`, `valid_quest_kept`, `all_slots_kept`,
`empty_catalog_keeps_named_quests`, `empty_library_no_slots`, `tiny_library_slots`.

## Suggestions

For a quest, with `credited` at `now` and an `exclude` set of game ids:

- **In progress**: from the credited games, keep the pool for the type: `variety` games below
  `VARIETY_PER_GAME_S`; `sampler` games below `SAMPLER_PER_GAME_S` whose system has no game at
  or above it; every credited game for the other types. Drop games not in the catalog or in
  `exclude`. The in-progress game is the one with the most credited seconds, ties broken by the
  latest `stop` of any interval for that game; `null` when the pool is empty. Ties on both are
  not part of the contract.
- **Candidates**: catalog games, minus `exclude`, filtered by type: `play_time` all;
  `system_time` games whose `system` field is the quest's system; `game_time` the quest's game;
  `variety` games with less than `VARIETY_PER_GAME_S` credited; `sampler` games whose system
  (id segment) has no game at `SAMPLER_PER_GAME_S` or more; `comeback` games comeback-eligible
  at `assigned_at`; `new_game` games never played at `assigned_at` with the quest's
  `prior_recents`.

The app shows the in-progress game when there is one, else picks a candidate at random (the pick
is not part of the contract).

Cases: `game_time_single_candidate`, `play_time_no_play_all_candidates`, `in_progress_preferred`,
`in_progress_tie_breaks_on_recent`, `in_progress_missing_from_catalog_falls_back`,
`variety_prefers_partial_game`, `variety_skips_completed_games`, `sampler_skips_done_systems`,
`sampler_partial_other_system_in_progress`, `new_game_only_unplayed`, `comeback_only_eligible`,
`exclude_respected`, `exclude_in_progress_game`, `exclude_everything`.

## Descriptions

A quest is described as two string refs, `{key, args}`, resolved through the app's language
files. `ceil` is rounding up to whole minutes.

Title:

| type | key | args |
|---|---|---|
| `play_time` | `questPlayTime` | `mins` = ceil(`PLAY_TIME_S` / 60) |
| `system_time` | `questSystemTime` | `mins` = ceil(`SYSTEM_TIME_S` / 60), `system` = `system_label`, or `system` when the label is missing or empty |
| `game_time` | `questGameTime` | `title`, `mins` = ceil(`GAME_TIME_S` / 60) |
| `variety` | `questVariety` | `count` = `VARIETY_COUNT`, `mins` = `VARIETY_PER_GAME_S` / 60 rounded down |
| `sampler` | `questSampler` | `count` = `SAMPLER_COUNT`, `mins` = `SAMPLER_PER_GAME_S` / 60 rounded down |
| `comeback` | `questComeback` | `days` = `COMEBACK_ABSENCE_S` / 86400 rounded down, `mins` = ceil(`COMEBACK_S` / 60) |
| `new_game` | `questNewGame` | `mins` = ceil(`NEW_GAME_S` / 60) |

Status: `done` with no args when done; else, when `remaining_count` is set, `gameLeft` /
`gamesLeft` (`variety`) or `systemLeft` / `systemsLeft` (`sampler`), singular exactly when the
count is 1, with `count`; else `minLeft` with `mins` = ceil(`remaining_s` / 60).

Cases: `play_time`, `play_time_rounds_up`, `play_time_exact_minute`, `system_time`,
`system_time_label_falls_back_to_system`, `game_time`, `variety`, `variety_plural`,
`variety_singular`, `sampler`, `sampler_singular`, `comeback`, `new_game`, `done`.

## History record id

Apps stamp each saved history record with `v: 2`, `card`, `device` and `id` (the eight rules
record keys are unchanged). `id` is the first 32 hex characters of the SHA-256 of the UTF-8 string
`<card>:<slot>:<assigned_at>`, so the same quest always has the same id.

Cases: `id_basic`, `id_differs_by_assigned_at`, `id_differs_by_slot`.

## Changing a rule

Change this file, `rules.json` (constants) and `cases/` together, then update each app to pass:
regenerate `App/Quests/quests/core/rules.py` with `uv run python scripts/gen_rules.py` (never
edit it by hand) and change the Android port to match. Both apps' CI must pass the new cases
before the change merges.
