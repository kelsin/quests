package io.github.kelsin.quests.esde

private val ALIASES = listOf("/storage/self/primary", "/sdcard")
private const val PRIMARY = "/storage/emulated/0"

fun normalizePath(path: String): String {
    var p = path.replace(Regex("/{2,}"), "/")
    for (alias in ALIASES) {
        if (p == alias || p.startsWith("$alias/")) {
            p = PRIMARY + p.removePrefix(alias)
            break
        }
    }
    return if (p.length > 1) p.trimEnd('/').ifEmpty { "/" } else p
}
