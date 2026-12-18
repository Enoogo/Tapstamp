package com.enoogo.tapstamp.domain

import com.enoogo.tapstamp.data.LogEntryEntity
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed interface RateStatus {
    data object Text : RateStatus
    data object Baseline : RateStatus
    data class InvalidInterval(val elapsedMillis: Long) : RateStatus
    data class Valid(
        val ratePerMinute: Double,
        val deltaValue: Double,
        val elapsedMinutes: Double,
    ) : RateStatus
}

data class EnrichedLogEntry(
    val entry: LogEntryEntity,
    val indexInPeriod: Int,
    val deltaValue: Double?,
    val elapsedMinutes: Double?,
    val rateStatus: RateStatus,
)

data class ValueChartPoint(
    val xFraction: Float,
    val value: Double?,
    val label: String,
    val detailTitle: String,
    val detailSubtitle: String,
    val count: Int,
)

data class RateChartPoint(
    val xFraction: Float,
    val timestampMillis: Long,
    val value: Double?,
    val rateStatus: RateStatus,
    val label: String,
    val detailTitle: String,
    val detailSubtitle: String,
)

data class PeriodSummary(
    val count: Int,
    val latestValue: Double?,
    val meanValue: Double?,
    val sumValue: Double,
    val minValue: Double?,
    val maxValue: Double?,
    val netRatePerMinute: Double?,
    val validRateCount: Int,
    val invalidIntervalCount: Int,
)

data class PeriodAnalytics(
    val bounds: PeriodBounds,
    val enrichedEntries: List<EnrichedLogEntry>,
    val valueSeries: List<ValueChartPoint>,
    val valueAxisTicks: List<Pair<Float, String>>,
    val rateSeries: List<RateChartPoint>,
    val rateAxisTicks: List<Pair<Float, String>>,
    val summary: PeriodSummary,
)

object NumberFormatter {
    private val compactFormat = DecimalFormat("#,##0.####")
    private val signedFormat = DecimalFormat("+#,##0.####;-#,##0.####")

    fun formatValue(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val normalized = if (value == -0.0) 0.0 else value
        return compactFormat.format(normalized)
    }

    fun formatSigned(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val normalized = if (value == -0.0) 0.0 else value
        return signedFormat.format(normalized)
    }

    fun formatRate(ratePerMin: Double): String {
        if (ratePerMin.isNaN() || ratePerMin.isInfinite()) return "—"
        val normalized = if (ratePerMin == -0.0) 0.0 else ratePerMin
        return "${signedFormat.format(normalized)}/min"
    }

    fun formatMinutes(minutes: Double): String {
        return when {
            minutes < 1.0 -> String.format(Locale.getDefault(), "%.1fs", minutes * 60.0)
            minutes < 60.0 -> String.format(Locale.getDefault(), "%.2f min", minutes)
            else -> String.format(Locale.getDefault(), "%.2f hr", minutes / 60.0)
        }
    }
}

