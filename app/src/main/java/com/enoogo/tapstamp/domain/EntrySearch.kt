package com.enoogo.tapstamp.domain

import com.enoogo.tapstamp.data.LogEntryEntity

internal class EntrySearch(query: String, private val numbers: NumberFormatter) {
    private val term = query.trim()
    private val digits = term.replace(",", "")

    fun matches(entry: LogEntryEntity): Boolean {
        if (term.isEmpty()) return true
        if (entry.text?.contains(term, ignoreCase = true) == true ||
            entry.note?.contains(term, ignoreCase = true) == true
        ) return true
        val number = entry.value ?: return false
        if (digits.isEmpty()) return false
        return numbers.full(number).replace(",", "").contains(digits) ||
            numbers.formatValue(number).replace(",", "").contains(digits, ignoreCase = true) ||
            (digits.contains('e', true) && number.toString().contains(digits, ignoreCase = true)) ||
            digits.toDoubleOrNull() == number
    }
}
