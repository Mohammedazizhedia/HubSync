package com.bfbai.superhub.sync

import com.bfbai.superhub.service.ShelfItem
import java.security.MessageDigest

/** Stable opaque identity for one legacy history row; never embeds clipboard content. */
internal object LegacyBackfillIdentity {
    fun itemKey(item: ShelfItem): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun field(value: String?) {
            val bytes = (value ?: "").toByteArray(Charsets.UTF_8)
            digest.update((bytes.size ushr 24).toByte())
            digest.update((bytes.size ushr 16).toByte())
            digest.update((bytes.size ushr 8).toByte())
            digest.update(bytes.size.toByte())
            digest.update(bytes)
        }
        field(item.timestamp.toString())
        field(if (item.imagePath != null) "image" else "text")
        field(item.imageHash ?: item.imagePath ?: item.text)
        field(item.sourcePkg ?: item.source)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Deterministic transport ID lets a RESERVED retry reuse the same immutable envelope ID. */
    fun messageId(deviceId: String, itemKey: String): String? {
        if (deviceId.isBlank() || deviceId.any { it <= '\u001f' || it == '\u007f' }) return null
        if (!itemKey.matches(Regex("[a-f0-9]{64}"))) return null
        return "$deviceId:legacy:$itemKey".takeIf { SyncMessagePolicy.isValidLanMessageId(it) }
    }
}
