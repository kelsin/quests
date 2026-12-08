package io.github.kelsin.quests.core

data class Progress(
    val done: Boolean,
    val remainingS: Long?,
    val remainingCount: Int?,
    val credited: Map<String, Long>,
)

private val TARGETS = mapOf(
    "play_time" to Rules.PLAY_TIME_S,
    "system_time" to Rules.SYSTEM_TIME_S,
    "game_time" to Rules.GAME_TIME_S,
)

fun systemOf(game: String): String {
    val parts = game.split("/")
    return if (parts.size >= 3) parts[1] else ""
}

fun lastPlayed(intervals: List<Interval>): Map<String, Long> {
    val out = HashMap<String, Long>()
    for (i in intervals) {
        val g = gameId(i.app) ?: continue
        if (i.stop > (out[g] ?: 0L)) out[g] = i.stop
    }
    return out
}

/** One pass over the intervals logged before [assignedAt], for O(1) per-game checks. */
class History(intervals: List<Interval>, private val assignedAt: Long) {
    private val lastStop = HashMap<String, Long>()

    init {
        for (i in intervals) {
            if (i.start >= assignedAt) continue
            val g = gameId(i.app) ?: continue
            if (i.stop > (lastStop[g] ?: 0L)) lastStop[g] = i.stop
        }
    }

    fun comebackEligible(game: String): Boolean {
        val stop = lastStop[game] ?: return false
        return stop <= assignedAt - Rules.COMEBACK_ABSENCE_S
    }

    fun neverPlayedBefore(game: String, priorRecents: Collection<String>): Boolean =
        game !in priorRecents && game !in lastStop
}

fun credited(quest: Quest, intervals: List<Interval>, now: Long): Map<String, Long> {
    val perGame = LinkedHashMap<String, Long>()
    for (i in intervals) {
        val g = gameId(i.app)
        if (g == null || i.start < quest.assignedAt || i.start > now) continue
        val secs = minOf(i.stop, now) - i.start
        if (secs <= 0) continue
        perGame[g] = (perGame[g] ?: 0L) + secs
    }
    return when (quest.type) {
        "system_time" -> perGame.filterKeys { systemOf(it) == quest.system }
        "game_time" -> perGame.filterKeys { it == quest.game }
        "comeback" -> History(intervals, quest.assignedAt).let { h -> perGame.filterKeys { h.comebackEligible(it) } }
        "new_game" -> History(intervals, quest.assignedAt).let { h ->
            perGame.filterKeys { h.neverPlayedBefore(it, quest.priorRecents) }
        }
        else -> perGame
    }
}

fun evaluate(quest: Quest, intervals: List<Interval>, now: Long): Progress {
    val cr = credited(quest, intervals, now)
    val t = quest.type
    TARGETS[t]?.let { target ->
        val left = maxOf(0L, target - cr.values.sum())
        return Progress(left == 0L, left, null, cr)
    }
    if (t == "variety") {
        val left = maxOf(0, Rules.VARIETY_COUNT - cr.values.count { it >= Rules.VARIETY_PER_GAME_S })
        return Progress(left == 0, null, left, cr)
    }
    if (t == "sampler") {
        val systems = cr.filterValues { it >= Rules.SAMPLER_PER_GAME_S }.keys.map(::systemOf).toSet()
        val left = maxOf(0, Rules.SAMPLER_COUNT - systems.size)
        return Progress(left == 0, null, left, cr)
    }
    // comeback / new_game: one game must reach the threshold
    val target = if (t == "comeback") Rules.COMEBACK_S else Rules.NEW_GAME_S
    val left = maxOf(0L, target - (cr.values.maxOrNull() ?: 0L))
    return Progress(left == 0L, left, null, cr)
}

/** Smallest integer t in [assignedAt, now] at which the quest is done; null if not done at [now]. */
fun finishedAt(quest: Quest, intervals: List<Interval>, now: Long): Long? {
    if (!evaluate(quest, intervals, now).done) return null
    var lo = minOf(quest.assignedAt, now)
    var hi = now
    while (lo < hi) {
        val mid = lo + (hi - lo) / 2
        if (evaluate(quest, intervals, mid).done) hi = mid else lo = mid + 1
    }
    return lo
}
