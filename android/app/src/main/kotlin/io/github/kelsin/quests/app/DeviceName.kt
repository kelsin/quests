package io.github.kelsin.quests.app

/** Lowercase, each run of non `[a-z0-9]` becomes one `-`, trimmed of `-`, at most 63 chars; null when empty. */
fun sanitizeHostname(raw: String): String? =
    raw.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(63).trim('-').ifEmpty { null }

/** The Android "device name" setting when it sanitizes to something, else the model. */
fun deviceName(globalDeviceName: String?, model: String): String =
    globalDeviceName?.let(::sanitizeHostname) ?: sanitizeHostname(model) ?: "android"
