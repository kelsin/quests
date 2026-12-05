package io.github.kelsin.quests.core

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.Assert.fail
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Runs the shared rule conformance cases in rules/cases (see rules/cases/README.md). */
@RunWith(Parameterized::class)
class RulesCasesTest(private val area: String, private val case: JSONObject, @Suppress("unused") private val name: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}/{2}")
        fun cases(): List<Array<Any>> {
            val root = File(System.getProperty("rules.cases")!!)
            val out = mutableListOf<Array<Any>>()
            for (areaDir in root.listFiles { f -> f.isDirectory }!!.sortedBy { it.name }) {
                for (file in areaDir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }) {
                    val arr = JSONObject(file.readText()).getJSONArray("cases")
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        out.add(arrayOf(areaDir.name, c, c.getString("name")))
                    }
                }
            }
            return out
        }
    }

    @Test
    fun run() {
        when (area) {
            "progress" -> runProgress(case)
            "folding" -> runFolding(case)
            "assign", "board", "describe", "suggest" -> assumeTrue("pending Task 3", false)
            else -> fail("unknown area $area")
        }
    }

    private fun intervals(rows: JSONArray): List<Interval> =
        List(rows.length()) { val r = rows.getJSONArray(it); Interval(r.getString(0), r.getLong(1), r.getLong(2)) }

    private fun runProgress(c: JSONObject) {
        val p = evaluate(Quest.fromJson(c.getJSONObject("quest")), intervals(c.getJSONArray("intervals")), c.getLong("now"))
        val ex = c.getJSONObject("expect")
        assertEquals(ex.getBoolean("done"), p.done)
        assertEquals(if (ex.isNull("remaining_s")) null else ex.getLong("remaining_s"), p.remainingS)
        assertEquals(if (ex.isNull("remaining_count")) null else ex.getInt("remaining_count"), p.remainingCount)
        val credited = ex.getJSONObject("credited")
        assertEquals(credited.keys().asSequence().associateWith { credited.getLong(it) }, p.credited)
    }

    private fun runFolding(c: JSONObject) {
        val input = c.getString("input")
        val got = if (c.getString("kind") == "game_id") {
            gameId(input)
        } else {
            val lf = c.optJSONObject("launch_files")
            foldId(input, lf?.keys()?.asSequence()?.associateWith { lf.getString(it) } ?: emptyMap())
        }
        assertEquals(if (c.isNull("expect")) null else c.getString("expect"), got)
    }
}
