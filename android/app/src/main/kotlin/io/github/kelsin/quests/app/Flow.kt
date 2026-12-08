package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Suggestion

data class SetupStatus(
    val esDeFound: Boolean,
    val allFiles: Boolean,
    val usageAccess: Boolean,
    val notifications: Boolean,
    val scriptsInstalled: Boolean,
    val customScripts: Boolean,
) {
    /** Setup can be left once ES-DE's folder is found and these are in place; notifications and ES-DE's own setting are only shown. */
    val ready: Boolean get() = esDeFound && allFiles && usageAccess && scriptsInstalled
}

/** The app's screens; [Board] and [Suggestion] carry the board row they came from. */
sealed interface Screen {
    data object Setup : Screen
    data object Loading : Screen
    data class Diagnostics(val back: Screen) : Screen
    data class History(val back: Board) : Screen
    data class Completion(val index: Int) : Screen
    data class Board(val index: Int) : Screen
    data class Suggestion(val index: Int, val game: Game, val exclude: Set<String>) : Screen
}

/** Where a choice on the board or the suggestion screen leads: another screen, or opening ES-DE. */
sealed interface Step {
    data class Go(val screen: Screen) : Step
    data object Launch : Step
}

/** History opens from the board only and closes back to the same row. */
fun openHistory(screen: Screen): Screen.History? = (screen as? Screen.Board)?.let { Screen.History(it) }

fun closeHistory(screen: Screen.History): Screen.Board = screen.back

fun afterLoad(completions: Int): Screen = if (completions > 0) Screen.Completion(0) else Screen.Board(0)

fun afterCompletion(index: Int, completions: Int): Screen =
    if (index + 1 < completions) Screen.Completion(index + 1) else Screen.Board(0)

/** The games to leave out after X on [screen]: the ones shown so far. */
fun another(screen: Screen.Suggestion): Set<String> = screen.exclude + screen.game.game

/**
 * As spruce's `_pick_game`: no suggestion → back to the board; launch-now only until the player has asked for
 * another game (that is, while [exclude] is empty); otherwise show the suggestion.
 */
fun choose(index: Int, exclude: Set<String>, suggestion: Suggestion?): Step = when {
    suggestion == null -> Step.Go(Screen.Board(index))
    suggestion.launchNow && exclude.isEmpty() -> Step.Launch
    else -> Step.Go(Screen.Suggestion(index, suggestion.game, exclude))
}
