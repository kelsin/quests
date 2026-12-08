package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Suggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val all = SetupStatus(
        esDeFound = true, allFiles = true, usageAccess = true, notifications = true, scriptsInstalled = true, customScripts = true,
    )
    private val game = Game("Roms/gba/A.gba", "gba", "A", "Game Boy Advance")
    private val other = Game("Roms/gba/B.gba", "gba", "B", "Game Boy Advance")

    @Test
    fun setupReadyNeedsFolderFilesUsageAndScripts() {
        assertTrue(all.ready)
        assertFalse(all.copy(esDeFound = false).ready)
        assertFalse(all.copy(allFiles = false).ready)
        assertFalse(all.copy(usageAccess = false).ready)
        assertFalse(all.copy(scriptsInstalled = false).ready)
    }

    @Test
    fun notificationsAndCustomScriptsAreOptional() {
        assertTrue(all.copy(notifications = false, customScripts = false).ready)
    }

    @Test
    fun noSuggestionGoesBackToTheBoardRow() {
        assertEquals(Step.Go(Screen.Board(2)), choose(2, emptySet(), null))
        assertEquals(Step.Go(Screen.Board(2)), choose(2, setOf(game.game), null))
    }

    @Test
    fun launchNowOnlyBeforeAnother() {
        assertEquals(Step.Launch, choose(1, emptySet(), Suggestion(game, launchNow = true)))
        assertEquals(
            Step.Go(Screen.Suggestion(1, game, setOf(other.game))),
            choose(1, setOf(other.game), Suggestion(game, launchNow = true)),
        )
        assertEquals(
            Step.Go(Screen.Suggestion(1, game, emptySet())),
            choose(1, emptySet(), Suggestion(game, launchNow = false)),
        )
    }

    @Test
    fun anotherExcludesEveryGameShown() {
        val first = Screen.Suggestion(0, game, emptySet())
        assertEquals(setOf(game.game), another(first))
        assertEquals(setOf(game.game, other.game), another(Screen.Suggestion(0, other, another(first))))
    }

    @Test
    fun completionsComeBeforeTheBoard() {
        assertEquals(Screen.Board(0), afterLoad(0))
        assertEquals(Screen.Completion(0), afterLoad(2))
        assertEquals(Screen.Completion(1), afterCompletion(0, 2))
        assertEquals(Screen.Board(0), afterCompletion(1, 2))
    }

    @Test
    fun historyOpensFromTheBoardAndReturnsToTheSameRow() {
        val board = Screen.Board(2)
        val history = openHistory(board)
        assertEquals(Screen.History(board), history)
        assertEquals(board, closeHistory(history!!))
    }

    @Test
    fun historyOnlyOpensFromTheBoard() {
        assertEquals(null, openHistory(Screen.Setup))
        assertEquals(null, openHistory(Screen.Completion(0)))
        assertEquals(null, openHistory(Screen.History(Screen.Board(0))))
    }
}
