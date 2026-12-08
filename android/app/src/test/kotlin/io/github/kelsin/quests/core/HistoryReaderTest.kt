package io.github.kelsin.quests.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryReaderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val file get() = File(tmp.root, "h.jsonl")

    private fun rec(vararg extra: Pair<String, Any>): String {
        val o = JSONObject().put("type", "play_time").put("assigned_at", 1000L).put("completed_at", 2000L)
        extra.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }

    @Test
    fun newestFirst() {
        file.writeText(listOf(rec("completed_at" to 1500L), rec("completed_at" to 3000L), rec("completed_at" to 2000L)).joinToString("\n"))
        assertEquals(listOf(3000L, 2000L, 1500L), readHistory(file).map { it.completedAt })
    }

    @Test
    fun skipsBadLines() {
        file.writeText(
            listOf(
                "", "{not json", "[1]",
                """{"assigned_at": 1, "completed_at": 2}""",
                """{"type": "play_time", "assigned_at": 1}""",
                """{"type": "play_time", "completed_at": 2}""",
                """{"type": "play_time", "assigned_at": 1, "completed_at": "2"}""",
                rec(),
            ).joinToString("\n"),
        )
        assertEquals(1, readHistory(file).size)
    }

    @Test
    fun v1LineHasNoIdOrDevice() {
        val credited = JSONArray().put(JSONObject().put("game", "a/b.gba").put("system", "GBA").put("seconds", 90))
        file.writeText(rec("game" to "a/b.gba", "title" to "B", "system" to "GBA", "credited" to credited))
        val e = readHistory(file).single()
        assertNull(e.id)
        assertEquals("", e.device)
        assertEquals(listOf("play_time", "GBA", "a/b.gba", "B"), listOf(e.type, e.system, e.game, e.title))
        assertEquals(listOf("a/b.gba" to 90L), e.credited)
    }

    @Test
    fun v2Fields() {
        val record = JSONObject().put("type", "play_time").put("assigned_at", 1000L).put("completed_at", 2000L)
        file.writeText(stamp(record, "play_time", "c1", "Brick").toString())
        val e = readHistory(file).single()
        assertEquals(recordId("c1", "play_time", 1000), e.id)
        assertEquals("Brick", e.device)
        assertTrue(e.credited.isEmpty())
    }

    @Test
    fun missingFileIsEmpty() {
        assertTrue(readHistory(File(tmp.root, "nope.jsonl")).isEmpty())
    }

    @Test
    fun entryQuestFeedsDescribeRefs() {
        file.writeText(rec())
        val q = entryQuest(readHistory(file).single())
        assertEquals("play_time", q.type)
        assertEquals(1000L, q.assignedAt)
        assertEquals("questPlayTime", describeRefs(q, evaluate(q, emptyList(), 2000)).first.key)
    }
}
