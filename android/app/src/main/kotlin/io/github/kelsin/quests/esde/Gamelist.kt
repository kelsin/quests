package io.github.kelsin.quests.esde

import javax.xml.parsers.DocumentBuilderFactory

data class GamelistEntry(
    val path: String,
    val name: String?,
    val hidden: Boolean,
    val noGameCount: Boolean,
    val folderLink: String?,
)

fun parseGamelist(
    xml: String?,
    factory: DocumentBuilderFactory = DocumentBuilderFactory.newInstance(),
): List<GamelistEntry> {
    val root = parseXmlFragment(xml, factory) ?: return emptyList()
    val list = root.children("gameList").firstOrNull() ?: root
    return list.children("game", "folder").mapNotNull { e ->
        val path = e.childText("path")?.removePrefix("./")?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        GamelistEntry(
            path = path,
            name = e.childText("name")?.takeIf { it.isNotEmpty() },
            hidden = e.childText("hidden") == "true",
            noGameCount = e.childText("nogamecount") == "true",
            folderLink = e.childText("folderlink")?.takeIf { it.isNotEmpty() },
        )
    }
}
