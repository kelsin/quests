package io.github.kelsin.quests.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.kelsin.quests.app.BoardState
import io.github.kelsin.quests.app.DEFAULT_ES_DE_DIR
import io.github.kelsin.quests.app.EmptyPlayLog
import io.github.kelsin.quests.app.EsDeLauncher
import io.github.kelsin.quests.app.Pick
import io.github.kelsin.quests.app.QuestsController
import io.github.kelsin.quests.app.pick
import io.github.kelsin.quests.app.readIfFile
import io.github.kelsin.quests.app.readSetupStatus
import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Ref
import io.github.kelsin.quests.esde.Catalog
import io.github.kelsin.quests.esde.parseSettings
import io.github.kelsin.quests.esde.parseSystemTable
import io.github.kelsin.quests.probe.ProbeScreen
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Setup : Screen
    data object Diagnostics : Screen
    data object Loading : Screen
    data class Completion(val index: Int) : Screen
    data class Board(val index: Int) : Screen
    data class Suggestion(val index: Int, val game: Game, val exclude: Set<String>) : Screen
}

private class Loaded(val controller: QuestsController, val board: BoardState, val mediaRoot: File, val libraryEmpty: Boolean)

/** Blocking file IO: run on Dispatchers.IO. */
private suspend fun load(context: Context, esDeDir: File): Loaded {
    val config = parseSettings(readIfFile(File(esDeDir, "settings/es_settings.xml")), esDeDir.path)
    val systems = parseSystemTable(context.assets.open("esde-systems.json").bufferedReader().use { it.readText() })
    val catalog = Catalog(esDeDir, config, systems)
    val controller = QuestsController(
        File(context.filesDir, "quests.json"),
        File(context.filesDir, "history.jsonl"),
        catalog,
        EmptyPlayLog,
        Random.Default,
    ) { System.currentTimeMillis() / 1000 }
    val board = controller.open()
    val libraryEmpty = catalog.games().isEmpty() && config.romDirectory?.let { File(it).list() == null } == true
    return Loaded(controller, board, catalog.mediaRoot(), libraryEmpty)
}

/**
 * The app's flow, as spruce's app.py: Setup (when something is missing) → completions → board → suggestion →
 * ES-DE. Opening ES-DE closes Quests, so the next open evaluates the play that happened meanwhile.
 */
@Composable
fun QuestsApp(refresh: Int, onExit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val esDeDir = remember { File(DEFAULT_ES_DE_DIR) }
    var screen by remember {
        mutableStateOf(if (readSetupStatus(context, esDeDir).ready) Screen.Loading else Screen.Setup)
    }
    var loaded by remember { mutableStateOf<Loaded?>(null) }
    var notice by remember { mutableStateOf<Ref?>(null) }

    fun launch(controller: QuestsController) {
        scope.launch {
            withContext(Dispatchers.IO) { controller.beforeLaunch() }
            if (EsDeLauncher.open(context)) onExit() else notice = Ref("esDeMissing", emptyMap())
        }
    }

    fun suggest(data: Loaded, index: Int, exclude: Set<String>, askedOther: Boolean) {
        notice = null
        val suggestion = data.controller.suggestion(data.board.rows[index].slot, exclude)
        when (val p = pick(suggestion, askedOther)) {
            Pick.None -> screen = Screen.Board(index)
            is Pick.Launch -> launch(data.controller)
            is Pick.Show -> screen = Screen.Suggestion(index, p.game, exclude)
        }
    }

    when (val s = screen) {
        Screen.Setup -> SetupScreen(
            esDeDir,
            refresh,
            onDone = { screen = Screen.Loading },
            onDiagnostics = { screen = Screen.Diagnostics },
        )
        Screen.Diagnostics -> {
            BackHandler { screen = Screen.Setup }
            ProbeScreen(refresh)
        }
        Screen.Loading -> LaunchedEffect(Unit) {
            val data = withContext(Dispatchers.IO) { load(context, esDeDir) }
            loaded = data
            screen = if (data.board.completions.isEmpty()) Screen.Board(0) else Screen.Completion(0)
        }
        is Screen.Completion -> {
            val completions = loaded!!.board.completions
            CompletionScreen(completions[s.index]) {
                screen = if (s.index + 1 < completions.size) Screen.Completion(s.index + 1) else Screen.Board(0)
            }
        }
        is Screen.Board -> {
            val data = loaded!!
            BoardScreen(
                data.board.rows,
                data.mediaRoot,
                data.libraryEmpty,
                notice,
                s.index,
                onSelect = { suggest(data, it, emptySet(), askedOther = false) },
                onExit = onExit,
            )
        }
        is Screen.Suggestion -> {
            val data = loaded!!
            SuggestionScreen(
                s.game,
                data.mediaRoot,
                notice,
                onOpen = { launch(data.controller) },
                onAnother = { suggest(data, s.index, s.exclude + s.game.game, askedOther = true) },
                onBack = { notice = null; screen = Screen.Board(s.index) },
            )
        }
    }
}
