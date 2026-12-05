package io.github.kelsin.quests.probe

import java.io.File

/** The two ES-DE custom event scripts. They log the argument as received ("$1"), never re-quoted or parsed. */
object EsDeScripts {
    private const val D = "$"

    val GAME_START: String = """
        #!/bin/sh
        # Installed by Quests (io.github.kelsin.quests): logs game starts for quest tracking.
        d="${D}(dirname "${D}0")/../../quests"
        [ -d "${D}d" ] || exit 0
        printf 'game-start\t%s\t%s\n' "${D}(date +%s)" "${D}1" >> "${D}d/activity.tsv"

    """.trimIndent()

    val STARTUP: String = """
        #!/bin/sh
        # Installed by Quests (io.github.kelsin.quests): logs game starts for quest tracking.
        d="${D}(dirname "${D}0")/../../quests"
        [ -d "${D}d" ] || exit 0
        printf 'startup\t%s\n' "${D}(date +%s)" >> "${D}d/activity.tsv"

    """.trimIndent()

    /** Writes only scripts/{game-start,startup}/quests.sh and creates quests/; refuses unless [esDeDir] has settings/es_settings.xml. */
    fun install(esDeDir: File): Result<List<File>> = runCatching {
        if (!File(esDeDir, "settings/es_settings.xml").isFile) error("ES-DE folder not found")
        val written = listOf("game-start" to GAME_START, "startup" to STARTUP).map { (event, text) ->
            val dir = File(esDeDir, "scripts/$event")
            check(dir.isDirectory || dir.mkdirs()) { "Cannot create ${dir.path}" }
            File(dir, "quests.sh").also { it.writeText(text) }
        }
        val quests = File(esDeDir, "quests")
        check(quests.isDirectory || quests.mkdirs()) { "Cannot create ${quests.path}" }
        written
    }
}
