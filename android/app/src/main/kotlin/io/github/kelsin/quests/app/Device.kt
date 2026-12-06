package io.github.kelsin.quests.app

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import io.github.kelsin.quests.esde.parseSettings
import io.github.kelsin.quests.probe.EsDeScripts
import java.io.File

/** Only the text field of Diagnostics starts from this when no ES-DE folder is found; everything else uses [findEsDeDir]. */
const val DEFAULT_ES_DE_DIR = "/storage/emulated/0/ES-DE"

/**
 * The first `<root>/ES-DE` that holds settings/es_settings.xml, or null. ES-DE can live on any storage volume, so
 * [roots] is every mounted volume, the primary one first.
 */
fun findEsDeDir(roots: List<File>, isFile: (File) -> Boolean = File::isFile): File? =
    roots.map { File(it, "ES-DE") }.firstOrNull { isFile(File(it, "settings/es_settings.xml")) }

fun findEsDeDir(context: Context): File? {
    val volumes = context.getSystemService(StorageManager::class.java).storageVolumes.mapNotNull { it.directory }
    return findEsDeDir((listOf(File("/storage/emulated/0")) + volumes).distinct())
}

fun readIfFile(file: File): String? = file.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

// Deprecated in the newest SDK, but the replacement is not available on minSdk 30.
@Suppress("DEPRECATION")
fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED
}

/** Notifications can be switched off in settings on any Android version; 13+ also needs the runtime permission. */
fun hasNotifications(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

fun scriptsInstalled(esDeDir: File): Boolean =
    readIfFile(File(esDeDir, "scripts/game-start/quests.sh")) == EsDeScripts.GAME_START &&
        readIfFile(File(esDeDir, "scripts/startup/quests.sh")) == EsDeScripts.STARTUP

fun readSetupStatus(context: Context, esDeDir: File?) = SetupStatus(
    esDeFound = esDeDir != null,
    allFiles = hasAllFilesAccess(),
    usageAccess = hasUsageAccess(context),
    notifications = hasNotifications(context),
    scriptsInstalled = esDeDir != null && scriptsInstalled(esDeDir),
    customScripts = esDeDir != null &&
        parseSettings(readIfFile(File(esDeDir, "settings/es_settings.xml")), esDeDir.path).customEventScripts,
)
