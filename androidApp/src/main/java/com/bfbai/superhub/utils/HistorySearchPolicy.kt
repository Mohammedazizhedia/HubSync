package com.bfbai.superhub.utils

/** Pure, case-insensitive History search across fields already shown to the user. */
internal object HistorySearchPolicy {
    fun matches(
        query: String,
        text: String,
        source: String,
        groupName: String?,
        remoteDeviceName: String?
    ): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return text.contains(q, ignoreCase = true) ||
            source.contains(q, ignoreCase = true) ||
            groupName.orEmpty().contains(q, ignoreCase = true) ||
            remoteDeviceName.orEmpty().contains(q, ignoreCase = true)
    }
}
