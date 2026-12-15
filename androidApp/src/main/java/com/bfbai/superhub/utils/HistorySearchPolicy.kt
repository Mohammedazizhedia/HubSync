package com.bfbai.superhub.utils

/** Normalize Egyptian/international phone prefixes while preserving partial-number search. */
internal object PhoneSearchPolicy {
    fun digits(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                in '٠'..'٩' -> append('0' + (ch - '٠'))
                in '۰'..'۹' -> append('0' + (ch - '۰'))
                in '0'..'9' -> append(ch)
            }
        }
    }
    fun localEgyptian(value: String): String {
        val d = digits(value)
        return when {
            d.startsWith("0020") -> "0" + d.substring(4)
            d.startsWith("002") && d.substring(3).startsWith("10") -> "0" + d.substring(3)
            d.startsWith("20") && d.length >= 11 -> "0" + d.substring(2)
            else -> d
        }
    }
    fun toWhatsAppInternational(value: String): String {
        val local = localEgyptian(value)
        return if (local.startsWith("0") && local.length >= 10) "20" + local.drop(1) else digits(value).removePrefix("00")
    }

    fun matches(query: String, text: String): Boolean {
        val q = digits(query)
        if (q.length < 2 || SmartDetector.detect(text).kind != ItemKind.PHONE) return false
        val body = digits(SmartDetector.detect(text).value)
        val localQuery = localEgyptian(query)
        val localBody = localEgyptian(text)
        return body.contains(q) || localBody.contains(localQuery) ||
            localBody.contains(q) || body.contains(localQuery)
    }
}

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
        val textMatch = text.contains(q, ignoreCase = true) ||
            source.contains(q, ignoreCase = true) ||
            groupName.orEmpty().contains(q, ignoreCase = true) ||
            remoteDeviceName.orEmpty().contains(q, ignoreCase = true)
        val phoneMatch = PhoneSearchPolicy.matches(q, text) ||
            PhoneSearchPolicy.matches(q, source)
        return textMatch || phoneMatch ||
            matchesPhoneDigits(q, text)
    }

    internal fun matchesPhoneDigits(query: String, candidate: String): Boolean {
        val detected = SmartDetector.detect(candidate)
        if (detected.kind != ItemKind.PHONE) return false
        val queryForms = phoneForms(query)
        if (queryForms.isEmpty()) return false
        val candidateForms = phoneForms(detected.value)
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
