package io.github.kelsin.quests.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EsDeFolderTest {
    private val primary = File("/storage/emulated/0")
    private val card = File("/storage/1234-ABCD")

    private fun has(vararg roots: File): (File) -> Boolean {
        val files = roots.map { File(it, "ES-DE/settings/es_settings.xml") }.toSet()
        return { it in files }
    }

    @Test
    fun primaryWinsWhenBothHaveIt() {
        assertEquals(File(primary, "ES-DE"), findEsDeDir(listOf(primary, card), has(primary, card)))
    }

    @Test
    fun foundOnTheCard() {
        assertEquals(File(card, "ES-DE"), findEsDeDir(listOf(primary, card), has(card)))
    }

    @Test
    fun noneFound() {
        assertNull(findEsDeDir(listOf(primary, card), has()))
        assertNull(findEsDeDir(emptyList(), has(primary)))
    }
}
