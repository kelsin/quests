package io.github.kelsin.quests.app

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import io.github.kelsin.quests.esde.parseSettings
import io.github.kelsin.quests.probe.EsDeScripts
import java.io.File

/** ES-DE's default folder on Android; ES-DE lets the user put it elsewhere on first run. */
const val DEFAULT_ES_DE_DIR = "/storage/emulated/0/ES-DE"

fun readIfFile(file: File): String? = file.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

// Deprecated in the newest SDK, but the replacement is not available on minSdk 30.
@Suppress("DEPRECATION")
fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED
}

/** Before Android 13 notifications need no permission. */
fun hasNotifications(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

fun scriptsInstalled(esDeDir: File): Boolean =
    readIfFile(File(esDeDir, "scripts/game-start/quests.sh")) == EsDeScripts.GAME_START &&
        readIfFile(File(esDeDir, "scripts/startup/quests.sh")) == EsDeScripts.STARTUP

fun readSetupStatus(context: Context, esDeDir: File) = SetupStatus(
    allFiles = hasAllFilesAccess(),
    usageAccess = hasUsageAccess(context),
    notifications = hasNotifications(context),
    scriptsInstalled = scriptsInstalled(esDeDir),
    customScripts = parseSettings(readIfFile(File(esDeDir, "settings/es_settings.xml")), esDeDir.path).customEventScripts,
)
