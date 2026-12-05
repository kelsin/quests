package io.github.kelsin.quests.core

import kotlin.random.Random

data class Suggestion(val game: Game, val launchNow: Boolean)

data class Choices(val inProgress: Game?, val candidates: List<Game>)

/** Catalog game closest to completion among credited games, or null. */
private fun inProgress(
    quest: Quest,
    cr: Map<String, Long>,
    catalog: List<Game>,
    recent: Map<String, Long>,
    exclude: Set<String>,
): Game? {
    val t = quest.type
    val pool: Map<String, Long> = when (t) {
        "sampler" -> {
            val done = cr.filterValues { it >= Rules.SAMPLER_PER_GAME_S }.keys.map(::systemOf).toSet()
            cr.filter { (g, s) -> systemOf(g) !in done && s < Rules.SAMPLER_PER_GAME_S }
        }
        "variety" -> cr.filterValues { it < Rules.VARIETY_PER_GAME_S }
        else -> cr
    }
    val byId = catalog.associateBy { it.game }
    val best = pool.keys.filter { it in byId && it !in exclude }
    if (best.isEmpty()) return null
    return byId[best.maxWithOrNull(compareBy({ pool.getValue(it) }, { recent[it] ?: 0L }))]
}

private fun candidates(quest: Quest, cr: Map<String, Long>, intervals: List<Interval>, catalog: List<Game>): List<Game> {
    when (quest.type) {
        "play_time" -> return catalog.toList()
        "system_time" -> return catalog.filter { it.system == quest.system }
        "game_time" -> return catalog.filter { it.game == quest.game }
        "variety" -> return catalog.filter { (cr[it.game] ?: 0L) < Rules.VARIETY_PER_GAME_S }
        "sampler" -> {
            val done = cr.filterValues { it >= Rules.SAMPLER_PER_GAME_S }.keys.map(::systemOf).toSet()
            return catalog.filter { systemOf(it.game) !in done }
        }
    }
    val hist = History(intervals, quest.assignedAt)
    if (quest.type == "comeback") return catalog.filter { hist.comebackEligible(it.game) }
    return catalog.filter { hist.neverPlayedBefore(it.game, quest.priorRecents) }
}

/** The deterministic part of [suggest]: the in-progress game, else the pool to draw from. */
fun suggestChoices(
    quest: Quest,
    intervals: List<Interval>,
    catalog: List<Game>,
    now: Long,
    exclude: Set<String> = emptySet(),
): Choices {
    val cr = credited(quest, intervals, now)
    val inProg = inProgress(quest, cr, catalog, lastPlayed(intervals), exclude)
    val cands = candidates(quest, cr, intervals, catalog).filter { it.game !in exclude }
    return Choices(inProg, cands)
}

fun suggest(
    quest: Quest,
    intervals: List<Interval>,
    catalog: List<Game>,
    now: Long,
    random: Random,
    exclude: Set<String> = emptySet(),
): Suggestion? {
    val (inProg, cands) = suggestChoices(quest, intervals, catalog, now, exclude)
    if (inProg != null) return Suggestion(inProg, true)
    if (cands.isEmpty()) return null
    if (cands.size == 1) return Suggestion(cands[0], true)
    return Suggestion(cands[random.nextInt(cands.size)], false)
}
