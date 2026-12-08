package io.github.kelsin.quests.core

import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

private val TIME_TARGETS = mapOf(
    "play_time" to Rules.PLAY_TIME_S,
    "system_time" to Rules.SYSTEM_TIME_S,
    "game_time" to Rules.GAME_TIME_S,
    "comeback" to Rules.COMEBACK_S,
    "new_game" to Rules.NEW_GAME_S,
)

data class Completion(val slot: String, val quest: Quest, val progress: Progress, val record: JSONObject)

private fun target(quest: Quest): Any = when (quest.type) {
    "variety" -> JSONObject().put("count", Rules.VARIETY_COUNT).put("per_game_s", Rules.VARIETY_PER_GAME_S)
    "sampler" -> JSONObject().put("count", Rules.SAMPLER_COUNT).put("per_game_s", Rules.SAMPLER_PER_GAME_S)
    else -> TIME_TARGETS.getValue(quest.type)
}

private fun record(quest: Quest, progress: Progress, finished: Long): JSONObject {
    val credited = JSONArray()
    for ((g, s) in progress.credited.toSortedMap()) {
        credited.put(JSONObject().put("game", g).put("system", systemOf(g)).put("seconds", s))
    }
    return JSONObject()
        .put("type", quest.type)
        .put("system", quest.system ?: JSONObject.NULL)
        .put("game", quest.game ?: JSONObject.NULL)
        .put("title", quest.title ?: JSONObject.NULL)
        .put("assigned_at", quest.assignedAt)
        .put("completed_at", finished)
        .put("target", target(quest))
        .put("credited", credited)
}

private fun namedSystem(quest: Quest): String? {
    if (quest.type == "system_time") return quest.system
    val game = quest.game
    if (!game.isNullOrEmpty() && game.count { it == '/' } >= 2) return game.split("/")[1]
    return quest.system
}

/**
 * [systemsFn] lists only the games in those systems; it keeps the vanished-quest check from
 * scanning the whole library. Without it that check filters [catalogFn]'s result.
 */
fun refresh(
    slots: Map<String, Quest>,
    intervals: List<Interval>,
    catalogFn: () -> List<Game>,
    recentsFn: () -> Set<String>,
    now: Long,
    random: Random,
    systemsFn: ((Set<String>) -> List<Game>)? = null,
): Pair<Map<String, Quest>, List<Completion>> {
    val catalog by lazy(catalogFn)
    val recents by lazy(recentsFn)

    fun new(slot: String, previous: Quest? = null): Quest? =
        assign(slot, catalog, intervals, recents, now, random, previous)

    val out = HashMap<String, Quest>()
    val completions = mutableListOf<Completion>()
    for (slot in Rules.SLOTS) {
        val quest = slots[slot] ?: continue
        val progress = evaluate(quest, intervals, now)
        if (progress.done) {
            completions.add(Completion(slot, quest, progress, record(quest, progress, finishedAt(quest, intervals, now)!!)))
            new(slot, quest)?.let { out[slot] = it }
        } else {
            out[slot] = quest
        }
    }

    var kept = out.keys.filter { out[it] === slots[it] }.toSet()
    val named = kept.filter { out.getValue(it).type in setOf("game_time", "system_time") }
        .map { namedSystem(out.getValue(it)) }
    if (named.isNotEmpty()) {
        val names = named.filterNotNull().filter { it.isNotEmpty() }.toSet()
        val listing = systemsFn?.invoke(names) ?: catalog.filter { it.system in names }
        // An unreadable card lists nothing; that must not look like every quest vanishing.
        if (listing.isEmpty() && catalog.isEmpty()) kept = emptySet()
        val ids = listing.map { it.game }.toSet()
        val perSystem = listing.groupingBy { it.system }.eachCount()
        for (slot in Rules.SLOTS) {
            if (slot !in kept) continue
            val quest = out.getValue(slot)
            val gone = (quest.type == "game_time" && quest.game !in ids) ||
                (quest.type == "system_time" && (perSystem[quest.system] ?: 0) < Rules.MIN_SYSTEM_GAMES)
            if (gone) {
                out.remove(slot)
                new(slot, quest)?.let { out[slot] = it }
            }
        }
    }

    for (slot in Rules.SLOTS) {
        if (slot !in out) new(slot)?.let { out[slot] = it }
    }
    return Rules.SLOTS.filter { it in out }.associateWith { out.getValue(it) } to completions
}

data class Ref(val key: String, val args: Map<String, Any>)

private fun minutes(seconds: Long): Long = -Math.floorDiv(-seconds, 60L)

fun describeRefs(quest: Quest, progress: Progress): Pair<Ref, Ref> {
    val t = quest.type
    val title = when (t) {
        "variety" -> Ref("questVariety", mapOf("count" to Rules.VARIETY_COUNT.toLong(), "mins" to Rules.VARIETY_PER_GAME_S / 60))
        "sampler" -> Ref("questSampler", mapOf("count" to Rules.SAMPLER_COUNT.toLong(), "mins" to Rules.SAMPLER_PER_GAME_S / 60))
        else -> {
            val mins = minutes(TIME_TARGETS.getValue(t))
            when (t) {
                "play_time" -> Ref("questPlayTime", mapOf("mins" to mins))
                "system_time" -> Ref(
                    "questSystemTime",
                    mapOf("mins" to mins, "system" to (quest.systemLabel?.takeIf { it.isNotEmpty() } ?: quest.system.orEmpty())),
                )
                "game_time" -> Ref("questGameTime", mapOf("title" to quest.title.orEmpty(), "mins" to mins))
                "comeback" -> Ref("questComeback", mapOf("days" to Rules.COMEBACK_ABSENCE_S / 86400, "mins" to mins))
                else -> Ref("questNewGame", mapOf("mins" to mins))
            }
        }
    }
    if (progress.done) return title to Ref("done", emptyMap())
    progress.remainingCount?.let { count ->
        val noun = if (t == "variety") "game" else "system"
        val key = if (count == 1) "${noun}Left" else "${noun}sLeft"
        return title to Ref(key, mapOf("count" to count.toLong()))
    }
    return title to Ref("minLeft", mapOf("mins" to minutes(progress.remainingS ?: 0L)))
}
