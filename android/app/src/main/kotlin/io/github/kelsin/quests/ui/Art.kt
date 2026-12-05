package io.github.kelsin.quests.ui

import io.github.kelsin.quests.core.Game
import java.io.File

private val ART_DIRS = listOf("miximages", "covers", "screenshots", "titlescreens")
private val ART_EXTENSIONS = listOf("png", "jpg")

/**
 * ES-DE's scraped art for [game] under [mediaRoot], best kind first, or null. A directory-as-file game
 * (`Roms/ps3/Game.ps3`) is looked up by its name minus extension, like any file.
 */
fun gameArt(mediaRoot: File, game: Game): File? {
    val rel = game.game.removePrefix("Roms/").substringAfter('/', "")
    val dir = rel.substringBeforeLast('/', "")
    val name = rel.substringAfterLast('/').substringBeforeLast('.')
    val stem = if (dir.isEmpty()) name else "$dir/$name"
    return ART_DIRS.firstNotNullOfOrNull { kind ->
        ART_EXTENSIONS.firstNotNullOfOrNull { ext ->
            File(mediaRoot, "${game.system}/$kind/$stem.$ext").takeIf(File::isFile)
        }
    }
}

/** The bundled logo's asset path for [system] (its Roms folder name), if there is one in [assets]. */
fun logoAsset(system: String, assets: Set<String>): String? =
    "logos/$system.svg".takeIf { it in assets }
