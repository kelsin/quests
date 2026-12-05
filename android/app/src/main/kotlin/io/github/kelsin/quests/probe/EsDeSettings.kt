package io.github.kelsin.quests.probe

object EsDeSettings {
    private val enabled = Regex("""<bool\s+name\s*=\s*"CustomEventScripts"\s+value\s*=\s*"true"\s*/>""")

    fun customEventScriptsEnabled(settingsXml: String): Boolean = enabled.containsMatchIn(settingsXml)
}
