package com.bfbai.superhub.sync

import org.json.JSONObject

internal data class PersonalNoteTransferPayload(
    val title: String,
    val body: String,
    val createdAt: Long,
    val modifiedAt: Long
)

/** Explicit note-sharing payload, separate from clipboard text/image envelopes. */
internal object PersonalNoteTransferProtocol {
    const val MAX_TITLE_CHARS = 160
    const val MAX_BODY_CHARS = 20_000
    const val MAX_PAYLOAD_BYTES = 64 * 1024

    fun encode(title: String, body: String, createdAt: Long, modifiedAt: Long): ByteArray? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() && body.isBlank()) return null
        if (cleanTitle.length > MAX_TITLE_CHARS || body.length > MAX_BODY_CHARS) return null
        if (createdAt <= 0L || modifiedAt < createdAt) return null
        val json = JSONObject()
            .put("v", 1)
            .put("title", cleanTitle)
            .put("body", body)
            .put("createdAt", createdAt)
            .put("modifiedAt", modifiedAt)
            .toString()
            .toByteArray(Charsets.UTF_8)
        return json.takeIf { it.isNotEmpty() && it.size <= MAX_PAYLOAD_BYTES }
    }

    fun decode(bytes: ByteArray): PersonalNoteTransferPayload? {
        if (bytes.isEmpty() || bytes.size > MAX_PAYLOAD_BYTES) return null
        return try {
            val json = JSONObject(String(bytes, Charsets.UTF_8))
            if (json.optInt("v", -1) != 1) return null
            val title = json.optString("title", "")
            val body = json.optString("body", "")
            val createdAt = json.optLong("createdAt", 0L)
            val modifiedAt = json.optLong("modifiedAt", 0L)
            if ((title.isBlank() && body.isBlank()) ||
                title.length > MAX_TITLE_CHARS || body.length > MAX_BODY_CHARS ||
                createdAt <= 0L || modifiedAt < createdAt
            ) return null
            PersonalNoteTransferPayload(title, body, createdAt, modifiedAt)
        } catch (_: Exception) {
            null
        }
    }
}
