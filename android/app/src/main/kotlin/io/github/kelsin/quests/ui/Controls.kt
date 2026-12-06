package io.github.kelsin.quests.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Controller buttons: A (or D-pad centre / Enter), X, Y, B and Select, each run on key up. Both the down and the up
 * of a handled key are consumed, so Android sends no fallback key (it maps B to Back and A, X and Y to D-pad centre
 * or Back). A screen that wants a button to do nothing passes `{}`.
 * Back itself goes through BackHandler.
 */
fun Modifier.gamepad(
    onA: (() -> Unit)? = null,
    onX: (() -> Unit)? = null,
    onY: (() -> Unit)? = null,
    onB: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
): Modifier =
    onPreviewKeyEvent { event ->
        val action = when (event.nativeKeyEvent.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> onA
            KeyEvent.KEYCODE_BUTTON_X -> onX
            KeyEvent.KEYCODE_BUTTON_Y -> onY
            KeyEvent.KEYCODE_BUTTON_B -> onB
            KeyEvent.KEYCODE_BUTTON_SELECT -> onSelect
            else -> null
        } ?: return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyUp) action()
        true
    }

/**
 * A pressable row. Unlike `clickable`, it can take focus in touch mode too, so each screen can put the D-pad focus
 * on it at once. A (when focused) or a tap runs [onClick]. With [focusable] false it is for touch only, on screens
 * whose controller buttons act on the whole screen.
 */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusable: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .gamepad(onA = { click() })
            .focusable(enabled && focusable)
            .pointerInput(enabled) { if (enabled) detectTapGestures { click() } }
            .background(if (focused) colors.secondaryContainer else Color.Transparent, shape)
            .border(2.dp, if (focused) colors.primary else Color.Transparent, shape)
            .padding(12.dp)
            .alpha(if (enabled) 1f else 0.38f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** A button labelled with its controller button ([badge], e.g. "A") when it has one. */
@Composable
fun PadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    enabled: Boolean = true,
    focusable: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Pressable(onClick, modifier.border(1.dp, colors.outline, MaterialTheme.shapes.medium), enabled, focusable) {
        if (badge != null) {
            Text(
                badge,
                Modifier.background(colors.primary, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                color = colors.onPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(label)
    }
}
