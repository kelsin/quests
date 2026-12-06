package io.github.kelsin.quests.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kelsin.quests.R
import io.github.kelsin.quests.core.Game
import io.github.kelsin.quests.core.Ref
import java.io.File

/** A suggested game: A opens ES-DE, X asks for another, B goes back to the board. The buttons are for touch. */
@Composable
fun SuggestionScreen(
    game: Game,
    mediaRoot: File,
    notice: Ref?,
    onOpen: () -> Unit,
    onAnother: () -> Unit,
    onBack: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().gamepad(onA = onOpen, onX = onAnother, onB = onBack).focusRequester(focus).focusable()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GameArt(remember(game) { gameArt(mediaRoot, game) }, Modifier.weight(1f).fillMaxWidth())
        Text(game.title, style = MaterialTheme.typography.headlineSmall)
        SystemLogo(game.system, game.systemLabel)
        if (notice != null) Text(text(notice), color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PadButton(text("openEsDe"), onOpen, badge = stringResource(R.string.button_a), focusable = false)
            PadButton(text("another"), onAnother, badge = stringResource(R.string.button_x), focusable = false)
            PadButton(text("back"), onBack, badge = stringResource(R.string.button_b), focusable = false)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
