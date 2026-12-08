package io.github.kelsin.quests.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val file get() = File(tmp.root, "data/card.json")

    @Test
    fun createsAndKeepsCard() {
        val first = loadCard(file)
        assertTrue(first.isNotEmpty())
        assertEquals(first, JSONObject(file.readText()).getString("card"))
        assertEquals(first, loadCard(file))
    }

    @Test
    fun keepsExistingCardAndName() {
        file.parentFile!!.mkdirs()
        file.writeText("""{"card": "abc", "name": "Pocket"}""")
        assertEquals("abc", loadCard(file))
        assertEquals("Pocket", JSONObject(file.readText()).getString("name"))
    }

    @Test
    fun corruptCardIsRecreated() {
        for (bad in listOf("{garbage", "{}", """{"card": ""}""", """{"card": 5}""", "[]")) {
            file.parentFile!!.mkdirs()
            file.writeText(bad)
            val card = loadCard(file)
            assertTrue(bad, card.isNotEmpty())
            val stored = JSONObject(file.readText()).opt("card")
            assertTrue(bad, stored is String)
            assertEquals(bad, card, stored)
        }
    }

    @Test
    fun unwritableCardStillReturnsOne() {
        val blocker = tmp.newFile("blocker")
        assertTrue(loadCard(File(blocker, "card.json")).isNotEmpty())
    }

    @Test
    fun stampAddsIdentityAndKeepsOriginal() {
        val record = JSONObject().put("assigned_at", 1000L).put("slot", "play_time")
        val out = stamp(record, "play_time", "card-1", "dev")
        assertEquals(2, out.getInt("v"))
        assertEquals("card-1", out.getString("card"))
        assertEquals("dev", out.getString("device"))
        assertEquals("f73c699f34342986d1de5856bf221a21", out.getString("id"))
        assertEquals("play_time", out.getString("slot"))
        assertTrue(!record.has("id"))
        assertNotEquals(record, out)
    }
}
