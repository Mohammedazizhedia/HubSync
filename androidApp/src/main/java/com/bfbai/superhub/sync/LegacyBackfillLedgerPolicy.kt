package com.bfbai.superhub.sync

/** Permanent idempotency rules for the one-time, explicitly reviewed legacy-history export. */
internal enum class LegacyBackfillState { RESERVED, DELIVERED }

internal data class LegacyBackfillEntry(
    val itemKey: String,
    val messageId: String,
    val state: LegacyBackfillState
)

internal object LegacyBackfillLedgerPolicy {
    const val MAX_ENTRIES = 100_000
    const val MAX_JOURNAL_BYTES = 8 * 1024 * 1024

    fun isValid(entry: LegacyBackfillEntry): Boolean =
        entry.itemKey.matches(Regex("[a-f0-9]{64}")) &&
            SyncMessagePolicy.isValidLanMessageId(entry.messageId) &&
            entry.messageId.length <= 160

    /** Existing reservations always win, so a retry after a crash reuses the same wire ID. */
    fun reserve(
        entries: List<LegacyBackfillEntry>,
        itemKey: String,
        messageId: String
    ): List<LegacyBackfillEntry>? {
        val existing = entries.firstOrNull { it.itemKey == itemKey }
        if (existing != null) return if (existing.messageId == messageId) entries else null
        if (entries.size >= MAX_ENTRIES) return null
        val candidate = LegacyBackfillEntry(itemKey, messageId, LegacyBackfillState.RESERVED)
        if (!isValid(candidate) || entries.any { it.messageId == messageId }) return null
        return entries + candidate
    }

    fun markDelivered(entries: List<LegacyBackfillEntry>, itemKey: String): List<LegacyBackfillEntry>? {
        val index = entries.indexOfFirst { it.itemKey == itemKey }
        if (index < 0) return null
        if (entries[index].state == LegacyBackfillState.DELIVERED) return entries
        return entries.toMutableList().also {
            it[index] = it[index].copy(state = LegacyBackfillState.DELIVERED)
        }
    }

    fun isAlreadyDelivered(entries: List<LegacyBackfillEntry>, itemKey: String): Boolean =
        entries.any { it.itemKey == itemKey && it.state == LegacyBackfillState.DELIVERED }
}
