package io.github.kelsin.quests.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val quest = Quest("play_time", 100L)
    private val game = Quest("game_time", 200L, "gba", "Game Boy Advance", "Roms/gba/a.gba", "A", listOf("Roms/gba/b.gba"))

    @Test
    fun roundTrip() {
        val f = File(tmp.root, "state.json")
        val slots = mapOf("play_time" to quest, "game_time" to game)
        saveState(f, slots)
        assertEquals(slots, loadState(f))
        val raw = JSONObject(f.readText())
        assertEquals(1, raw.getInt("version"))
        assertEquals(setOf("play_time", "game_time"), raw.getJSONObject("slots").keys().asSequence().toSet())
    }

    @Test
    fun missingFileIsEmpty() {
        assertEquals(emptyMap<String, Quest>(), loadState(File(tmp.root, "nope.json")))
    }

    @Test
    fun corruptFileIsEmpty() {
        val f = File(tmp.root, "state.json").apply { writeText("{not json") }
        assertEquals(emptyMap<String, Quest>(), loadState(f))
        f.writeText("""{"version": 1, "slots": []}""")
        assertEquals(emptyMap<String, Quest>(), loadState(f))
    }

    @Test
    fun badSlotDropped() {
        val f = File(tmp.root, "state.json")
        f.writeText(
            """{"version":1,"slots":{"play_time":{"type":"play_time","assigned_at":5},
            "game_time":{"type":"nonsense","assigned_at":5},
            "bonus":"junk","mystery":{"type":"play_time","assigned_at":5}}}""",
        )
        assertEquals(mapOf("play_time" to Quest("play_time", 5L)), loadState(f))
    }

    @Test
    fun atomicWriteLeavesNoTemp() {
        val f = File(tmp.root, "state.json")
        saveState(f, mapOf("play_time" to quest))
        saveState(f, mapOf("play_time" to quest.copy(assignedAt = 7L)))
        assertEquals(listOf("state.json"), tmp.root.list()!!.toList())
        assertEquals(7L, loadState(f).getValue("play_time").assignedAt)
    }

    @Test
    fun failedSaveKeepsOriginalAndRemovesTemp() {
        val dir = tmp.newFolder("d")
        val f = File(dir, "state.json")
        saveState(f, mapOf("play_time" to quest))
        dir.setWritable(false)
        try {
            if (dir.canWrite()) return // running as root; cannot simulate
            var failed = false
            try { saveState(f, mapOf("play_time" to quest.copy(assignedAt = 9L))) } catch (e: java.io.IOException) { failed = true }
            assertTrue(failed)
        } finally {
            dir.setWritable(true)
        }
        assertEquals(listOf("state.json"), dir.list()!!.toList())
        assertEquals(100L, loadState(f).getValue("play_time").assignedAt)
    }

    @Test
    fun appendHistoryWritesOneLinePerRecord() {
        val f = File(tmp.root, "sub/history.jsonl")
        appendHistory(f, JSONObject().put("a", 1))
        appendHistory(f, JSONObject().put("b", "x\ny"))
        val lines = f.readText().split("\n")
        assertEquals(3, lines.size)
        assertEquals("", lines[2])
        assertEquals(1, JSONObject(lines[0]).getInt("a"))
        assertEquals("x\ny", JSONObject(lines[1]).getString("b"))
    }
}
