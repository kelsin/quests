package io.github.kelsin.quests

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeTest {
    @Test
    fun casesDirExists() {
        val cases = File(System.getProperty("rules.cases"))
        assertTrue("$cases is not a directory", cases.isDirectory)
    }
}
