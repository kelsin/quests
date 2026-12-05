package io.github.kelsin.quests.core

import org.json.JSONArray
import org.json.JSONObject

val QUEST_TYPES: List<String> = Rules.SLOTS.take(3) + Rules.BONUS_TYPES

data class Interval(val app: String, val start: Long, val stop: Long)

data class Game(
    val game: String, // Roms-relative id
    val system: String,
    val title: String,
    val systemLabel: String,
) : Comparable<Game> {
    override fun compareTo(other: Game): Int =
        compareValuesBy(this, other, Game::game, Game::system, Game::title, Game::systemLabel)
}

data class Quest(
    val type: String,
    val assignedAt: Long,
    val system: String? = null,
    val systemLabel: String? = null,
    val game: String? = null,
    val title: String? = null,
    val priorRecents: List<String> = emptyList(),
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("type", type)
        o.put("assigned_at", assignedAt)
        system?.let { o.put("system", it) }
        systemLabel?.let { o.put("system_label", it) }
        game?.let { o.put("game", it) }
        title?.let { o.put("title", it) }
        if (priorRecents.isNotEmpty()) o.put("prior_recents", JSONArray(priorRecents))
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Quest {
            val type = o.opt("type")
            require(type is String && type in QUEST_TYPES) { "bad quest type: $type" }
            val assignedAt = o.opt("assigned_at")
            require(assignedAt is Int || assignedAt is Long) { "assigned_at must be an int" }
            fun str(key: String): String? {
                if (o.isNull(key)) return null
                val v = o.get(key)
                require(v is String) { "$key must be a string" }
                return v
            }
            val recents = mutableListOf<String>()
            if (o.has("prior_recents")) {
                val arr = o.get("prior_recents")
                require(arr is JSONArray) { "prior_recents must be a list of strings" }
                for (i in 0 until arr.length()) {
                    val r = arr.get(i)
                    require(r is String) { "prior_recents must be a list of strings" }
                    recents.add(r)
                }
            }
            return Quest(
                type = type,
                assignedAt = (assignedAt as Number).toLong(),
                system = str("system"),
                systemLabel = str("system_label"),
                game = str("game"),
                title = str("title"),
                priorRecents = recents,
            )
        }
    }
}

/**
 * Roms-relative id from a path with a 'Roms' directory (last one), else null.
 * 'Roms/' must start the path or follow a '/', so '.../MyRoms/x' is not a match.
 */
fun gameId(path: String): String? {
    val idx = path.lastIndexOf("/Roms/")
    if (idx >= 0) return path.substring(idx + 1)
    return if (path.startsWith("Roms/")) path else null
}

/**
 * Fold a folder-launched game's logged file id to its folder id.
 * 'Roms/<SYS>/.../<dir>/<launch_file>' becomes 'Roms/<SYS>/.../<dir>' when launchFiles maps <SYS>
 * to <launch_file>. At least one directory must sit between <SYS> and the file, so
 * 'Roms/<SYS>/<launch_file>' is left alone.
 */
fun foldId(gid: String, launchFiles: Map<String, String>): String {
    val parts = gid.split("/")
    if (parts.size < 4 || parts[0] != "Roms") return gid
    if (launchFiles[parts[1]] != parts.last()) return gid
    return parts.dropLast(1).joinToString("/")
}

/** Apply [foldId] to every 'Roms/' interval; other apps pass through unchanged. */
fun foldIntervals(intervals: List<Interval>, launchFiles: Map<String, String>): List<Interval> =
    intervals.map { if (it.app.startsWith("Roms/")) it.copy(app = foldId(it.app, launchFiles)) else it }

/** Fold a saved quest's game and priorRecents ids (v0.1.0 saved inner files). */
fun foldQuest(quest: Quest, launchFiles: Map<String, String>): Quest {
    val game = quest.game?.takeIf { it.isNotEmpty() }?.let { foldId(it, launchFiles) } ?: quest.game
    val recents = quest.priorRecents.map { foldId(it, launchFiles) }
    if (game == quest.game && recents == quest.priorRecents) return quest
    return quest.copy(game = game, priorRecents = recents)
}
