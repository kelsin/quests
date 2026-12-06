package io.github.kelsin.quests.esde

import io.github.kelsin.quests.core.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CatalogTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val table = mapOf(
        "gba" to SystemInfo("gba", "gba", "Game Boy Advance", setOf(".gba", ".zip")),
        "psx" to SystemInfo("psx", "psx", "Sony PlayStation", setOf(".cue", ".chd", ".m3u")),
        "psp" to SystemInfo("psp", "psp", "Sony PSP", setOf(".iso", ".cso")),
        "androidapps" to SystemInfo("androidapps", "androidapps", "Android", setOf(".app")),
    )

    private fun roms() = File(tmp.root, "ROMs").also { it.mkdirs() }
    private fun esde() = File(tmp.root, "ES-DE").also { it.mkdirs() }
    private fun file(rel: String, text: String = "") =
        File(tmp.root, rel).also { it.parentFile!!.mkdirs(); it.writeText(text) }

    private fun catalog(romDir: String? = roms().path, systems: Map<String, SystemInfo> = table) =
        Catalog(esde(), EsDeConfig(romDir, null, false, null), systems)

    private fun ids(c: Catalog) = c.games().map { it.game }

    private fun gamelist(system: String, body: String) =
        file("ES-DE/gamelists/$system/gamelist.xml", "<gameList>$body</gameList>")

    @Test
    fun filesByExtension() {
        file("ROMs/gba/Mario (USA).GBA")
        file("ROMs/gba/readme.txt")
        file("ROMs/gba/Game (USA).v1.1.zip")
        assertEquals(
            listOf(
                Game("Roms/gba/Game (USA).v1.1.zip", "gba", "Game (USA).v1.1", "Game Boy Advance"),
                Game("Roms/gba/Mario (USA).GBA", "gba", "Mario (USA)", "Game Boy Advance"),
            ),
            catalog().games(),
        )
    }

    @Test
    fun directoryAsFileIsOneGame() {
        file("ROMs/psp/Game.iso/EBOOT.BIN")
        file("ROMs/psp/Other/Inner.cso")
        assertEquals(listOf("Roms/psp/Game.iso", "Roms/psp/Other/Inner.cso"), ids(catalog()))
    }

    @Test
    fun nestedFoldersRecursed() {
        file("ROMs/gba/a/b/Deep.gba")
        assertEquals(listOf("Roms/gba/a/b/Deep.gba"), ids(catalog()))
    }

    @Test
    fun m3uHidesDiscs() {
        file("ROMs/psx/Multi/Multi.m3u", "# comment\nDisc1.cue\n\n  Disc2.cue \n")
        file("ROMs/psx/Multi/Disc1.cue")
        file("ROMs/psx/Multi/Disc2.cue")
        file("ROMs/psx/Multi/Extra.cue")
        assertEquals(listOf("Roms/psx/Multi/Extra.cue", "Roms/psx/Multi/Multi.m3u"), ids(catalog()))
    }

    @Test
    fun m3uHidesDiscsInSubfolder() {
        file("ROMs/psx/Multi.m3u", "discs/Disc1.cue\n./discs/Disc2.cue\n")
        file("ROMs/psx/discs/Disc1.cue")
        file("ROMs/psx/discs/Disc2.cue")
        file("ROMs/psx/discs/Other.cue")
        assertEquals(listOf("Roms/psx/Multi.m3u", "Roms/psx/discs/Other.cue"), ids(catalog()))
    }

    @Test
    fun dotFilesAreSkipped() {
        file("ROMs/gba/Game.gba")
        file("ROMs/gba/._Game.gba")
        file("ROMs/gba/.hidden/Inner.gba")
        assertEquals(listOf("Roms/gba/Game.gba"), ids(catalog()))
    }

    @Test
    fun hiddenAndNoGameCountSkipped() {
        file("ROMs/gba/a.gba"); file("ROMs/gba/b.gba"); file("ROMs/gba/sub/c.gba"); file("ROMs/gba/d.gba")
        gamelist(
            "gba",
            "<game><path>./a.gba</path><hidden>true</hidden></game>" +
                "<game><path>./sub/c.gba</path><nogamecount>true</nogamecount></game>" +
                "<game><path>./d.gba</path><hidden>false</hidden></game>",
        )
        assertEquals(listOf("Roms/gba/b.gba", "Roms/gba/d.gba"), ids(catalog()))
    }

    @Test
    fun titlesFromGamelist() {
        file("ROMs/gba/a.gba"); file("ROMs/gba/b.gba")
        gamelist("gba", "<game><path>./a.gba</path><name>Fancy A</name></game>")
        assertEquals(listOf("Fancy A", "b"), catalog().games().map { it.title })
    }

    @Test
    fun folderLinkIsOneGame() {
        file("ROMs/gba/Linked/inner.gba")
        file("ROMs/gba/Plain/inner.gba")
        gamelist(
            "gba",
            "<folder><path>./Linked</path><name>Nice Title</name><folderlink>inner.gba</folderlink></folder>" +
                "<folder><path>./Plain</path><name>Ignored</name></folder>",
        )
        assertEquals(
            listOf(Game("Roms/gba/Linked", "gba", "Nice Title", "Game Boy Advance"), Game("Roms/gba/Plain/inner.gba", "gba", "inner", "Game Boy Advance")),
            catalog().games(),
        )
    }

    @Test
    fun androidappsSkipped() {
        file("ROMs/androidapps/x.app")
        assertTrue(catalog().games().isEmpty())
    }

    @Test
    fun customSystemFolderUsed() {
        file("other/Custom.gba")
        file("ES-DE/custom_systems/es_systems.xml",
            "<systemList><system><name>gba</name><path>${tmp.root}/other</path></system>" +
                "<system><name>unknown</name><path>${tmp.root}/other</path></system></systemList>")
        assertEquals(listOf(Game("Roms/gba/Custom.gba", "gba", "Custom", "Game Boy Advance")), catalog().games())
    }

    @Test
    fun oddFileNamesKeepIds() {
        file("ROMs/gba/Sonic [!] 'x' & é.gba")
        assertEquals(listOf("Roms/gba/Sonic [!] 'x' & é.gba"), ids(catalog()))
    }

    @Test
    fun unreadableRomDirectoryIsEmpty() {
        assertTrue(catalog(romDir = null).games().isEmpty())
        assertTrue(catalog(romDir = File(tmp.root, "missing").path).games().isEmpty())
        assertTrue(catalog(romDir = file("afile").path).games().isEmpty())
    }

    @Test
    fun systemsFilterOnlyNamedFolders() {
        file("ROMs/gba/a.gba"); file("ROMs/psx/b.cue")
        assertEquals(listOf("Roms/psx/b.cue"), catalog().systems(setOf("psx", "nope")).map { it.game })
    }

    @Test
    fun mediaRootAndRecents() {
        assertEquals(File(esde(), "downloaded_media"), catalog().mediaRoot())
        val c = Catalog(esde(), EsDeConfig(null, "/m", false, null), table)
        assertEquals(File("/m"), c.mediaRoot())
        assertTrue(c.recents().isEmpty())
    }
}
