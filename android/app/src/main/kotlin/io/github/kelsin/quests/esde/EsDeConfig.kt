package io.github.kelsin.quests.esde

data class EsDeConfig(
    val romDirectory: String?,
    val mediaDirectory: String?,
    val customEventScripts: Boolean,
    val theme: String?,
)

fun parseSettings(xml: String?, esDeDir: String): EsDeConfig {
    val root = parseXmlFragment(xml) ?: return EsDeConfig(null, null, false, null)
    fun value(tag: String, name: String): String? =
        root.children(tag).firstOrNull { it.getAttribute("name") == name }
            ?.getAttribute("value")?.takeIf { it.isNotEmpty() }

    fun dir(name: String): String? = value("string", name)?.let {
        val expanded = if (it.startsWith("~/")) "/storage/emulated/0/" + it.removePrefix("~/") else it
        normalizePath(expanded.replace("%ESPATH%", esDeDir))
    }
    return EsDeConfig(
        romDirectory = dir("ROMDirectory"),
        mediaDirectory = dir("MediaDirectory"),
        customEventScripts = value("bool", "CustomEventScripts") == "true",
        theme = value("string", "Theme"),
    )
}
