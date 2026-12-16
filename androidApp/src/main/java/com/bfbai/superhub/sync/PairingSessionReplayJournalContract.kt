package com.bfbai.superhub.sync

/**
 * Durable, bounded record of HUBSYNC2 session IDs seen by this installation.
 * Returning null means the journal could not be authenticated/read; callers
 * must fail closed rather than treating an unavailable journal as empty.
 */
internal interface PairingSessionReplayJournal {
    fun loadSeenSessionIds(): Set<String>?
    fun recordSeenSessionId(sessionId: String): Boolean
}
