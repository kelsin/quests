package io.github.kelsin.quests.ui

import io.github.kelsin.quests.core.Game
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ArtTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun game(id: String) = Game(id, id.split('/')[1], "t", "s")

    private fun touch(root: File, path: String): File =
        File(root, path).also { it.parentFile.mkdirs(); it.writeText("x") }

    @Test fun prefersMiximage() {
        val root = tmp.root
        touch(root, "gba/covers/Mario.png")
        val mix = touch(root, "gba/miximages/Mario.png")
        assertEquals(mix, gameArt(root, game("Roms/gba/Mario.gba")))
    }

    @Test fun fallsBackToCover() {
        val root = tmp.root
        touch(root, "gba/screenshots/Mario.png")
        val cover = touch(root, "gba/covers/Mario.png")
        assertEquals(cover, gameArt(root, game("Roms/gba/Mario.gba")))
    }

    @Test fun jpgAccepted() {
        val root = tmp.root
        val shot = touch(root, "gba/titlescreens/Mario.jpg")
        assertEquals(shot, gameArt(root, game("Roms/gba/Mario.gba")))
    }

    @Test fun subfolderStemKept() {
        val root = tmp.root
        val cover = touch(root, "ps3/covers/Disc 1/Game.png")
        assertEquals(cover, gameArt(root, game("Roms/ps3/Disc 1/Game.ps3")))
    }

    @Test fun missingArtIsNull() {
        assertNull(gameArt(tmp.root, game("Roms/gba/Mario.gba")))
    }

    @Test fun logoAssetOnlyWhenPresent() {
        assertEquals("logos/gba.svg", logoAsset("gba", setOf("logos/gba.svg")))
        assertNull(logoAsset("psp", setOf("logos/gba.svg")))
    }
}
