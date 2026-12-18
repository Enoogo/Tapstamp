package com.enoogo.tapstamp

import androidx.compose.ui.text.AnnotatedString
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.NumberFormatter
import com.enoogo.tapstamp.domain.NumberInputParser
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.ui.ThousandsTransformation
import com.enoogo.tapstamp.ui.mergeOrder
import org.junit.Assert.*
import org.junit.Test

class NumberDisplayTest {
    @Test
    fun ordinaryAndScientificEditValuesRoundTripWithoutRounding() {
        for (scientific in listOf(false, true)) {
            val numbers = NumberFormatter(scientific = scientific)
            for (value in listOf(-1234567890.125, 1.23456789e-12, 0.0, Double.MAX_VALUE, Double.MIN_VALUE)) {
                assertEquals(value, NumberInputParser.parseOrNull(numbers.editable(value)))
                assertFalse(numbers.full(value).contains('E'))
                if (!scientific) {
                    assertFalse(numbers.editable(value).contains('E'))
                    assertFalse(numbers.formatRate(value).contains('E'))
                    assertFalse(numbers.exponent(value).contains('E'))
                }
            }
        }
        assertEquals("-1,234,567,890.125", NumberFormatter().full(-1234567890.125))
        assertEquals("1.23E10", NumberFormatter().exponent(12345678901.0, digits = 3))
        assertEquals("1E10", NumberFormatter().exponent(9999999999.0, digits = 3))
    }

    @Test
    fun groupingIsVisualAndReversibleAtEveryCursorPosition() {
        val raw = AnnotatedString("-1234567.89")
        val formatted = ThousandsTransformation(NumberFormatter()).filter(raw)
        assertEquals("-1,234,567.89", formatted.text.text)
        for (i in 0..raw.length) {
            with(formatted.offsetMapping) { assertEquals(i, transformedToOriginal(originalToTransformed(i))) }
        }
        assertEquals(raw, ThousandsTransformation(NumberFormatter(grouping = false)).filter(raw).text)
        val note = AnnotatedString("amount 1234567")
        assertEquals(note, ThousandsTransformation(NumberFormatter()).filter(note).text)
    }

    @Test
    fun bothChartsFollowTheDisplaySettings() {
        val values = listOf(0.0, 12345678901.0)
        val data = LogAnalyticsEngine.compute(
            values.mapIndexed { index, value -> LogEntryEntity(value = value, startTimestampMillis = 60000L * index) },
            Timeframe.DAY, 0L, BucketAggregation.RAW, numbers = NumberFormatter(scientific = false, grouping = false),
        )
        assertEquals("12345678901", data.valueSeries.last().detailTitle)
        assertEquals("+12345678901/min", data.rateSeries.last().detailTitle)
        assertTrue(data.rateSeries.last().detailSubtitle.startsWith("Δv +12345678901 "))
    }

    @Test
    fun reorderingResultsLeavesHiddenRowsInPlace() {
        val all = (1L..5L).map { CategoryEntity(id = it, name = "Item $it") }
        assertEquals(listOf(5L, 2L, 1L, 4L, 3L), mergeOrder(all, listOf(all[4], all[0], all[2])))
    }
}
