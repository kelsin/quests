package io.github.kelsin.quests.esde

fun parseCustomSystems(xml: String?, romDirectory: String): Map<String, String> {
    val root = parseXmlFragment(xml) ?: return emptyMap()
    val list = root.children("systemList").firstOrNull() ?: root
    val out = LinkedHashMap<String, String>()
    for (s in list.children("system")) {
        val name = s.childText("name")?.takeIf { it.isNotEmpty() } ?: continue
        val path = s.childText("path")?.takeIf { it.isNotEmpty() } ?: continue
        out[name] = normalizePath(path.replace("%ROMPATH%", romDirectory))
    }
    return out
}
