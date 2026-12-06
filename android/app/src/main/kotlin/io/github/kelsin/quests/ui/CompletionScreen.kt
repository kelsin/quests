package io.github.kelsin.quests.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import io.github.kelsin.quests.core.Completion
import io.github.kelsin.quests.core.describeRefs

/** One finished quest, as spruce's confirm_completion; A or B dismisses it (the button is for touch). */
@Composable
fun CompletionScreen(completion: Completion, onDismiss: () -> Unit) {
    val title = remember(completion) { describeRefs(completion.quest, completion.progress).first }
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    Column(
        Modifier.fillMaxSize().gamepad(onA = onDismiss, onB = onDismiss).focusRequester(focus).focusable().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text("questComplete"), style = MaterialTheme.typography.headlineMedium)
        Text(text(title), style = MaterialTheme.typography.titleLarge)
        PadButton(text("done"), onDismiss, badge = stringResource(R.string.button_a), focusable = false)
    }
    LaunchedEffect(completion) { focus.requestFocus() }
}
