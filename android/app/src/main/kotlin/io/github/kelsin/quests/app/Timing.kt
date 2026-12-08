package io.github.kelsin.quests.app

import android.util.Log

/** Logs `<label> <ms>ms` under the tag "Quests" (logcat). Unit tests have no android.util.Log; the log is skipped there. */
inline fun <T> timed(label: String, block: () -> T): T {
    val start = System.nanoTime()
    try {
        return block()
    } finally {
        val ms = (System.nanoTime() - start) / 1_000_000
        try { Log.i("Quests", "time $label ${ms}ms") } catch (e: RuntimeException) { /* not on a device */ }
    }
}
