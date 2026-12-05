package io.github.kelsin.quests.ui

import android.content.Context
import io.github.kelsin.quests.core.Ref

/** Always formats through getString, even with no args, so the generated `%%` renders as `%`. */
fun Context.text(ref: Ref): String {
    val args = QuestStrings.ARGS[ref.key].orEmpty().map { ref.args.getValue(it).toString() }
    return getString(QuestStrings.resId(ref.key), *args.toTypedArray())
}