object LogAnalyticsEngine {
    fun compute(
        allEntries: List<LogEntryEntity>,
        timeframe: Timeframe,
        anchorMillis: Long,
        aggregation: BucketAggregation,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): PeriodAnalytics {
        val bounds = TimePeriodHelper.boundsFor(timeframe, anchorMillis, nowMillis, timeZone, locale)
        val filtered = allEntries
            .asSequence()
            .filter { it.startTimestampMillis in bounds.startMillis until bounds.endMillis }
            .sortedWith(compareBy<LogEntryEntity> { it.startTimestampMillis }.thenBy { it.id })
            .toList()

        val enriched = enrichEntries(filtered)
        val summary = computeSummary(enriched)

        val timeFmtPattern = when (timeframe) {
            Timeframe.DAY -> "HH:mm:ss"
            Timeframe.WEEK -> "EEE HH:mm"
            Timeframe.MONTH -> "MMM d HH:mm"
            Timeframe.YEAR -> "MMM d"
        }
        val timeFmt = SimpleDateFormat(timeFmtPattern, locale).apply { this.timeZone = timeZone }
        val fullFmt = SimpleDateFormat("MMM d, HH:mm:ss.S", locale).apply { this.timeZone = timeZone }

        val (valueSeries, valueTicks) = buildValueSeries(
            enriched = enriched,
            timeframe = timeframe,
            bounds = bounds,
            aggregation = aggregation,
            timeFmt = timeFmt,
            fullFmt = fullFmt,
            timeZone = timeZone,
            locale = locale,
        )

        val (rateSeries, rateTicks) = buildRateSeries(
            enriched = enriched,
            timeFmt = timeFmt,
            fullFmt = fullFmt,
        )

        return PeriodAnalytics(
            bounds = bounds,
            enrichedEntries = enriched,
            valueSeries = valueSeries,
            valueAxisTicks = valueTicks,
            rateSeries = rateSeries,
            rateAxisTicks = rateTicks,
            summary = summary,
        )
    }

    fun enrichEntries(orderedEntries: List<LogEntryEntity>): List<EnrichedLogEntry> {
        return orderedEntries.mapIndexed { index, entry ->
            val prev = orderedEntries.getOrNull(index - 1)
            if (entry.value == null || prev?.value == null) {
                EnrichedLogEntry(
                    entry = entry,
                    indexInPeriod = index,
                    deltaValue = null,
                    elapsedMinutes = null,
                    rateStatus = if (entry.value == null) RateStatus.Text else RateStatus.Baseline,
                )
            } else {
                val delta = entry.value - prev.value
                val elapsedMillis = entry.startTimestampMillis - prev.startTimestampMillis
                if (elapsedMillis <= 0L) {
                    EnrichedLogEntry(
                        entry = entry,
                        indexInPeriod = index,
                        deltaValue = delta,
                        elapsedMinutes = elapsedMillis / 60_000.0,
                        rateStatus = RateStatus.InvalidInterval(elapsedMillis),
                    )
                } else {
                    val elapsedMinutes = elapsedMillis / 60_000.0
                    val rate = delta / elapsedMinutes
                    EnrichedLogEntry(
                        entry = entry,
                        indexInPeriod = index,
                        deltaValue = delta,
                        elapsedMinutes = elapsedMinutes,
                        rateStatus = RateStatus.Valid(
                            ratePerMinute = rate,
                            deltaValue = delta,
                            elapsedMinutes = elapsedMinutes,
                        ),
                    )
                }
            }
        }
    }

    private fun computeSummary(enriched: List<EnrichedLogEntry>): PeriodSummary {
        val values = enriched.mapNotNull { it.entry.value }
        val sum = values.sum()
        // A single net rate would bridge a text gap between runs.
        val first = enriched.indexOfFirst { it.entry.value != null }
        val last = enriched.indexOfLast { it.entry.value != null }
        val netRate = if (values.size >= 2 && last - first + 1 == values.size) {
            val elapsed = enriched[last].entry.startTimestampMillis - enriched[first].entry.startTimestampMillis
            if (elapsed > 0L) (values.last() - values.first()) / (elapsed / 60_000.0) else null
        } else null
        val validRateCount = enriched.count { it.rateStatus is RateStatus.Valid }
        val invalidIntervalCount = enriched.count { it.rateStatus is RateStatus.InvalidInterval }
        return PeriodSummary(
            count = enriched.size,
            latestValue = values.lastOrNull(),
            meanValue = if (values.isEmpty()) null else sum / values.size,
            sumValue = sum,
            minValue = values.minOrNull(),
            maxValue = values.maxOrNull(),
            netRatePerMinute = netRate,
            validRateCount = validRateCount,
            invalidIntervalCount = invalidIntervalCount,
        )
    }

