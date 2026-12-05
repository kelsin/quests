package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Suggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val all = SetupStatus(
        allFiles = true, usageAccess = true, notifications = true, scriptsInstalled = true, customScripts = true,
    )
    private val game = Game("Roms/gba/A.gba", "gba", "A", "Game Boy Advance")

    @Test
    fun setupReadyNeedsFilesUsageAndScripts() {
        assertTrue(all.ready)
        assertFalse(all.copy(allFiles = false).ready)
        assertFalse(all.copy(usageAccess = false).ready)
        assertFalse(all.copy(scriptsInstalled = false).ready)
    }

    @Test
    fun notificationsAndCustomScriptsAreOptional() {
        assertTrue(all.copy(notifications = false, customScripts = false).ready)
    }

    @Test
    fun pickLaunchesOnlyBeforeAnother() {
        assertEquals(Pick.None, pick(null, askedOther = false))
        assertEquals(Pick.Launch(game), pick(Suggestion(game, launchNow = true), askedOther = false))
        assertEquals(Pick.Show(game), pick(Suggestion(game, launchNow = true), askedOther = true))
        assertEquals(Pick.Show(game), pick(Suggestion(game, launchNow = false), askedOther = false))
    }
}
