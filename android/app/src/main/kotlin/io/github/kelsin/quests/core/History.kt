package io.github.kelsin.quests.core

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

/** History record identity; mirrors quests/core/history.py. */
fun recordId(card: String, slot: String, assignedAt: Long): String =
    MessageDigest.getInstance("SHA-256").digest("$card:$slot:$assignedAt".toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(32)

/** The install's identity; created (and persisted when possible) if the file is missing or invalid. */
fun loadCard(file: File): String {
    try {
        val card = JSONObject(file.readText()).opt("card")
        if (card is String && card.isNotEmpty()) return card
    } catch (e: Exception) {
        // Missing, unreadable or invalid: recreate below.
    }
    val card = UUID.randomUUID().toString()
    try {
        writeAtomic(file, JSONObject().put("card", card).put("name", "").toString().toByteArray(Charsets.UTF_8))
    } catch (e: IOException) {
        // Still usable for this run.
    }
    return card
}

fun stamp(record: JSONObject, slot: String, card: String, device: String): JSONObject =
    JSONObject(record.toString())
        .put("v", 2).put("card", card).put("device", device)
        .put("id", recordId(card, slot, record.getLong("assigned_at")))
