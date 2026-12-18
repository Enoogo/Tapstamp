package com.enoogo.tapstamp

import com.enoogo.tapstamp.data.LogEntryEntity
import org.junit.Assert.assertThrows
import org.junit.Test

class LogEntryTest {
    @Test
    fun entriesRequireExactlyOneOfNumberOrNonBlankText() {
        assertThrows(IllegalArgumentException::class.java) {
            LogEntryEntity(value = null, text = "   ", startTimestampMillis = 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LogEntryEntity(value = 0.0, text = "Note", startTimestampMillis = 2)
        }
    }
}