    private fun buildValueSeries(
        enriched: List<EnrichedLogEntry>,
        timeframe: Timeframe,
        bounds: PeriodBounds,
        aggregation: BucketAggregation,
        timeFmt: SimpleDateFormat,
        fullFmt: SimpleDateFormat,
        timeZone: TimeZone,
        locale: Locale,
    ): Pair<List<ValueChartPoint>, List<Pair<Float, String>>> {
        if (enriched.isEmpty()) return emptyList<ValueChartPoint>() to emptyList()

        val useRaw = timeframe == Timeframe.DAY || aggregation == BucketAggregation.RAW
        if (useRaw) {
            val minT = enriched.first().entry.startTimestampMillis
            val maxT = enriched.last().entry.startTimestampMillis
            val span = (maxT - minT).coerceAtLeast(0L)
            val points = enriched.mapIndexed { idx, item ->
                val x = when {
                    enriched.size == 1 -> 0.5f
                    span == 0L -> idx.toFloat() / (enriched.size - 1).coerceAtLeast(1)
                    else -> ((item.entry.startTimestampMillis - minT).toDouble() / span.toDouble()).toFloat()
                }
                val label = timeFmt.format(Date(item.entry.startTimestampMillis))
                ValueChartPoint(
                    xFraction = x.coerceIn(0f, 1f),
                    value = item.entry.value,
                    label = label,
                    detailTitle = item.entry.text ?: NumberFormatter.formatValue(requireNotNull(item.entry.value)),
                    detailSubtitle = "Start ${fullFmt.format(Date(item.entry.startTimestampMillis))}",
                    count = 1,
                )
            }
            val ticks = buildRawTimeTicks(points)
            return points to ticks
        }

        val bucketCount = TimePeriodHelper.bucketCount(timeframe, bounds.startMillis, timeZone)
        val grouped = enriched.groupBy { item ->
            TimePeriodHelper.bucketIndexFor(timeframe, item.entry.startTimestampMillis, bounds.startMillis, timeZone)
        }
        val points = grouped.keys.sorted().flatMap { bucketIdx ->
            val items = grouped.getValue(bucketIdx)
            val x = bucketIdx.toFloat() / (bucketCount - 1)
            val shortLabel = TimePeriodHelper.bucketLabel(timeframe, bucketIdx, bounds.startMillis, timeZone, locale)
            val fullLabel = TimePeriodHelper.bucketFullLabel(timeframe, bucketIdx, bounds.startMillis, timeZone, locale)
            val parts = mutableListOf<ValueChartPoint>()
            val run = mutableListOf<Double>()

            fun flushNumbers() {
                if (run.isEmpty()) return
                val (value, tag) = when (aggregation) {
                    BucketAggregation.AVG -> run.average() to "Avg"
                    BucketAggregation.SUM -> run.sum() to "Sum"
                    BucketAggregation.LAST -> run.last() to "Latest"
                    BucketAggregation.RAW -> error("Raw data is never bucketed")
                }
                parts += ValueChartPoint(
                    xFraction = x,
                    value = value,
                    label = shortLabel,
                    detailTitle = "${NumberFormatter.formatValue(value)} ($tag)",
                    detailSubtitle = "$fullLabel · ${run.size} ${if (run.size == 1) "entry" else "entries"}",
                    count = run.size,
                )
                run.clear()
            }

            for ((entry) in items) {
                if (entry.value != null) {
                    run += entry.value
                } else {
                    flushNumbers()
                    parts += ValueChartPoint(
                        xFraction = x,
                        value = null,
                        label = shortLabel,
                        detailTitle = requireNotNull(entry.text),
                        detailSubtitle = "Start ${fullFmt.format(Date(entry.startTimestampMillis))}",
                        count = 1,
                    )
                }
            }
            flushNumbers()
            // Keep all parts within this bucket, leaving neighbouring buckets in place.
            if (parts.size == 1) parts else {
                val radius = 0.42f / (bucketCount - 1)
                val left = (x - radius).coerceAtLeast(0f)
                val right = (x + radius).coerceAtMost(1f)
                parts.mapIndexed { index, point ->
                    point.copy(xFraction = left + (right - left) * index / parts.lastIndex)
                }
            }
        }

        val tickIndices = when (timeframe) {
            Timeframe.WEEK -> (0 until bucketCount).toList()
            Timeframe.MONTH -> listOf(0, 7, 14, 21, bucketCount - 1).distinct().filter { it < bucketCount }
            Timeframe.YEAR -> listOf(0, 2, 4, 6, 8, 10, 11)
            Timeframe.DAY -> emptyList()
        }
        val ticks = tickIndices.map { idx ->
            val x = if (bucketCount <= 1) 0.5f else idx.toFloat() / (bucketCount - 1).toFloat()
            x to TimePeriodHelper.bucketLabel(timeframe, idx, bounds.startMillis, timeZone, locale)
        }
        return points to ticks
    }

