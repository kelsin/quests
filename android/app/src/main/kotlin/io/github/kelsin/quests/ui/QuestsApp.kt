package io.github.kelsin.quests.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.kelsin.quests.app.QuestsViewModel
import io.github.kelsin.quests.app.Screen
import io.github.kelsin.quests.probe.ProbeScreen

/**
 * The app's flow, as spruce's app.py: Setup (when something is missing) → completions → board → suggestion →
 * ES-DE; History opens from the board. All state lives in [vm]; Diagnostics opens from Setup or the board and B returns there.
 */
@Composable
fun QuestsApp(vm: QuestsViewModel, refresh: Int, onExit: () -> Unit) {
    if (vm.exited) {
        LaunchedEffect(Unit) { onExit() }
        return
    }
    when (val s = vm.screen) {
        Screen.Setup -> SetupScreen(refresh, onDone = vm::setupDone, onDiagnostics = vm::openDiagnostics)
        is Screen.Diagnostics -> {
            BackHandler(onBack = vm::closeDiagnostics)
            ProbeScreen(refresh)
        }
        Screen.Loading -> LoadingScreen()
        is Screen.Completion -> {
            val completions = vm.loaded?.board?.completions.orEmpty()
            if (s.index < completions.size) CompletionScreen(completions[s.index], vm::dismissCompletion)
        }
        is Screen.Board -> vm.loaded?.let { data ->
            BoardScreen(
                data.board.rows,
                data.mediaRoot,
                data.libraryEmpty,
                vm.notice,
                s.index,
                onSelect = vm::select,
                onDiagnostics = vm::openDiagnostics,
                onHistory = vm::openHistory,
                onExit = onExit,
            )
        }
        is Screen.History -> HistoryScreen(vm.history, onBack = vm::closeHistory)
        is Screen.Suggestion -> vm.loaded?.let { data ->
            SuggestionScreen(
                s.game,
                data.mediaRoot,
                vm.notice,
                onOpen = vm::launch,
                onAnother = vm::showAnother,
                onBack = vm::backToBoard,
            )
        }
    }
}
