package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Suggestion

data class SetupStatus(
    val allFiles: Boolean,
    val usageAccess: Boolean,
    val notifications: Boolean,
    val scriptsInstalled: Boolean,
    val customScripts: Boolean,
) {
    /** Setup can be left once these are in place; notifications and ES-DE's own setting are only shown. */
    val ready: Boolean get() = allFiles && usageAccess && scriptsInstalled
}

/** What a suggestion leads to, as spruce's `_pick_game`. */
sealed interface Pick {
    data object None : Pick
    data class Launch(val game: Game) : Pick
    data class Show(val game: Game) : Pick
}

/** No suggestion → back to the board; launch-now only until the player has asked for another game. */
fun pick(suggestion: Suggestion?, askedOther: Boolean): Pick = when {
    suggestion == null -> Pick.None
    suggestion.launchNow && !askedOther -> Pick.Launch(suggestion.game)
    else -> Pick.Show(suggestion.game)
}
