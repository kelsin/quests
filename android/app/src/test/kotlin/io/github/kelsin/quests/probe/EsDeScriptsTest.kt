package io.github.kelsin.quests.probe

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class EsDeScriptsTest {
    private fun tempDir(): File = Files.createTempDirectory("esde").toFile().apply { deleteOnExit() }

    @Test
    fun scriptsLogFirstArgumentQuoted() {
        assertTrue(EsDeScripts.GAME_START.contains("\"\$1\""))
        assertTrue(EsDeScripts.GAME_START.contains("[ -d \"\$d\" ] || exit 0"))
        assertFalse(EsDeScripts.STARTUP.contains("\$1"))
        assertTrue(EsDeScripts.STARTUP.contains("startup"))
    }

    @Test
    fun gameStartLogsArgumentUnaltered() {
        assumeTrue(File("/bin/sh").canExecute())
        val root = tempDir()
        val dir = File(root, "scripts/game-start").apply { mkdirs() }
        File(root, "quests").mkdirs()
        val script = File(dir, "quests.sh").apply { writeText(EsDeScripts.GAME_START) }
        val rom = "/roms/snes/Test Game (USA) & Friends' Edition.sfc"
        val p = ProcessBuilder("/bin/sh", script.path, rom).redirectErrorStream(true).start()
        assertEquals(0, p.waitFor())
        val fields = File(root, "quests/activity.tsv").readText().trimEnd('\n').split('\t')
        assertEquals(3, fields.size)
        assertEquals("game-start", fields[0])
        assertEquals(rom, fields[2])
    }

    private fun esDeDir(): File = tempDir().also {
        File(it, "settings").mkdirs()
        File(it, "settings/es_settings.xml").writeText("<bool />\n")
    }

    @Test
    fun installRefusesFolderWithoutEsSettings() {
        val root = tempDir()
        val result = EsDeScripts.install(root)
        assertEquals("ES-DE folder not found", result.exceptionOrNull()?.message)
        assertEquals(emptySet<String>(), root.list()!!.toSet())
    }

    @Test
    fun installRefusesMissingEsDeDir() {
        val missing = File(tempDir(), "ES-DE-typo")
        val result = EsDeScripts.install(missing)
        assertTrue(result.isFailure)
        assertEquals("ES-DE folder not found", result.exceptionOrNull()?.message)
        assertFalse(missing.exists())
    }

    @Test
    fun installTouchesOnlyOwnScripts() {
        val root = esDeDir()
        val other = File(root, "scripts/game-start/other.sh").apply {
            parentFile.mkdirs()
            writeText("echo mine\n")
        }
        val otherStartup = File(root, "scripts/startup/mine.sh").apply {
            parentFile.mkdirs()
            writeText("echo startup\n")
        }
        repeat(2) {
            val files = EsDeScripts.install(root).getOrThrow()
            assertEquals(2, files.size)
        }
        assertEquals("echo mine\n", other.readText())
        assertEquals("echo startup\n", otherStartup.readText())
        assertEquals(EsDeScripts.GAME_START, File(root, "scripts/game-start/quests.sh").readText())
        assertEquals(EsDeScripts.STARTUP, File(root, "scripts/startup/quests.sh").readText())
        assertTrue(File(root, "quests").isDirectory)
        assertEquals(
            setOf("settings", "scripts", "quests"),
            root.list()!!.toSet(),
        )
        assertEquals(setOf("other.sh", "quests.sh"), File(root, "scripts/game-start").list()!!.toSet())
    }
}
