package io.github.kelsin.quests.probe

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EsDeSettingsTest {
    @Test
    fun enabled() {
        assertTrue(EsDeSettings.customEventScriptsEnabled("""<bool name="CustomEventScripts" value="true" />"""))
    }

    @Test
    fun disabled() {
        assertFalse(EsDeSettings.customEventScriptsEnabled("""<bool name="CustomEventScripts" value="false" />"""))
    }

    @Test
    fun missing() {
        assertFalse(EsDeSettings.customEventScriptsEnabled("""<bool name="Other" value="true" />"""))
        assertFalse(EsDeSettings.customEventScriptsEnabled(""))
    }

    @Test
    fun extraSpaces() {
        assertTrue(EsDeSettings.customEventScriptsEnabled("""<bool   name = "CustomEventScripts"   value = "true"/>"""))
    }
}
