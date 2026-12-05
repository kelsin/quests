package io.github.kelsin.quests.esde

import org.json.JSONObject

data class SystemInfo(
    val folder: String,
    val name: String,
    val fullname: String,
    val extensions: Set<String>,
)

fun parseSystemTable(json: String): Map<String, SystemInfo> {
    val systems = JSONObject(json).getJSONObject("systems")
    val out = LinkedHashMap<String, SystemInfo>()
    for (folder in systems.keys()) {
        val s = systems.getJSONObject(folder)
        val exts = s.getJSONArray("extensions")
        out[folder] = SystemInfo(
            folder = folder,
            name = s.getString("name"),
            fullname = s.getString("fullname"),
            extensions = (0 until exts.length()).map { exts.getString(it) }.toSet(),
        )
    }
    return out
}
