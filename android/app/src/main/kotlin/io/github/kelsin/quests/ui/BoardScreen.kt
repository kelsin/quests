package io.github.kelsin.quests.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import io.github.kelsin.quests.app.Row
import io.github.kelsin.quests.core.Ref
import java.io.File

private const val SYSTEM_TIME = "system_time"

/**
 * The four quest slots. A on a row selects it, B exits, X opens History, Y does nothing; focus starts on row [index]. Select, or the footer below the
 * rows, opens Diagnostics; the footer also opens History.
 */
@Composable
fun BoardScreen(
    rows: List<Row>,
    mediaRoot: File,
    libraryEmpty: Boolean,
    notice: Ref?,
    index: Int,
    onSelect: (Int) -> Unit,
    onDiagnostics: () -> Unit,
    onHistory: () -> Unit,
    onExit: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onExit)
    Column(
        Modifier.fillMaxSize().gamepad(onX = onHistory, onY = {}, onB = onExit, onSelect = onDiagnostics).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text("title"), style = MaterialTheme.typography.headlineSmall)
        if (libraryEmpty) Text(text("libraryEmpty"), color = MaterialTheme.colorScheme.error)
        if (notice != null) Text(text(notice), color = MaterialTheme.colorScheme.error)
        rows.forEachIndexed { i, row ->
            val modifier = Modifier.fillMaxWidth().let { if (i == index) it.focusRequester(focus) else it }
            Pressable(onClick = { onSelect(i) }, modifier = modifier) {
                RowArt(row, mediaRoot)
                Column(Modifier.weight(1f)) {
                    Text(text(row.title), style = MaterialTheme.typography.titleMedium)
                    row.status?.let { Text(text(it), style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        Pressable(onClick = onHistory) {
            Text(text("history"), style = MaterialTheme.typography.bodyMedium)
        }
        Pressable(onClick = onDiagnostics) {
            Text(text("diagnostics"), style = MaterialTheme.typography.bodyMedium)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The game's art, or the system logo for a system-time quest; nothing otherwise. */
@Composable
private fun RowArt(row: Row, mediaRoot: File) {
    val quest = row.quest
    val game = row.game
    when {
        game != null -> Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            GameArt(remember(game) { gameArt(mediaRoot, game) })
        }
        quest?.type == SYSTEM_TIME && quest.system != null -> Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            SystemLogo(quest.system, quest.systemLabel ?: quest.system)
        }
    }
}
