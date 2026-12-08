package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Interval
import io.github.kelsin.quests.core.Quest
import io.github.kelsin.quests.core.Rules
import io.github.kelsin.quests.core.loadState
import io.github.kelsin.quests.core.saveState
import io.github.kelsin.quests.esde.Catalog
import io.github.kelsin.quests.esde.EsDeConfig
import io.github.kelsin.quests.esde.SystemInfo
import io.github.kelsin.quests.core.recordId
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class QuestsControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val table = mapOf("gba" to SystemInfo("gba", "gba", "Game Boy Advance", setOf(".gba")))
    private val state get() = File(tmp.root, "data/state.json")
    private val history get() = File(tmp.root, "data/history.jsonl")

    private fun library(count: Int) {
        File(tmp.root, "ROMs/gba").mkdirs()
        File(tmp.root, "ES-DE").mkdirs()
        for (i in 1..count) File(tmp.root, "ROMs/gba/Game $i.gba").writeText("x")
    }

    private fun catalog() = Catalog(File(tmp.root, "ES-DE"), EsDeConfig(File(tmp.root, "ROMs").path, null, false, null), table)

    private fun controller(log: PlayLog = EmptyPlayLog, clock: () -> Long = { 5000L }, mirror: File? = null) =
        QuestsController(state, history, "card-1", "dev-1", catalog(), log, Random(1), clock, mirror)

    private fun historyLines() = if (history.exists()) history.readLines() else emptyList()

    @Test
    fun openFillsBoard() = runBlocking {
        library(12)
        val board = controller().open()
        assertEquals(Rules.SLOTS, board.rows.map { it.slot })
        assertTrue(board.rows.all { it.quest != null && it.status != null })
        assertTrue(board.completions.isEmpty())
        assertEquals(board.rows.associate { it.slot to it.quest!! }, loadState(state))
        for (row in board.rows) {
            val g = row.quest!!.game
            if (g != null) assertEquals(g, row.game?.game) else assertNull(row.game)
        }
    }

    @Test
    fun corruptStateRefills() = runBlocking {
        library(12)
        state.parentFile!!.mkdirs()
        state.writeText("{garbage")
        val board = controller().open()
        assertTrue(board.rows.all { it.quest != null })
        assertEquals(Rules.SLOTS.size, loadState(state).size)
    }

    private fun completingLog() = object : PlayLog {
        override fun intervals() = listOf(Interval("Roms/gba/Game 1.gba", 2000L, 3900L))
    }

    @Test
    fun historyMirroredAfterCompletion() = runBlocking {
        library(12)
        saveState(state, mapOf("play_time" to Quest("play_time", 1000L)))
        val mirror = File(tmp.root, "ext/files/history.jsonl")
        controller(completingLog(), mirror = mirror).open()
        assertEquals(1, historyLines().size)
        assertEquals(history.readText(), mirror.readText())
    }

    @Test
    fun existingHistoryMirroredAtStartup() = runBlocking {
        library(12)
        history.parentFile!!.mkdirs()
        history.writeText("{\"v\":2}\n")
        val mirror = File(tmp.root, "ext/history.jsonl")
        controller(mirror = mirror).open()
        assertEquals(history.readText(), mirror.readText())
    }

    @Test
    fun mirrorFailureDoesNotBlockAppend() = runBlocking {
        library(12)
        saveState(state, mapOf("play_time" to Quest("play_time", 1000L)))
        val blocker = File(tmp.root, "blocker").also { it.writeText("x") }
        val board = controller(completingLog(), mirror = File(blocker, "history.jsonl")).open()
        assertEquals(listOf("play_time"), board.completions.map { it.slot })
        assertEquals(1, historyLines().size)
    }

    @Test
    fun completionRecordedOnce() = runBlocking {
        library(12)
        saveState(state, mapOf("play_time" to Quest("play_time", 1000L)))
        val log = object : PlayLog {
            override fun intervals() = listOf(Interval("Roms/gba/Game 1.gba", 2000L, 3900L))
        }
        val first = controller(log).open()
        assertEquals(listOf("play_time"), first.completions.map { it.slot })
        assertEquals(1, historyLines().size)
        val line = JSONObject(historyLines().single())
        assertEquals(2, line.getInt("v"))
        assertEquals("card-1", line.getString("card"))
        assertEquals("dev-1", line.getString("device"))
        assertEquals(recordId("card-1", "play_time", 1000L), line.getString("id"))
        val second = controller(log).open()
        assertTrue(second.completions.isEmpty())
        assertEquals(1, historyLines().size)
    }

    @Test
    fun historySkippedWhenSaveFails() = runBlocking {
        library(12)
        saveState(state, mapOf("play_time" to Quest("play_time", 1000L)))
        val log = object : PlayLog {
            override fun intervals() = listOf(Interval("Roms/gba/Game 1.gba", 2000L, 3900L))
        }
        val dir = state.parentFile!!
        dir.setWritable(false)
        try {
            if (dir.canWrite()) return@runBlocking // running as root; cannot simulate
            val board = controller(log).open()
            assertEquals(1, board.completions.size)
            assertFalse(history.exists())
        } finally {
            dir.setWritable(true)
        }
    }

    @Test
    fun emptyLibraryRowsSayNoQuest() = runBlocking {
        library(0)
        val board = controller().open()
        assertTrue(board.rows.all { it.quest == null && it.status == null && it.game == null })
        assertTrue(board.rows.all { it.title == io.github.kelsin.quests.core.Ref("noQuest", emptyMap()) })
    }

    @Test
    fun suggestionAndBeforeLaunch() = runBlocking {
        library(12)
        val c = controller()
        val board = c.open()
        val slot = board.rows.first { it.quest != null }.slot
        assertNotNull(c.suggestion(slot, emptySet()))
        state.delete()
        c.beforeLaunch()
        assertTrue(state.exists())
    }
}
