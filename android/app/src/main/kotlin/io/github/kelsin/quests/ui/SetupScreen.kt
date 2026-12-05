package io.github.kelsin.quests.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import io.github.kelsin.quests.R
import io.github.kelsin.quests.app.findEsDeDir
import io.github.kelsin.quests.app.readSetupStatus
import io.github.kelsin.quests.probe.EsDeScripts

private class Step(val key: String, val granted: Boolean, val grant: (() -> Unit)?)

/**
 * Permissions and ES-DE scripts, re-read whenever the activity resumes ([refresh]). Done is enabled once all-files
 * access, usage access and the scripts are in place; notifications and ES-DE's custom event scripts setting are
 * shown but don't block.
 */
@Composable
fun SetupScreen(refresh: Int, onDone: () -> Unit, onDiagnostics: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    var installs by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val esDeDir = remember(refresh, installs) { findEsDeDir(context) }
    val status = remember(refresh, installs) { readSetupStatus(context, esDeDir) }

    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            message = res.getString(R.string.setupOpenFailed)
        }
    }

    fun appSettings(action: String) = open(Intent(action, Uri.fromParts("package", context.packageName, null)))

    val steps = listOf(
        Step("setupFilesAccess", status.allFiles) { appSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) },
        Step("setupUsageAccess", status.usageAccess) { appSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) },
        Step("setupNotifications", status.notifications) {
            open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        },
        Step("setupInstallScripts", status.scriptsInstalled, if (esDeDir == null) null else ({
            message = EsDeScripts.install(esDeDir).exceptionOrNull()?.let { res.getString(R.string.setupInstallFailed) }
            installs++
        })),
        // ES-DE's own setting: Quests can only read it.
        Step("setupEnableScripts", status.customScripts, null),
    )
    // Focus the first thing left to do, else Done.
    val first = steps.indexOfFirst { !it.granted && it.grant != null }
    val focus = remember { FocusRequester() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text("setupTitle"), style = MaterialTheme.typography.headlineSmall)
        if (!status.esDeFound) Text(text("esDeFolderMissing"), color = MaterialTheme.colorScheme.error)
        steps.forEachIndexed { i, step ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text(step.key), Modifier.weight(1f).padding(end = 12.dp))
                val grant = step.grant
                when {
                    step.granted -> Text(text("granted"), color = MaterialTheme.colorScheme.primary)
                    grant != null -> PadButton(
                        text("grant"),
                        grant,
                        if (i == first) Modifier.focusRequester(focus) else Modifier,
                    )
                }
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PadButton(text("setupDone"), onDone, if (first < 0) Modifier.focusRequester(focus) else Modifier, enabled = status.ready)
        PadButton(text("diagnostics"), onDiagnostics)
    }
    LaunchedEffect(first) { focus.requestFocus() }
}
