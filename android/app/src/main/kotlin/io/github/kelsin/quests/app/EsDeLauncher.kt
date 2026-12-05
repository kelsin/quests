package io.github.kelsin.quests.app

import android.content.Context

object EsDeLauncher {
    const val PACKAGE = "org.es_de.frontend"

    fun isInstalled(context: Context): Boolean = context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    /** Opens ES-DE's launcher activity; false when ES-DE is not installed or won't start. */
    fun open(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
