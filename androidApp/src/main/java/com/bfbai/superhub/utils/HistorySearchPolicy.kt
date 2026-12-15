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
            remoteDeviceName.orEmpty().contains(q, ignoreCase = true) ||
            matchesPhoneDigits(q, text)
    }

    internal fun matchesPhoneDigits(query: String, candidate: String): Boolean {
        val queryForms = phoneForms(query)
        if (queryForms.isEmpty()) return false
        val candidateForms = phoneForms(candidate)
        return queryForms.any { q -> candidateForms.any { number -> number.contains(q) || q.contains(number) } }
    }

    private fun phoneForms(raw: String): Set<String> {
        val digits = buildString {
            raw.forEach { ch ->
                when (ch) {
                    in '٠'..'٩' -> append('0' + (ch - '٠'))
                    in '۰'..'۹' -> append('0' + (ch - '۰'))
                    else -> if (ch.isDigit()) append(ch)
                }
            }
        }
        if (digits.length < 3) return emptySet()
        val forms = linkedSetOf(digits)
        if (digits.startsWith("00")) {
            val international = digits.drop(2)
            if (international.length >= 3) forms.add(international)
            if (international.startsWith("20") && international.length > 2) forms.add("0" + international.drop(2))
            if (international.startsWith("2") && international.drop(1).startsWith("10")) forms.add("0" + international.drop(1))
        }
        if (digits.startsWith("20") && digits.length > 2) forms.add("0" + digits.drop(2))
        if (digits.startsWith("0") && digits.length > 1) forms.add(digits.drop(1))
        if (digits.startsWith("2") && digits.drop(1).startsWith("10")) forms.add("0" + digits.drop(1))
        return forms.filter { it.length >= 3 }.toSet()
    }
}
