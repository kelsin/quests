# Loading screens

**Why:** Both apps show a blank screen while loading, and spruce shows nothing between choosing a game and the game starting. Immediate feedback makes the app feel responsive.

**Goals:** spruce shows "Loading" as the first thing `run()` does, and a launch screen (quest title + game title/system) the instant a game is chosen. Android renders `Screen.Loading` (spinner + "Loading").
**Non-goals:** Android launch screen (it opens ES-DE, not a game); progress bars.

**Approach (only one fits):** `Display.display_message(text, 0)` is non-blocking in PyUI; wrap it in `ui/screens.py` (`show_loading`, `show_launching`). Shared strings `loading`, `launching` in `res/lang/*.json` (machine-translated like the rest), so Android reuses them via `gen_android_strings.py`.

**Spruce launch screen:** shown right after `_pick_game` returns, before the pre-launch save and `library.launch()`. Text from the quest's `describe()` title and the game's title + system label.
