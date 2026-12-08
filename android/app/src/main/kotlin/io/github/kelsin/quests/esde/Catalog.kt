package io.github.kelsin.quests.esde

import io.github.kelsin.quests.app.timed
import io.github.kelsin.quests.core.Game
import java.io.File

private const val ANDROID_APPS = "androidapps"

class Catalog(
    val esDeDir: File,
    val config: EsDeConfig,
    val systems: Map<String, SystemInfo>,
) {
    private val cached: List<Game> by lazy { scan(systems.keys) }

    fun games(): List<Game> = cached

    fun systems(names: Set<String>): List<Game> = scan(systems.keys.filter { it in names })

    fun recents(): Set<String> = emptySet()

    fun mediaRoot(): File = config.mediaDirectory?.let(::File) ?: File(esDeDir, "downloaded_media")

    private fun scan(folders: Collection<String>): List<Game> {
        val romDir = config.romDirectory ?: return emptyList()
        val custom = readText(File(esDeDir, "custom_systems/es_systems.xml"))
            ?.let { parseCustomSystems(it, romDir) } ?: emptyMap()
        val out = ArrayList<Game>()
        for (folder in folders) {
            if (folder == ANDROID_APPS) continue
            val info = systems[folder] ?: continue
            val root = custom[info.name]?.let(::File) ?: File(romDir, folder)
            if (!root.isDirectory) continue
            val entries = parseGamelist(readText(File(esDeDir, "gamelists/${info.name}/gamelist.xml")))
            timed("scan ${info.name}") { Scan(info, entries.associateBy { it.path }, out).walk(root, "", emptySet()) }
        }
        return out.sorted()
    }

    private class Scan(
        val info: SystemInfo,
        val entries: Map<String, GamelistEntry>,
        val out: MutableList<Game>,
    ) {
        /** [inherited] holds the paths (relative to the system folder) that an .m3u further up lists. */
        fun walk(dir: File, rel: String, inherited: Set<String>) {
            // Skip dot-files such as macOS's ._Game.gba resource forks on exFAT cards.
            val children = (try { dir.listFiles() } catch (e: SecurityException) { null } ?: return)
                .filter { !it.name.startsWith(".") }
            val hidden = HashSet(inherited)
            for (f in children) {
                if (f.isFile && f.name.lowercase().endsWith(".m3u")) {
                    for (line in readText(f)?.lines().orEmpty()) {
                        val t = line.trim()
                        if (t.isNotEmpty() && !t.startsWith("#")) hidden += rel + t.removePrefix("./")
                    }
                }
            }
            for (f in children) {
                val path = rel + f.name
                if (path in hidden) continue
                if (f.isDirectory) {
                    val entry = entries[path]
                    when {
                        entry?.folderLink != null -> add(path, entry.name ?: f.name)
                        hasExtension(f.name) -> add(path, entry?.name ?: stripExtension(f.name))
                        else -> if (entry?.hidden != true && entry?.noGameCount != true) walk(f, "$path/", hidden)
                    }
                } else if (f.isFile && hasExtension(f.name)) {
                    add(path, entries[path]?.name ?: stripExtension(f.name))
                }
            }
        }

        private fun hasExtension(name: String): Boolean {
            val lower = name.lowercase()
            return info.extensions.any { lower.endsWith(it) }
        }

        private fun stripExtension(name: String): String {
            val dot = name.lastIndexOf('.')
            return if (dot > 0) name.substring(0, dot) else name
        }

        private fun add(path: String, title: String) {
            val e = entries[path]
            if (e != null && (e.hidden || e.noGameCount)) return
            out += Game("Roms/${info.folder}/$path", info.folder, title, info.fullname)
        }
    }
}

private fun readText(f: File): String? = try { f.readText() } catch (e: java.io.IOException) { null } catch (e: SecurityException) { null }
