package io.github.kelsin.quests.probe

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kelsin.quests.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val ES_DE_PACKAGE = "org.es_de.frontend"
private const val DEFAULT_ES_DE_DIR = "/storage/emulated/0/ES-DE"
private const val PREFS = "probe"
private const val PREF_MARKERS = "markers"
private const val USAGE_WINDOW_MS = 24L * 60 * 60 * 1000

private val scenarioTexts = listOf(
    R.string.probe_scenario_1,
    R.string.probe_scenario_2,
    R.string.probe_scenario_3,
    R.string.probe_scenario_4,
    R.string.probe_scenario_5,
    R.string.probe_scenario_6,
    R.string.probe_scenario_7,
)

// Deprecated in the newest SDK, but the replacement is not available on minSdk 30.
@Suppress("DEPRECATION")
private fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED
}

private fun loadMarkers(context: Context): List<Marker> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PREF_MARKERS, null) ?: return emptyList()
    val arr = JSONArray(raw)
    return List(arr.length()) { Marker(arr.getJSONObject(it).getLong("ts"), arr.getJSONObject(it).getString("label")) }
}

// No core-ktx dependency just for SharedPreferences.edit {}.
@SuppressLint("UseKtx")
private fun saveMarkers(context: Context, markers: List<Marker>) {
    val arr = JSONArray(markers.map { JSONObject().put("ts", it.ts).put("label", it.label) })
    val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
    editor.putString(PREF_MARKERS, arr.toString())
    editor.apply()
}

private fun readIfFile(file: File): String? = file.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

private data class Status(
    val allFiles: Boolean,
    val usageAccess: Boolean,
    val esDeInstalled: Boolean,
    val scriptsInstalled: Boolean,
    val customScripts: Boolean?,
)

private fun readStatus(context: Context, dir: File) = Status(
    allFiles = Environment.isExternalStorageManager(),
    usageAccess = hasUsageAccess(context),
    esDeInstalled = context.packageManager.getLaunchIntentForPackage(ES_DE_PACKAGE) != null,
    scriptsInstalled = readIfFile(File(dir, "scripts/game-start/quests.sh")) == EsDeScripts.GAME_START &&
        readIfFile(File(dir, "scripts/startup/quests.sh")) == EsDeScripts.STARTUP,
    customScripts = readIfFile(File(dir, "settings/es_settings.xml"))?.let(EsDeSettings::customEventScriptsEnabled),
)

@Composable
fun ProbeScreen(refresh: Int) {
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var esDeDir by rememberSaveable { mutableStateOf(DEFAULT_ES_DE_DIR) }
    var message by rememberSaveable { mutableStateOf("") }
    var markerCount by rememberSaveable { mutableIntStateOf(loadMarkers(context).size) }

    // Re-read when the activity resumes (refresh), the folder changes, or an action posts a message.
    val status = remember(refresh, esDeDir, message) { readStatus(context, File(esDeDir)) }
    val (allFiles, usageAccess, esDeInstalled, scriptsInstalled, customScripts) = status

    @Composable fun yesNo(value: Boolean?) = stringResource(
        when (value) {
            true -> R.string.probe_yes
            false -> R.string.probe_no
            null -> R.string.probe_unknown
        },
    )

    fun openSettings(action: String) {
        val intent = Intent(action, Uri.fromParts("package", context.packageName, null))
        runCatching { context.startActivity(intent) }.onFailure {
            message = res.getString(R.string.probe_open_failed, it.message ?: it.javaClass.simpleName)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.probe_title), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = esDeDir,
            onValueChange = { esDeDir = it },
            label = { Text(stringResource(R.string.probe_es_de_folder)) },
            singleLine = true,
        )
        Text(stringResource(R.string.probe_status_all_files, yesNo(allFiles)))
        Text(stringResource(R.string.probe_status_usage, yesNo(usageAccess)))
        Text(stringResource(R.string.probe_status_es_de, yesNo(esDeInstalled)))
        Text(stringResource(R.string.probe_status_scripts, yesNo(scriptsInstalled)))
        Text(stringResource(R.string.probe_status_custom_scripts, yesNo(customScripts)))
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)

        Button(onClick = { openSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) }) {
            Text(stringResource(R.string.probe_grant_all_files))
        }
        Button(onClick = { openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }) {
            Text(stringResource(R.string.probe_grant_usage))
        }
        Button(onClick = {
            EsDeScripts.install(File(esDeDir))
                .onSuccess { files ->
                    message = res.getString(R.string.probe_installed, files.joinToString { it.path })
                }
                .onFailure { message = res.getString(R.string.probe_install_failed, it.message ?: it.javaClass.simpleName) }
        }) { Text(stringResource(R.string.probe_install)) }

        Text(stringResource(R.string.probe_scenarios), style = MaterialTheme.typography.titleMedium)
        scenarioTexts.forEachIndexed { i, text ->
            val n = i + 1
            Text(stringResource(text))
            Button(onClick = {
                val markers = loadMarkers(context) + Marker(System.currentTimeMillis(), "scenario $n")
                saveMarkers(context, markers)
                markerCount = markers.size
                message = res.getString(R.string.probe_marked, n, markers.size)
            }) { Text(stringResource(R.string.probe_start_scenario, n)) }
        }

        Button(onClick = {
            val now = System.currentTimeMillis()
            val markers = loadMarkers(context)
            val device = mapOf<String, Any>(
                "manufacturer" to Build.MANUFACTURER, "model" to Build.MODEL, "device" to Build.DEVICE,
                "sdk" to Build.VERSION.SDK_INT, "release" to Build.VERSION.RELEASE, "display" to Build.DISPLAY,
            )
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        // Fresh at click time, not the last composition's values.
                        val (allFilesNow, usageAccess, esDeInstalled, scriptsNow, customScripts) = readStatus(context, File(esDeDir))
                        val from = minOf(now - USAGE_WINDOW_MS, markers.minOfOrNull { it.ts } ?: Long.MAX_VALUE)
                        val usage = if (usageAccess) readUsage(context, from, now) else emptyList()
                        val report = buildReport(
                            now, device, esDeDir, customScripts, usageAccess, esDeInstalled, scriptsNow, allFilesNow,
                            readIfFile(File(esDeDir, "quests/activity.tsv")), markers, usage,
                        )
                        val out = File("/storage/emulated/0/Download/quests-probe-$now.json")
                        out.writeText(report.toString(2))
                        out
                    }
                }
                result
                    .onSuccess {
                        saveMarkers(context, emptyList())
                        markerCount = 0
                        message = res.getString(R.string.probe_exported, it.path)
                    }
                    .onFailure { message = res.getString(R.string.probe_export_failed, it.message ?: it.javaClass.simpleName) }
            }
        }) { Text(stringResource(R.string.probe_export) + " ($markerCount)") }
    }
}
