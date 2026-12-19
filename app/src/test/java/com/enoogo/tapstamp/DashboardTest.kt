package com.enoogo.tapstamp

import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.EntrySearch
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.NumberFormatter
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.ui.components.ChartWindow
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardTest {
    private val start = 1_700_000_000_000L

    private fun entry(id: Long, cat: Long, value: Double?, text: String? = null) =
        LogEntryEntity(id, value, start + id * 60_000, categoryId = cat, text = text)

    @Test
    fun fixedAnchorSurvivesZoomAndPanIsBounded() {
        val initial = ChartWindow().zoom(0.2f, 3f).pan(-0.1f)
        val anchor = 0.7f
        val fraction = initial.left + anchor / initial.scale
        val zoomed = initial.zoom(anchor, 4f)
        assertEquals(anchor, zoomed.screen(fraction), 0.00001f)
        assertEquals(anchor, zoomed.zoom(anchor, 0.25f).screen(fraction), 0.00001f)
        assertEquals(0f, zoomed.pan(100f).screen(0f), 0.00001f)
        assertEquals(1f, zoomed.pan(-100f).screen(1f), 0.00001f)
        assertEquals(ChartWindow(), zoomed.zoom(0.1f, 0.001f))
        assertEquals(0.5f, zoomed.reveal(0.85f).screen(0.85f), 0.00001f)
    }

    @Test
    fun gapsAndRatesStayWithinEachCategoryAndJumpIdsSurviveAggregation() {
        val items = listOf(entry(1, 1, 10.0), entry(2, 2, 100.0), entry(3, 1, 20.0),
            entry(4, 2, null, "rest"), entry(5, 1, 30.0), entry(6, 2, 200.0))
        fun series(mode: BucketAggregation) = LogAnalyticsEngine.compute(
            items, Timeframe.WEEK, start, mode, start, TimeZone.getTimeZone("UTC"))
        val raw = series(BucketAggregation.RAW)
        assertEquals(items.map { it.id }, raw.valueSeries.map { it.entryId })
        assertEquals(items.map { it.categoryId }, raw.rateSeries.map { it.categoryId })
        assertEquals(0.2f, raw.valueSeries[1].xFraction, 0.00001f)
        assertEquals(5.0, (raw.rateSeries[4].rateStatus as RateStatus.Valid).ratePerMinute, 0.0001)
        assertEquals(RateStatus.Baseline, raw.rateSeries.last().rateStatus)
        assertNull(raw.summary.netRatePerMinute)
        val avg = series(BucketAggregation.AVG).valueSeries
        assertEquals(5L, avg.single { it.categoryId == 1L }.entryId)
        assertEquals(20.0, avg.single { it.categoryId == 1L }.value!!, 0.0)
        assertEquals(listOf(2L, 4L, 6L), avg.filter { it.categoryId == 2L }.map { it.entryId })
        assertEquals(listOf(100.0, null, 200.0), avg.filter { it.categoryId == 2L }.map { it.value })
    }

    @Test
    fun searchAcceptsGroupedAndUnroundedNumbersAndCaseInsensitiveNotes() {
        val number = entry(1, 1, -12345.678912)
        val text = entry(2, 1, null, "Coffee 休息 15")
        fun search(query: String) = EntrySearch(query, NumberFormatter())
        for (query in listOf("-12,345", " 345.67 ", "78912", "12,345.6789")) {
            assertTrue(search(query).matches(number))
        }
        assertTrue(search("COFFEE").matches(text))
        assertTrue(search("休息 15").matches(text))
        assertFalse(search("345").matches(text))
        assertFalse(search(",").matches(number))
        assertTrue(search("1.25e12").matches(entry(3, 1, 1.25e12)))
    }
}
