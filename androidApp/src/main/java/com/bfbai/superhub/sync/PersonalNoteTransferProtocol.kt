package com.bfbai.superhub.sync

import com.google.gson.Gson
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal data class PersonalNoteTransferPayload(
    val title: String,
    val body: String,
    val createdAt: Long,
    val modifiedAt: Long
)

private data class PersonalNoteTransferWire(
    val v: Int = 1,
    val title: String = "",
    val body: String = "",
    val createdAt: Long = 0L,
    val modifiedAt: Long = 0L
)

/** Explicit note-sharing payload, separate from clipboard text/image envelopes. */
internal object PersonalNoteTransferProtocol {
    const val MAX_TITLE_CHARS = 160
    const val MAX_BODY_CHARS = 20_000
    const val MAX_PAYLOAD_BYTES = 64 * 1024
    private val gson = Gson()

    fun encode(title: String, body: String, createdAt: Long, modifiedAt: Long): ByteArray? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() && body.isBlank()) return null
        if (cleanTitle.length > MAX_TITLE_CHARS || body.length > MAX_BODY_CHARS) return null
        if (createdAt <= 0L || modifiedAt < createdAt) return null
        val json = gson.toJson(
            PersonalNoteTransferWire(1, cleanTitle, body, createdAt, modifiedAt)
        ).toByteArray(Charsets.UTF_8)
        return json.takeIf { it.isNotEmpty() && it.size <= MAX_PAYLOAD_BYTES }
    }

    fun decode(bytes: ByteArray): PersonalNoteTransferPayload? {
        if (bytes.isEmpty() || bytes.size > MAX_PAYLOAD_BYTES) return null
        return try {
            val json = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
            val wire = gson.fromJson(json, PersonalNoteTransferWire::class.java) ?: return null
            if (wire.v != 1 || (wire.title.isBlank() && wire.body.isBlank()) ||
                wire.title.length > MAX_TITLE_CHARS || wire.body.length > MAX_BODY_CHARS ||
                wire.createdAt <= 0L || wire.modifiedAt < wire.createdAt
            ) return null
            PersonalNoteTransferPayload(wire.title, wire.body, wire.createdAt, wire.modifiedAt)
        } catch (_: Exception) {
            null
        }
    }
}
