package io.github.kelsin.quests.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** One completed quest from history.jsonl; mirrors quests/core/history.py `Entry`. */
data class HistoryEntry(
    val id: String?,
    val completedAt: Long,
    val assignedAt: Long,
    val type: String,
    val system: String?,
    val game: String?,
    val title: String?,
    val device: String,
    val credited: List<Pair<String, Long>>,
)

private fun JSONObject.stringOrNull(key: String): String? = opt(key) as? String

private fun JSONObject.intOrNull(key: String): Long? = opt(key).let { if (it is Int || it is Long) (it as Number).toLong() else null }

private fun entry(o: JSONObject): HistoryEntry? {
    val type = o.stringOrNull("type") ?: return null
    val completed = o.intOrNull("completed_at") ?: return null
    val assigned = o.intOrNull("assigned_at") ?: return null
    val credited = mutableListOf<Pair<String, Long>>()
    (o.opt("credited") as? JSONArray)?.let { arr ->
        for (i in 0 until arr.length()) {
            val c = arr.opt(i) as? JSONObject ?: continue
            val game = c.stringOrNull("game") ?: continue
            val seconds = c.opt("seconds") as? Number ?: continue
            credited.add(game to seconds.toLong())
        }
    }
    return HistoryEntry(
        o.stringOrNull("id"), completed, assigned, type, o.stringOrNull("system"), o.stringOrNull("game"), o.stringOrNull("title"),
        o.stringOrNull("device").orEmpty(), credited,
    )
}

/** Completed quests, newest first. Skips blank, corrupt and incomplete lines; a missing or unreadable file is empty. */
fun readHistory(file: File): List<HistoryEntry> {
    val entries = mutableListOf<HistoryEntry>()
    try {
        file.forEachLine { line ->
            try {
                entry(JSONObject(line))?.let { entries.add(it) }
            } catch (e: JSONException) {
                // Blank, corrupt or not an object.
            }
        }
    } catch (e: IOException) {
        // Missing or unreadable.
    }
    return entries.sortedByDescending { it.completedAt }
}

fun entryQuest(e: HistoryEntry): Quest = Quest(type = e.type, assignedAt = e.assignedAt, system = e.system, game = e.game, title = e.title)
