package io.github.kelsin.quests.probe

import org.json.JSONArray
import org.json.JSONObject

data class Marker(val ts: Long, val label: String)

@Suppress("LongParameterList")
fun buildReport(
    generatedAt: Long,
    device: Map<String, Any>,
    esDeDir: String,
    customEventScripts: Boolean?,
    usageAccess: Boolean,
    esDeInstalled: Boolean,
    scriptsInstalled: Boolean,
    allFilesAccess: Boolean,
    activityTsv: String?,
    markers: List<Marker>,
    usage: List<UsageRecord>,
): JSONObject = JSONObject().apply {
    put("generated_at", generatedAt)
    put("device", JSONObject(device))
    put("es_de_dir", esDeDir)
    put("custom_event_scripts", customEventScripts ?: JSONObject.NULL)
    put("usage_access", usageAccess)
    put("es_de_installed", esDeInstalled)
    put("scripts_installed", scriptsInstalled)
    put("all_files_access", allFilesAccess)
    put("activity_tsv", activityTsv ?: JSONObject.NULL)
    put("markers", JSONArray(markers.map { JSONObject().put("ts", it.ts).put("label", it.label) }))
    put(
        "usage_events",
        JSONArray(
            usage.map {
                JSONObject().put("ts", it.ts).put("type", it.type).put("type_name", it.typeName)
                    .put("pkg", it.pkg).put("cls", it.cls ?: JSONObject.NULL)
            },
        ),
    )
}
