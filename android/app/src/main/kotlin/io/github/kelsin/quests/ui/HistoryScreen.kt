package io.github.kelsin.quests.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import io.github.kelsin.quests.core.HistoryEntry
import io.github.kelsin.quests.core.QUEST_TYPES
import io.github.kelsin.quests.core.Ref
import io.github.kelsin.quests.core.describeRefs
import io.github.kelsin.quests.core.entryQuest
import io.github.kelsin.quests.core.evaluate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun whenText(seconds: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(seconds * 1000))

/** Game name for a credited id: the last path segment without its extension, as spruce's `_game_name`. */
internal fun gameName(id: String): String {
    val last = id.replace('\\', '/').trimEnd('/').substringAfterLast('/')
    return last.substringBeforeLast('.', last)
}

private fun minutes(seconds: Long): Long = if (seconds > 0) maxOf(1L, seconds / 60) else 0L

private fun title(e: HistoryEntry): Ref {
    val quest = entryQuest(e)
    return describeRefs(quest, evaluate(quest, emptyList(), e.completedAt)).first
}

/**
 * Completed quests, newest first, as spruce's History. A (or a tap) on a row shows its detail; B closes the detail,
 * then the screen.
 */
@Composable
fun HistoryScreen(entries: List<HistoryEntry>?, onBack: () -> Unit) {
    val shown = remember(entries) { entries.orEmpty().filter { it.type in QUEST_TYPES } }
    var selected by remember { mutableStateOf<Int?>(null) }
    var last by remember { mutableStateOf(0) }
    val focus = remember { FocusRequester() }
    val open = selected
    val close = { if (open != null) selected = null else onBack() }
    BackHandler(onBack = close)
    if (open != null && open < shown.size) {
        val e = shown[open]
        Column(
            Modifier.fillMaxSize().gamepad(onA = close, onB = close).focusRequester(focus).focusable()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text(title(e)), style = MaterialTheme.typography.titleLarge)
            if (e.device.isNotEmpty()) Text(e.device, style = MaterialTheme.typography.bodyMedium)
            Text(
                text(Ref("historyDates", mapOf("assigned" to whenText(e.assignedAt), "completed" to whenText(e.completedAt)))),
                style = MaterialTheme.typography.bodyMedium,
            )
            e.credited.forEach { (game, seconds) ->
                Text(
                    text(Ref("historyGame", mapOf("title" to gameName(game), "mins" to minutes(seconds)))),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        LaunchedEffect(open) { focus.requestFocus() }
    } else {
        Column(
            Modifier.fillMaxSize().gamepad(onB = onBack).let { if (shown.isEmpty()) it.focusRequester(focus).focusable() else it }
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text("history"), style = MaterialTheme.typography.headlineSmall)
            if (entries != null && shown.isEmpty()) Text(text("historyEmpty"), style = MaterialTheme.typography.bodyMedium)
            shown.forEachIndexed { i, e ->
                val modifier = Modifier.fillMaxWidth().let { if (i == last) it.focusRequester(focus) else it }
                Pressable(onClick = { last = i; selected = i }, modifier = modifier) {
                    Column(Modifier.weight(1f)) {
                        Text(text(title(e)), style = MaterialTheme.typography.titleMedium)
                        Text(whenText(e.completedAt), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        LaunchedEffect(shown.size, open) { focus.requestFocus() }
    }
}
