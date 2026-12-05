package io.github.kelsin.quests.probe

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

data class UsageRecord(val ts: Long, val type: Int, val typeName: String, val pkg: String, val cls: String?)

// Hidden (non-SDK) event types are reported as their raw number.
private val typeNames: Map<Int, String> = mapOf(
    UsageEvents.Event.ACTIVITY_RESUMED to "ACTIVITY_RESUMED",
    UsageEvents.Event.ACTIVITY_PAUSED to "ACTIVITY_PAUSED",
    UsageEvents.Event.ACTIVITY_STOPPED to "ACTIVITY_STOPPED",
    UsageEvents.Event.CONFIGURATION_CHANGE to "CONFIGURATION_CHANGE",
    UsageEvents.Event.USER_INTERACTION to "USER_INTERACTION",
    UsageEvents.Event.SHORTCUT_INVOCATION to "SHORTCUT_INVOCATION",
    UsageEvents.Event.STANDBY_BUCKET_CHANGED to "STANDBY_BUCKET_CHANGED",
    UsageEvents.Event.SCREEN_INTERACTIVE to "SCREEN_INTERACTIVE",
    UsageEvents.Event.SCREEN_NON_INTERACTIVE to "SCREEN_NON_INTERACTIVE",
    UsageEvents.Event.KEYGUARD_SHOWN to "KEYGUARD_SHOWN",
    UsageEvents.Event.KEYGUARD_HIDDEN to "KEYGUARD_HIDDEN",
    UsageEvents.Event.FOREGROUND_SERVICE_START to "FOREGROUND_SERVICE_START",
    UsageEvents.Event.FOREGROUND_SERVICE_STOP to "FOREGROUND_SERVICE_STOP",
    UsageEvents.Event.DEVICE_SHUTDOWN to "DEVICE_SHUTDOWN",
    UsageEvents.Event.DEVICE_STARTUP to "DEVICE_STARTUP",
)

/** Every usage event in [fromMs, toMs), with its type name (the raw number when unknown). Needs usage access. */
fun readUsage(context: Context, fromMs: Long, toMs: Long): List<UsageRecord> {
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val events = manager.queryEvents(fromMs, toMs)
    val out = mutableListOf<UsageRecord>()
    val e = UsageEvents.Event()
    while (events.hasNextEvent()) {
        events.getNextEvent(e)
        out += UsageRecord(e.timeStamp, e.eventType, typeNames[e.eventType] ?: e.eventType.toString(), e.packageName, e.className)
    }
    return out
}
