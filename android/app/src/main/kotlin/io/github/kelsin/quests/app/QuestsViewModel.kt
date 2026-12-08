package io.github.kelsin.quests.app

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kelsin.quests.core.HistoryEntry
import io.github.kelsin.quests.core.Ref
import io.github.kelsin.quests.core.loadCard
import io.github.kelsin.quests.esde.Catalog
import io.github.kelsin.quests.esde.parseSettings
import io.github.kelsin.quests.esde.parseSystemTable
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Loaded(val controller: QuestsController, val board: BoardState, val mediaRoot: File, val libraryEmpty: Boolean)

/** Where adb can pull the history from on release builds; null when external storage is unavailable. */
private fun externalHistory(context: Context): File? = try {
    context.getExternalFilesDir(null)?.let { File(it, "history.jsonl") }
} catch (e: SecurityException) {
    null
}

/** Blocking file IO: run on Dispatchers.IO. */
private suspend fun loadLibrary(context: Context, esDeDir: File): Loaded {
    val config = timed("settings") { parseSettings(readIfFile(File(esDeDir, "settings/es_settings.xml")), esDeDir.path) }
    val systems = timed("system table") {
        parseSystemTable(context.assets.open("esde-systems.json").bufferedReader().use { it.readText() })
    }
    val catalog = Catalog(esDeDir, config, systems)
    val controller = QuestsController(
        File(context.filesDir, "quests.json"),
        File(context.filesDir, "history.jsonl"),
        loadCard(File(context.filesDir, "card.json")),
        deviceName(Settings.Global.getString(context.contentResolver, "device_name"), Build.MODEL),
        catalog,
        EmptyPlayLog,
        Random.Default,
        { System.currentTimeMillis() / 1000 },
        externalHistory(context),
    )
    val board = timed("open") { controller.open() }
    return Loaded(controller, board, catalog.mediaRoot(), catalog.games().isEmpty())
}

/**
 * The app's flow and its one [QuestsController], kept across activity recreation (rotation, moving between screens,
 * controller hot-plug) so `open()` runs once and unseen completions, the excluded games and the current suggestion
 * survive. Screens read the state and call the event functions.
 */
class QuestsViewModel(application: Application) : AndroidViewModel(application) {
    private var esDeDir: File? = findEsDeDir(application)

    var screen: Screen by mutableStateOf(
        if (readSetupStatus(application, esDeDir).ready) Screen.Loading else Screen.Setup,
    )
        private set
    var loaded: Loaded? by mutableStateOf(null)
        private set
    var notice: Ref? by mutableStateOf(null)
        private set

    /** The completed quests shown by History; null until read (and while the screen is closed). */
    var history: List<HistoryEntry>? by mutableStateOf(null)
        private set

    /** True once ES-DE is open: Quests closes, so its next open evaluates the play that happened meanwhile. */
    var exited by mutableStateOf(false)
        private set

    private var loading: Job? = null
    private var loadingHistory: Job? = null
    private var launching = false

    init {
        if (screen == Screen.Loading) load()
    }

    private fun load() {
        val dir = esDeDir ?: return
        if (loading != null) return
        loading = viewModelScope.launch {
            val data = timed("load") { withContext(Dispatchers.IO) { loadLibrary(getApplication(), dir) } }
            loaded = data
            screen = afterLoad(data.board.completions.size)
        }
    }

    fun setupDone() {
        esDeDir = findEsDeDir(getApplication<Application>())
        screen = Screen.Loading
        load()
    }

    fun openDiagnostics() {
        if (screen !is Screen.Diagnostics) screen = Screen.Diagnostics(screen)
    }

    fun closeDiagnostics() {
        (screen as? Screen.Diagnostics)?.let { screen = it.back }
    }

    fun openHistory() {
        val data = loaded ?: return
        screen = openHistory(screen) ?: return
        loadingHistory = viewModelScope.launch { history = withContext(Dispatchers.IO) { data.controller.history() } }
    }

    fun closeHistory() {
        (screen as? Screen.History)?.let {
            screen = closeHistory(it)
            loadingHistory?.cancel()
            loadingHistory = null
            history = null
        }
    }

    fun dismissCompletion() {
        val s = screen as? Screen.Completion ?: return
        screen = afterCompletion(s.index, loaded?.board?.completions?.size ?: 0)
    }

    fun select(index: Int) = pick(index, emptySet())

    fun showAnother() {
        val s = screen as? Screen.Suggestion ?: return
        pick(s.index, another(s))
    }

    fun backToBoard() {
        val s = screen as? Screen.Suggestion ?: return
        notice = null
        screen = Screen.Board(s.index)
    }

    private fun pick(index: Int, exclude: Set<String>) {
        val data = loaded ?: return
        notice = null
        when (val step = choose(index, exclude, data.controller.suggestion(data.board.rows[index].slot, exclude))) {
            is Step.Go -> screen = step.screen
            Step.Launch -> launch()
        }
    }

    fun launch() {
        val data = loaded ?: return
        if (launching) return
        launching = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) { data.controller.beforeLaunch() }
            launching = false
            if (EsDeLauncher.open(getApplication())) exited = true else notice = Ref("esDeMissing", emptyMap())
        }
    }
}
