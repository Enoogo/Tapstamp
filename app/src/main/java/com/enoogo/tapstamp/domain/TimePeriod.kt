package com.enoogo.tapstamp.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class Timeframe {
    DAY,
    WEEK,
    MONTH,
    YEAR,
}

enum class BucketAggregation {
    AVG,
    SUM,
    LAST,
    RAW,
}

data class PeriodBounds(
    val startMillis: Long,
    val endMillis: Long,
    val label: String,
    val isCurrentPeriod: Boolean,
)

object TimePeriodHelper {
    fun boundsFor(
        timeframe: Timeframe,
        anchorMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): PeriodBounds {
        val startCal = calendarAtStartOfPeriod(timeframe, anchorMillis, timeZone)
        val endCal = (startCal.clone() as Calendar).apply {
            when (timeframe) {
                Timeframe.DAY -> add(Calendar.DAY_OF_YEAR, 1)
                Timeframe.WEEK -> add(Calendar.WEEK_OF_YEAR, 1)
                Timeframe.MONTH -> add(Calendar.MONTH, 1)
                Timeframe.YEAR -> add(Calendar.YEAR, 1)
            }
        }
        val currentStart = calendarAtStartOfPeriod(timeframe, nowMillis, timeZone).timeInMillis
        val label = formatPeriodLabel(timeframe, startCal, endCal, timeZone, locale)
        return PeriodBounds(
            startMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis,
            label = label,
            isCurrentPeriod = startCal.timeInMillis == currentStart,
        )
    }

    fun stepAnchor(
        timeframe: Timeframe,
        anchorMillis: Long,
        delta: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = calendarAtStartOfPeriod(timeframe, anchorMillis, timeZone)
        when (timeframe) {
            Timeframe.DAY -> cal.add(Calendar.DAY_OF_YEAR, delta)
            Timeframe.WEEK -> cal.add(Calendar.WEEK_OF_YEAR, delta)
            Timeframe.MONTH -> cal.add(Calendar.MONTH, delta)
            Timeframe.YEAR -> cal.add(Calendar.YEAR, delta)
        }
        return cal.timeInMillis
    }

    fun bucketCount(
        timeframe: Timeframe,
        periodStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = periodStartMillis }
        return when (timeframe) {
            Timeframe.DAY -> 24
            Timeframe.WEEK -> 7
            Timeframe.MONTH -> cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            Timeframe.YEAR -> 12
        }
    }

    fun bucketIndexFor(
        timeframe: Timeframe,
        timestampMillis: Long,
        periodStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
        return when (timeframe) {
            Timeframe.DAY -> cal.get(Calendar.HOUR_OF_DAY)
            Timeframe.WEEK -> {
                val startCal = Calendar.getInstance(timeZone).apply { timeInMillis = periodStartMillis }
                val diffDays = ((timestampMillis - startCal.timeInMillis) / 86_400_000L).toInt()
                diffDays.coerceIn(0, 6)
            }
            Timeframe.MONTH -> (cal.get(Calendar.DAY_OF_MONTH) - 1).coerceAtLeast(0)
            Timeframe.YEAR -> cal.get(Calendar.MONTH).coerceIn(0, 11)
        }
    }

    fun bucketLabel(
        timeframe: Timeframe,
        bucketIndex: Int,
        periodStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = periodStartMillis }
        return when (timeframe) {
            Timeframe.DAY -> String.format(locale, "%02d:00", bucketIndex)
            Timeframe.WEEK -> {
                cal.add(Calendar.DAY_OF_YEAR, bucketIndex)
                SimpleDateFormat("EEE", locale).apply { this.timeZone = timeZone }.format(cal.time)
            }
            Timeframe.MONTH -> (bucketIndex + 1).toString()
            Timeframe.YEAR -> {
                cal.set(Calendar.MONTH, bucketIndex)
                SimpleDateFormat("MMM", locale).apply { this.timeZone = timeZone }.format(cal.time)
            }
        }
    }

    fun bucketFullLabel(
        timeframe: Timeframe,
        bucketIndex: Int,
        periodStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = periodStartMillis }
        return when (timeframe) {
            Timeframe.DAY -> String.format(locale, "%02d:00–%02d:59", bucketIndex, bucketIndex)
            Timeframe.WEEK -> {
                cal.add(Calendar.DAY_OF_YEAR, bucketIndex)
                SimpleDateFormat("EEE, MMM d", locale).apply { this.timeZone = timeZone }.format(cal.time)
            }
            Timeframe.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, bucketIndex + 1)
                SimpleDateFormat("MMM d", locale).apply { this.timeZone = timeZone }.format(cal.time)
            }
            Timeframe.YEAR -> {
                cal.set(Calendar.MONTH, bucketIndex)
                SimpleDateFormat("MMMM yyyy", locale).apply { this.timeZone = timeZone }.format(cal.time)
            }
        }
    }

    private fun calendarAtStartOfPeriod(
        timeframe: Timeframe,
        millis: Long,
        timeZone: TimeZone,
    ): Calendar {
        return Calendar.getInstance(timeZone).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            when (timeframe) {
                Timeframe.DAY -> Unit
                Timeframe.WEEK -> {
                    val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                    val offsetFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
                    add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
                }
                Timeframe.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
                Timeframe.YEAR -> {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
            }
        }
    }

    private fun formatPeriodLabel(
        timeframe: Timeframe,
        startCal: Calendar,
        endCal: Calendar,
        timeZone: TimeZone,
        locale: Locale,
    ): String {
        fun fmt(pattern: String, date: Date): String =
            SimpleDateFormat(pattern, locale).apply { this.timeZone = timeZone }.format(date)

        return when (timeframe) {
            Timeframe.DAY -> fmt("EEE, MMM d, yyyy", startCal.time)
            Timeframe.WEEK -> {
                val lastDay = (endCal.clone() as Calendar).apply { add(Calendar.MILLISECOND, -1) }
                val sameMonth = startCal.get(Calendar.MONTH) == lastDay.get(Calendar.MONTH) &&
                    startCal.get(Calendar.YEAR) == lastDay.get(Calendar.YEAR)
                if (sameMonth) {
                    "${fmt("MMM d", startCal.time)} – ${fmt("d, yyyy", lastDay.time)}"
                } else {
                    "${fmt("MMM d", startCal.time)} – ${fmt("MMM d, yyyy", lastDay.time)}"
                }
            }
            Timeframe.MONTH -> fmt("MMMM yyyy", startCal.time)
            Timeframe.YEAR -> fmt("yyyy", startCal.time)
        }
    }
}
