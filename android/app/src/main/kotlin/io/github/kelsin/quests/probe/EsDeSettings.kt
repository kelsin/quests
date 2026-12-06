package io.github.kelsin.quests.probe

import io.github.kelsin.quests.esde.parseSettings

object EsDeSettings {
    fun customEventScriptsEnabled(settingsXml: String): Boolean = parseSettings(settingsXml, "").customEventScripts
}
