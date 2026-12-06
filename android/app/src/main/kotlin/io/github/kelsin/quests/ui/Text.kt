package io.github.kelsin.quests.ui

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.kelsin.quests.core.Ref

/** Always formats through getString, even with no args, so the generated `%%` renders as `%`. */
fun Context.text(ref: Ref): String = resources.text(ref)

fun Resources.text(ref: Ref): String {
    val args = QuestStrings.ARGS[ref.key].orEmpty().map { ref.args.getValue(it).toString() }
    return getString(QuestStrings.resId(ref.key), *args.toTypedArray())
}

@Composable
fun text(ref: Ref): String = LocalResources.current.text(ref)

/** [text] for a key without placeholders. */
@Composable
fun text(key: String): String = text(Ref(key, emptyMap()))
