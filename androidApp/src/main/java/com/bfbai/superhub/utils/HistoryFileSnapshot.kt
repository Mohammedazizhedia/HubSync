package com.bfbai.superhub.utils

import com.bfbai.superhub.service.ShelfItem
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
            "%02x".format(it)
        }
    }
}
