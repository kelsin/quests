package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Completion
import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.HistoryEntry
import io.github.kelsin.quests.core.Interval
import io.github.kelsin.quests.core.Quest
import io.github.kelsin.quests.core.Ref
import io.github.kelsin.quests.core.Rules
import io.github.kelsin.quests.core.Suggestion
import io.github.kelsin.quests.core.appendHistory
import io.github.kelsin.quests.core.describeRefs
import io.github.kelsin.quests.core.evaluate
import io.github.kelsin.quests.core.loadState
import io.github.kelsin.quests.core.readHistory
import io.github.kelsin.quests.core.refresh
import io.github.kelsin.quests.core.saveState
import io.github.kelsin.quests.core.stamp
import io.github.kelsin.quests.core.writeAtomic
import io.github.kelsin.quests.core.suggest
import io.github.kelsin.quests.esde.Catalog
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import kotlin.random.Random

data class Row(val slot: String, val quest: Quest?, val title: Ref, val status: Ref?, val game: Game?)

data class BoardState(val rows: List<Row>, val completions: List<Completion>)

class QuestsController(
    private val stateFile: File,
    private val historyFile: File,
    private val card: String,
    private val device: String,
    private val catalog: Catalog,
    private val playLog: PlayLog,
    private val random: Random,
    private val clock: () -> Long,
    /** Best-effort copy of [historyFile] that adb can pull (external files dir); null disables it. */
    private val historyMirror: File? = null,
) {
    private val lock = Mutex()
    private var slots: Map<String, Quest> = emptyMap()
    private var intervals: List<Interval> = emptyList()
    private var games: List<Game> = emptyList()
    private var now = 0L
    private var saved = false

    /** Completed quests from history.jsonl, newest first. Blocking file IO: run on Dispatchers.IO. */
    fun history(): List<HistoryEntry> = readHistory(historyFile)

    suspend fun open(): BoardState = lock.withLock {
        now = clock()
        intervals = timed("activity") { playLog.intervals() }
        games = timed("catalog") { catalog.games() }
        val (fresh, completions) = timed("refresh") {
            refresh(loadState(stateFile), intervals, catalog::games, catalog::recents, now, random, catalog::systems)
        }
        slots = fresh
        // State first: if it can't be saved, skip history so the completion isn't appended again on every open.
        saved = save()
        var appended = false
        if (saved) {
            for (c in completions) {
                try {
                    appendHistory(historyFile, stamp(c.record, c.slot, card, device))
                    appended = true
                } catch (e: IOException) {
                    // History is best-effort; the quest is already replaced in saved state.
                }
            }
        }
        mirrorHistory(appended)
        BoardState(rows(), completions)
    }

    fun suggestion(slot: String, exclude: Set<String>): Suggestion? {
        val quest = slots[slot] ?: return null
        return timed("suggest") { suggest(quest, intervals, games, now, random, exclude) }
    }

    suspend fun beforeLaunch() = lock.withLock {
        if (saved) save()
    }

    /** Copies the private history to [historyMirror] after an append, or when the mirror is missing or shorter. */
    private fun mirrorHistory(appended: Boolean) {
        val mirror = historyMirror ?: return
        try {
            if (!historyFile.isFile) return
            if (appended || !mirror.isFile || mirror.length() < historyFile.length()) {
                writeAtomic(mirror, historyFile.readBytes())
            }
        } catch (e: IOException) {
            // The private file is the source of truth; the mirror must never break the app.
        } catch (e: SecurityException) {
        }
    }

    private fun save(): Boolean = try {
        saveState(stateFile, slots)
        true
    } catch (e: IOException) {
        false
    }

    private fun rows(): List<Row> {
        val byId = games.associateBy { it.game }
        return Rules.SLOTS.map { slot ->
            val quest = slots[slot]
            if (quest == null) {
                Row(slot, null, Ref("noQuest", emptyMap()), null, null)
            } else {
                val (title, status) = describeRefs(quest, evaluate(quest, intervals, now))
                Row(slot, quest, title, status, quest.game?.let(byId::get))
            }
        }
    }
}
