package io.github.kelsin.quests.core

import kotlin.random.Random

/** Options without [previousValue], unless that leaves nothing. */
private fun avoiding(options: List<String>, previousValue: String?): List<String> =
    options.filter { it != previousValue }.ifEmpty { options }

private fun gameQuest(type: String, g: Game, now: Long) = Quest(
    type = type, assignedAt = now, system = g.system, systemLabel = g.systemLabel,
    game = g.game, title = g.title,
)

private fun eligibleBonus(catalog: List<Game>, intervals: List<Interval>, recents: Set<String>, now: Long): List<String> {
    val prior = prior(intervals, recents)
    val hist = History(intervals, now)
    return Rules.BONUS_TYPES.filter { t ->
        when (t) {
            "variety" -> catalog.size >= Rules.VARIETY_COUNT
            "sampler" -> catalog.map { it.system }.toSet().size >= Rules.SAMPLER_COUNT
            "comeback" -> catalog.any { hist.comebackEligible(it.game) }
            else -> catalog.any { hist.neverPlayedBefore(it.game, prior) }
        }
    }
}

fun prior(intervals: List<Interval>, recents: Set<String>): Set<String> {
    val logged = intervals.mapNotNull { gameId(it.app) }.toSet()
    return recents.map { gameId(it) ?: it }.filter { it !in logged }.toSet()
}

/** The values [assign] picks from, after the avoid-previous filter. */
fun assignChoices(
    slot: String,
    catalog: List<Game>,
    intervals: List<Interval>,
    recents: Set<String>,
    now: Long,
    previous: Quest? = null,
): List<String> {
    require(slot in Rules.SLOTS) { "unknown slot: $slot" }
    if (catalog.isEmpty()) return emptyList()
    val sorted = catalog.sorted()
    return when (slot) {
        "play_time" -> listOf("play_time")
        "system_time" -> {
            val counts = sorted.groupingBy { it.system }.eachCount()
            avoiding(counts.filterValues { it >= Rules.MIN_SYSTEM_GAMES }.keys.sorted(), previous?.system)
        }
        "game_time" -> avoiding(sorted.map { it.game }, previous?.game)
        else -> avoiding(eligibleBonus(sorted, intervals, recents, now), previous?.type)
    }
}

fun assign(
    slot: String,
    catalog: List<Game>,
    intervals: List<Interval>,
    recents: Set<String>,
    now: Long,
    random: Random,
    previous: Quest? = null,
): Quest? {
    val opts = assignChoices(slot, catalog, intervals, recents, now, previous)
    if (opts.isEmpty()) return null
    val pick = opts[random.nextInt(opts.size)]
    if (slot == "play_time") return Quest(type = "play_time", assignedAt = now)
    val sorted = catalog.sorted()
    return when (slot) {
        "system_time" -> Quest(
            type = "system_time", assignedAt = now, system = pick,
            systemLabel = sorted.first { it.system == pick }.systemLabel,
        )
        "game_time" -> gameQuest("game_time", sorted.first { it.game == pick }, now)
        else -> if (pick == "new_game") {
            Quest(type = pick, assignedAt = now, priorRecents = prior(intervals, recents).sorted())
        } else {
            Quest(type = pick, assignedAt = now)
        }
    }
}