    private fun buildRateSeries(
        enriched: List<EnrichedLogEntry>,
        timeFmt: SimpleDateFormat,
        fullFmt: SimpleDateFormat,
    ): Pair<List<RateChartPoint>, List<Pair<Float, String>>> {
        if (enriched.isEmpty()) return emptyList<RateChartPoint>() to emptyList()

        val minT = enriched.first().entry.startTimestampMillis
        val maxT = enriched.last().entry.startTimestampMillis
        val span = (maxT - minT).coerceAtLeast(0L)

        val points = enriched.mapIndexed { idx, item ->
            val x = when {
                enriched.size == 1 -> 0.5f
                span == 0L -> idx.toFloat() / (enriched.size - 1).coerceAtLeast(1)
                else -> ((item.entry.startTimestampMillis - minT).toDouble() / span.toDouble()).toFloat()
            }
            val label = timeFmt.format(Date(item.entry.startTimestampMillis))
            val timestampStr = fullFmt.format(Date(item.entry.startTimestampMillis))
            val (title, subtitle) = when (val status = item.rateStatus) {
                RateStatus.Text -> requireNotNull(item.entry.text) to "Start $timestampStr"
                RateStatus.Baseline -> {
                    "Baseline" to "Value ${NumberFormatter.formatValue(requireNotNull(item.entry.value))} at $timestampStr"
                }
                is RateStatus.InvalidInterval -> {
                    "Skipped (Δt ≤ 0 min)" to "Δv ${NumberFormatter.formatSigned(item.deltaValue ?: 0.0)} · Δt ${status.elapsedMillis} ms"
                }
                is RateStatus.Valid -> {
                    NumberFormatter.formatRate(status.ratePerMinute) to
                        "Δv ${NumberFormatter.formatSigned(status.deltaValue)} over ${NumberFormatter.formatMinutes(status.elapsedMinutes)} · $timestampStr"
                }
            }
            RateChartPoint(
                xFraction = x.coerceIn(0f, 1f),
                timestampMillis = item.entry.startTimestampMillis,
                value = item.entry.value,
                rateStatus = item.rateStatus,
                label = label,
                detailTitle = title,
                detailSubtitle = subtitle,
            )
        }
        val ticks = buildRateTimeTicks(points)
        return points to ticks
    }

    private fun buildRawTimeTicks(points: List<ValueChartPoint>): List<Pair<Float, String>> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return listOf(points.first().xFraction to points.first().label)
        val indices = listOf(0, points.size / 2, points.lastIndex).distinct()
        return indices.map { points[it].xFraction to points[it].label }
    }

    private fun buildRateTimeTicks(points: List<RateChartPoint>): List<Pair<Float, String>> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return listOf(points.first().xFraction to points.first().label)
        val indices = listOf(0, points.size / 2, points.lastIndex).distinct()
        return indices.map { points[it].xFraction to points[it].label }
    }
}
