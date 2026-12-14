package com.bfbai.superhub.utils

import com.bfbai.superhub.service.ShelfItem
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import java.security.MessageDigest

/** Versioned durable history metadata. Legacy history JSON arrays are migrated on read. */
internal data class HistoryFileSnapshot(
    val schemaVersion: Int = 2,
    val items: List<ShelfItem> = emptyList(),
    val tombstones: Set<String> = emptySet()
)

/** Opaque stable identity for deletion records; never stores clipboard text itself. */
internal object HistoryTombstoneKey {
    fun of(item: ShelfItem): String {
        val payloadIdentity = item.imageHash ?: item.imagePath ?: item.text
        val bytes = "${item.timestamp}|$payloadIdentity".toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }
    }
}

internal object HistoryFileSnapshotCodec {
    fun decode(json: String, gson: Gson = Gson()): HistoryFileSnapshot {
        val root = JsonParser.parseString(json)
        return when {
            root.isJsonArray -> {
                val type = object : TypeToken<List<ShelfItem>>() {}.type
                HistoryFileSnapshot(items = gson.fromJson<List<ShelfItem>>(root, type) ?: emptyList())
            }
            root.isJsonObject -> gson.fromJson(root, HistoryFileSnapshot::class.java) ?: HistoryFileSnapshot()
            else -> HistoryFileSnapshot()
        }
    }

    fun encode(snapshot: HistoryFileSnapshot, gson: Gson = Gson()): String = gson.toJson(snapshot)
}

internal object HistorySyncEligibility {
    fun shouldAutoSync(captureEligible: Boolean?, remote: Boolean, active: Boolean, privateMode: Boolean): Boolean =
        captureEligible == true && !remote && active && !privateMode
}


/** Thread-safe in-memory ledger whose opaque keys are persisted in HistoryFileSnapshot. */
internal class HistoryTombstoneLedger {
    private val lock = Any()
    private val keys = LinkedHashSet<String>()

    fun replace(snapshot: Set<String>) = synchronized(lock) {
        keys.clear()
        keys.addAll(snapshot)
    }

    fun snapshot(): Set<String> = synchronized(lock) { keys.toSet() }

    fun markDeleted(items: Iterable<ShelfItem>) = synchronized(lock) {
        items.forEach { keys.add(HistoryTombstoneKey.of(it)) }
    }

    fun restore(items: Iterable<ShelfItem>) = synchronized(lock) {
        items.forEach { keys.remove(HistoryTombstoneKey.of(it)) }
    }

    fun contains(item: ShelfItem): Boolean =
        synchronized(lock) { HistoryTombstoneKey.of(item) in keys }
}
