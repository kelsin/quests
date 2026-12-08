package io.github.kelsin.quests.core

import java.io.File
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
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
            check(root.isDirectory) { "rules.cases is not a directory: $root" }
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
            val empty = AREAS - out.map { it[0] as String }.toSet()
            check(empty.isEmpty()) { "no rule cases found for areas $empty under $root" }
            return out
        }
    }

    @Test
    fun run() = runCase(area, case)
}

private val AREAS = setOf("progress", "assign", "board", "folding", "finish", "describe", "suggest", "history")

class RulesDispatchTest {
    @Test
    fun unknownAreaFails() {
        try {
            runCase("nope", JSONObject())
            fail("expected AssertionError")
        } catch (e: AssertionError) {
            assertTrue(e.message!!.contains("unknown area nope"))
        }
    }
}

private fun runCase(area: String, case: JSONObject) {
    when (area) {
        "progress" -> runProgress(case)
        "assign" -> runAssign(case)
        "board" -> runBoard(case)
        "folding" -> runFolding(case)
        "finish" -> runFinish(case)
        "describe" -> runDescribe(case)
        "suggest" -> runSuggest(case)
        "history" -> runHistory(case)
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

private fun runFinish(c: JSONObject) {
    val got = finishedAt(Quest.fromJson(c.getJSONObject("quest")), intervals(c.getJSONArray("intervals")), c.getLong("now"))
    assertEquals(if (c.isNull("expect")) null else c.getLong("expect"), got)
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

private fun games(rows: JSONArray): List<Game> =
    List(rows.length()) { val r = rows.getJSONArray(it); Game(r.getString(0), r.getString(1), r.getString(2), r.getString(3)) }

private fun strings(arr: JSONArray): List<String> = List(arr.length()) { arr.getString(it) }

private fun runAssign(c: JSONObject) {
    val ex = c.getJSONObject("expect")
    val previous = c.optJSONObject("previous")?.let { Quest.fromJson(it) }
    val got = assignChoices(
        c.getString("slot"), games(c.getJSONArray("catalog")), intervals(c.getJSONArray("intervals")),
        strings(c.getJSONArray("recents")).toSet(), c.getLong("now"), previous,
    )
    assertEquals(strings(ex.getJSONArray("choices")).sorted(), got.sorted())
    if (ex.has("prior_recents")) {
        val prior = prior(intervals(c.getJSONArray("intervals")), strings(c.getJSONArray("recents")).toSet())
        assertEquals(strings(ex.getJSONArray("prior_recents")), prior.sorted())
    }
}

private fun runBoard(c: JSONObject) {
    val slotsJson = c.getJSONObject("slots")
    val slots = slotsJson.keys().asSequence().associateWith { Quest.fromJson(slotsJson.getJSONObject(it)) }
    val (out, comps) = refresh(
        slots, intervals(c.getJSONArray("intervals")), { games(c.getJSONArray("catalog")) },
        { strings(c.getJSONArray("recents")).toSet() }, c.getLong("now"), Random(0),
    )
    val ex = c.getJSONObject("expect")
    assertEquals(strings(ex.getJSONArray("completed")), comps.map { it.slot })
    assertEquals(strings(ex.getJSONArray("kept")), out.keys.filter { out[it] == slots[it] })
    assertEquals(strings(ex.getJSONArray("filled")), out.keys.toList())
    if (ex.has("records")) {
        val want = ex.getJSONArray("records")
        assertEquals(want.length(), comps.size)
        for (i in comps.indices) {
            assertEquals("record $i", canon(want.getJSONObject(i)), canon(comps[i].record))
        }
    }
}

private fun runDescribe(c: JSONObject) {
    val p = c.getJSONObject("progress")
    val prog = Progress(
        p.getBoolean("done"),
        if (p.isNull("remaining_s")) null else p.getLong("remaining_s"),
        if (p.isNull("remaining_count")) null else p.getInt("remaining_count"),
        emptyMap(),
    )
    val (title, status) = describeRefs(Quest.fromJson(c.getJSONObject("quest")), prog)
    val ex = c.getJSONObject("expect")
    fun want(k: String): Ref {
        val r = ex.getJSONObject(k)
        val a = r.getJSONObject("args")
        return Ref(r.getString("key"), a.keys().asSequence().associateWith { key -> a.get(key).let { if (it is Number && it !is Double) it.toLong() else it } })
    }
    assertEquals(want("title"), title)
    assertEquals(want("status"), status)
}

private fun runSuggest(c: JSONObject) {
    val got = suggestChoices(
        Quest.fromJson(c.getJSONObject("quest")), intervals(c.getJSONArray("intervals")),
        games(c.getJSONArray("catalog")), c.getLong("now"), strings(c.getJSONArray("exclude")).toSet(),
    )
    val ex = c.getJSONObject("expect")
    assertEquals(if (ex.isNull("in_progress")) null else ex.getString("in_progress"), got.inProgress?.game)
    assertEquals(strings(ex.getJSONArray("candidates")).sorted(), got.candidates.map { it.game }.sorted())
}

/** Order-insensitive-for-keys, int-width-insensitive form of a JSON value (this org.json has no `similar`). */
private fun canon(v: Any?): Any? = when (v) {
    is JSONObject -> v.keys().asSequence().sorted().associateWith { canon(v.get(it)) }
    is JSONArray -> List(v.length()) { canon(v.get(it)) }
    is Number -> v.toLong()
    JSONObject.NULL -> null
    else -> v
}

private fun runHistory(c: JSONObject) {
    assertEquals(c.getString("expect"), recordId(c.getString("card"), c.getString("slot"), c.getLong("assigned_at")))
}
