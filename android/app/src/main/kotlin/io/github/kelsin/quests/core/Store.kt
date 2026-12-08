package io.github.kelsin.quests.core

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** State and history persistence. Never throws on bad input files. */
fun loadState(file: File): Map<String, Quest> {
    val raw = try {
        JSONObject(file.readText()).getJSONObject("slots")
    } catch (e: Exception) {
        return emptyMap()
    }
    val slots = LinkedHashMap<String, Quest>()
    for (slot in Rules.SLOTS) {
        if (!raw.has(slot)) continue
        try {
            slots[slot] = Quest.fromJson(raw.getJSONObject(slot))
        } catch (e: Exception) {
            continue
        }
    }
    return slots
}

/** Writes atomically via [writeAtomic]. */
fun saveState(file: File, slots: Map<String, Quest>) {
    val payload = JSONObject().put("version", 1).put(
        "slots",
        JSONObject().also { o -> slots.forEach { (s, q) -> o.put(s, q.toJson()) } },
    )
    writeAtomic(file, payload.toString().toByteArray(Charsets.UTF_8))
}

/** Temp file in the same directory, fsync, atomic rename. On failure the original is untouched. */
internal fun writeAtomic(file: File, bytes: ByteArray) {
    val dir = (file.absoluteFile.parentFile ?: File(".")).also { it.mkdirs() }
    val tmp = File.createTempFile(".quests-", ".tmp", dir)
    try {
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } catch (e: Throwable) {
        tmp.delete()
        throw e
    }
}

fun appendHistory(file: File, record: JSONObject) {
    file.absoluteFile.parentFile?.mkdirs()
    val line = (record.toString() + "\n").toByteArray(Charsets.UTF_8)
    Files.write(file.toPath(), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
}
