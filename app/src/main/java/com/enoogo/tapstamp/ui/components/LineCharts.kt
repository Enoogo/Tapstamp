package com.enoogo.tapstamp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.NumberFormatter
import com.enoogo.tapstamp.domain.RateChartPoint
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.domain.ValueChartPoint
import com.enoogo.tapstamp.ui.ChartCategory
import com.enoogo.tapstamp.ui.LocalNumbers
import com.enoogo.tapstamp.ui.theme.LocalPulseChartColors
import com.enoogo.tapstamp.ui.theme.NumericCaptionStyle
import com.enoogo.tapstamp.ui.theme.NumericReadoutStyle
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ValuesLineChartCard(
    points: List<ValueChartPoint>,
    xTicks: List<Pair<Float, String>>,
    categories: Map<Long, ChartCategory>,
    timeframe: Timeframe,
    aggregation: BucketAggregation,
    onJump: (Long) -> Unit,
    onAggregationChange: (BucketAggregation) -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("values_chart_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_show_chart),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp),
                        )
                    }
                    val description = if (timeframe == Timeframe.DAY) {
                        "Chronological readings"
                    } else when (aggregation) {
                        BucketAggregation.AVG -> "Bucket average"
                        BucketAggregation.SUM -> "Bucket sum"
                        BucketAggregation.LAST -> "Latest per bucket"
                        BucketAggregation.RAW -> "All readings"
                    }
                    ChartHeading(stringResource(R.string.chart_values_title), description, "values_info")
                }
            }

            if (timeframe != Timeframe.DAY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val modes = listOf(
                        BucketAggregation.AVG to stringResource(R.string.aggregation_avg),
                        BucketAggregation.SUM to stringResource(R.string.aggregation_sum),
                        BucketAggregation.LAST to stringResource(R.string.aggregation_last),
                        BucketAggregation.RAW to stringResource(R.string.aggregation_raw),
                    )
                    modes.forEach { (mode, label) ->
                        FilterChip(
                            selected = aggregation == mode,
                            onClick = { onAggregationChange(mode) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("agg_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            if (points.isEmpty()) {
                ChartEmptyPlaceholder(
                    message = "No values recorded in this timeframe yet.",
                )
            } else {
                val range = remember(points) {
                    computeNumericRange(points.mapNotNull { it.value }, includeZeroIfNear = false)
                }
                val series = remember(points) {
                    points.map { point ->
                        PlotPoint(point.xFraction, point.value?.let { heightFraction(it, range) },
                            point.categoryId, point.detailTitle, point.detailSubtitle, point.label,
                            entryId = point.entryId, note = point.note)
                    }
                }
                InteractivePlot(series, xTicks, range, categories,
                    "Recorded values line chart with ${points.size} points", onJump)
            }
        }
    }
}

@Composable
fun RateOfChangeChartCard(
    points: List<RateChartPoint>,
    xTicks: List<Pair<Float, String>>,
    categories: Map<Long, ChartCategory>,
    modifier: Modifier = Modifier,
) {
    val chartColors = LocalPulseChartColors.current
    val validRates = remember(points) {
        points.mapNotNull { (it.rateStatus as? RateStatus.Valid)?.ratePerMinute }
    }
    val hasInvalidIntervals = remember(points) {
        points.any { it.rateStatus is RateStatus.InvalidInterval }
    }
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rate_chart_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_speed),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp),
                        )
                    }
                    ChartHeading(
                        stringResource(R.string.chart_rate_title),
                        "Δvalue / Δminutes between consecutive start timestamps",
                        "rate_info",
                    )
                }
            }

            // Legend pills explaining Baseline & Invalid-interval handling
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (categories.size == 1) {
                    LegendPill(chartColors.rateLine, true, "Valid rate (${validRates.size})")
                }
                if (points.any { it.rateStatus == RateStatus.Baseline }) {
                    LegendPill(
                        color = chartColors.baselineBadge,
                        filled = false,
                        text = stringResource(R.string.rate_baseline_label),
                    )
                }
                if (hasInvalidIntervals) {
                    LegendPill(
                        color = chartColors.negativeRate,
                        filled = false,
                        text = stringResource(R.string.rate_invalid_interval_label),
                    )
                }
            }

            if (points.isEmpty()) {
                ChartEmptyPlaceholder(
                    message = "Log at least two readings with elapsed time to plot growth per minute.",
                )
            } else {
                val range = remember(validRates) {
                    computeNumericRange(validRates.ifEmpty { listOf(0.0) }, includeZeroIfNear = true)
                }
                val series = remember(points) {
                    points.map { point ->
                        val value = when (val status = point.rateStatus) {
                            RateStatus.Text -> null
                            is RateStatus.Valid -> status.ratePerMinute
                            else -> 0.0
                        }
                        PlotPoint(point.xFraction, value?.let { heightFraction(it, range) },
                            point.categoryId, point.detailTitle, point.detailSubtitle, point.label, point.rateStatus)
                    }
                }
                InteractivePlot(series, xTicks, range, categories,
                    "Rate of change line chart with ${validRates.size} computed intervals")
            }
        }
    }
}

internal data class PlotPoint(
    val x: Float,
    val y: Float?,
    val categoryId: Long,
    val title: String,
    val subtitle: String,
    val label: String,
    val status: RateStatus? = null,
    val entryId: Long? = null,
    val note: String? = null,
) {
    val hollow get() = status == RateStatus.Baseline || status is RateStatus.InvalidInterval
}

private fun heightFraction(value: Double, range: Pair<Double, Double>): Float =
    1f - ((value - range.first) / (range.second - range.first)).toFloat().coerceIn(0f, 1f)

@Composable
private fun InteractivePlot(
    points: List<PlotPoint>,
    ticks: List<Pair<Float, String>>,
    range: Pair<Double, Double>,
    categories: Map<Long, ChartCategory>,
    description: String,
    onJump: ((Long) -> Unit)? = null,
) {
    val rates = onJump == null
    val colors = LocalPulseChartColors.current
    val line = if (rates) colors.rateLine else colors.valueLine
    val fill = if (rates) colors.rateFillTop else colors.valueFillTop
    val multi = categories.size > 1
    fun lineColor(id: Long) = if (multi) categories[id]?.color ?: line else line
    fun markerColor(point: PlotPoint): Color {
        if (multi) return lineColor(point.categoryId)
        return when (val status = point.status) {
            RateStatus.Baseline -> colors.baselineBadge
            is RateStatus.InvalidInterval -> colors.negativeRate
            is RateStatus.Valid -> if (status.ratePerMinute < 0) colors.negativeRate else line
            else -> line
        }
    }
    val groups = remember(points) { points.indices.groupBy { points[it].categoryId } }
    val notes = remember(points) { points.map { if (it.y == null) it.title else null } }
    val hasNotes = notes.any { it != null }
    // Restoring a LazyColumn item must not apply the old zoom to a different dataset.
    val dataKey = remember(points) { points.hashCode() }
    val selection = androidx.compose.runtime.key(dataKey) {
        rememberSaveable(saver = ChartSelection.Saver) { ChartSelection(points.lastIndex) }
    }
    val selected = selection.selected.coerceIn(points.indices)
    val active = points[selected]
    if (multi) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.values.forEach { LegendPill(it.color, true, it.name) }
        }
    }
    SelectedPointBanner(
        title = active.title,
        subtitle = active.subtitle,
        note = active.note,
        category = if (multi) categories[active.categoryId]?.name else null,
        selectedIndex = selected,
        pointCount = points.size,
        onSelect = {
            selection.selected = it
            selection.window = selection.window.reveal(points[it].x)
        },
        accentColor = markerColor(active),
        onJump = if (onJump != null && active.entryId != null) ({ onJump(active.entryId) }) else null,
    )

    val numbers = LocalNumbers.current
    val measurer = rememberTextMeasurer()
    val (minY, maxY) = range
    val axis = rememberAxisWidth(numbers, minY, maxY, measurer, if (rates) 60 else 56)
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val hasValues = points.any { it.y != null }
    val zero = if (rates) heightFraction(0.0, range) else 1f
    val tag = if (rates) "rate_line_canvas" else "values_line_canvas"
    Canvas(
        Modifier.fillMaxWidth().height(if (hasNotes) 242.dp else 210.dp)
            .testTag(tag)
            .semantics {
                contentDescription = "$description. Selected: ${active.title}"
                stateDescription = "Zoom ${(selection.window.scale * 100).roundToInt()}%"
            }
            .chartGestures(selection, axis, points, hasNotes),
    ) {
        val plot = PlotArea(size.toIntSize(), this, axis, hasNotes)
        val window = selection.window
        val xs = points.map { window.screen(it.x) }
        val coords = points.mapIndexed { i, p -> plot.at(xs[i], p.y) }
        val bottom = plot.top + plot.height
        val baseline = plot.at(0f, zero).y
        if (hasNotes) {
            drawNoteLabels(xs, notes, selected, plot.left, plot.width, plot.top,
                { markerColor(points[it]) }, measurer)
        }
        if (hasValues) {
            drawHorizontalGridAndYAxis(numbers, minY, maxY, plot.left, plot.top, plot.width, plot.height,
                colors.gridLine, colors.axisText, measurer)
        }
        // A zoomed window may contain none of the original three time ticks.
        val shownTicks = if (window.scale == 1f) ticks else {
            val visible = points.indices.filter { xs[it] in 0f..1f }
            if (visible.isEmpty()) emptyList() else listOf(visible.first(), visible[visible.size / 2], visible.last())
                .distinct().map { xs[it] to points[it].label }
        }
        drawXAxisTicks(shownTicks, plot.left, plot.width, bottom + 6.dp.toPx(), colors.axisText, measurer)

        if (hasValues && (rates || points.size == 1)) {
            val y = if (rates) baseline else coords.first().y
            drawLine(if (rates) colors.zeroLine else line.copy(alpha = 0.35f),
                Offset(plot.left, y), Offset(plot.left + plot.width, y), 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
        }
        clipRect(left = plot.left, right = plot.left + plot.width) {
            for ((id, indices) in groups) {
                val path = indices.map { i ->
                    coords[i].takeUnless { points[i].hollow || points[i].y == null }
                }
                val stroke = lineColor(id)
                drawSeries(path, plot.top, bottom, baseline, stroke, if (multi) stroke.copy(alpha = 0.09f) else fill)
            }
        }
        fun drawMarker(i: Int) {
            if (xs[i] !in -0.0001f..1.0001f) return
            val point = points[i]
            val center = coords[i]
            val accent = markerColor(point)
            val chosen = i == selected
            if (chosen) {
                drawLine(accent.copy(alpha = 0.55f), Offset(center.x, plot.top), Offset(center.x, bottom),
                    1.3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            if (point.y == null) return
            if (chosen) drawCircle(accent.copy(alpha = 0.22f), 10.dp.toPx(), center)
            val radius = if (chosen) 6.dp.toPx() else 4.5.dp.toPx()
            drawCircle(surface, radius, center)
            if (point.hollow) drawCircle(accent, radius, center, style = Stroke(width = 2.dp.toPx()))
            else drawCircle(accent, radius - 1.5.dp.toPx(), center)
        }
        for (i in points.indices) if (i != selected) drawMarker(i)
        drawMarker(selected)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ChartHeading(title: String, description: String, tag: String) {
    var showInfo by remember { mutableStateOf(false) }
    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    IconButton(onClick = { showInfo = true }, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(R.drawable.ic_info), "About $title", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            icon = { Icon(painterResource(R.drawable.ic_info), null) },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(description)
                    Text("Pinch to zoom horizontally. Swipe to pan. Tap a point to inspect it, then drag from that point to change the selection.")
                    if (tag == "values_info") Text("The down arrow jumps to the entry. For a group, it opens the most recent entry in that group.")
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun SelectedPointBanner(
    title: String,
    subtitle: String,
    note: String?,
    category: String?,
    onJump: (() -> Unit)?,
    selectedIndex: Int,
    pointCount: Int,
    onSelect: (Int) -> Unit,
    accentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Column(modifier = Modifier.weight(1f)) {
                    if (category != null) Text(category, color = accentColor, style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = title,
                        style = NumericReadoutStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (LocalNumbers.current.wrap) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = NumericCaptionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (LocalNumbers.current.wrap) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    note?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = "Note: $it",
                            style = NumericCaptionStyle,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = if (LocalNumbers.current.wrap) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onJump != null) {
                    IconButton(onClick = onJump, modifier = Modifier.testTag("jump_to_entry")) {
                        Icon(painterResource(R.drawable.ic_arrow_downward), "Jump to logged entry",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            // Keep the full width for the reading and timestamp on narrow screens.
            if (pointCount > 1) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = { onSelect(selectedIndex - 1) }, enabled = selectedIndex > 0) {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_left), stringResource(R.string.previous_point))
                    }
                    Text("${selectedIndex + 1} / $pointCount", style = NumericCaptionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { onSelect(selectedIndex + 1) }, enabled = selectedIndex < pointCount - 1) {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_right), stringResource(R.string.next_point))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendPill(
    color: Color,
    filled: Boolean,
    text: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Canvas(modifier = Modifier.size(8.dp)) {
                if (filled) {
                    drawCircle(color = color)
                } else {
                    drawCircle(color = color, style = Stroke(width = 1.8.dp.toPx()))
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChartEmptyPlaceholder(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_timeline),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(30.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Null coordinates split both the stroke and its fill, including consecutive gaps.
internal fun <T : Any> contiguousRuns(points: List<T?>): List<List<T>> = buildList {
    var start = 0
    for (i in 0..points.size) {
        if (points.getOrNull(i) != null) continue
        if (start < i) add(points.subList(start, i).requireNoNulls())
        start = i + 1
    }
}

private fun DrawScope.drawSeries(
    coords: List<Offset?>,
    top: Float,
    bottom: Float,
    baseline: Float,
    line: Color,
    fill: Color,
) {
    val gradient = Brush.verticalGradient(listOf(fill, fill.copy(alpha = 0f)), startY = top, endY = bottom)
    val stroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (run in contiguousRuns(coords)) {
        if (run.size < 2) continue
        val path = Path().apply {
            moveTo(run.first().x, run.first().y)
            for (i in 1..run.lastIndex) lineTo(run[i].x, run[i].y)
        }
        val area = Path().apply {
            addPath(path)
            lineTo(run.last().x, baseline)
            lineTo(run.first().x, baseline)
            close()
        }
        drawPath(area, brush = gradient)
        drawPath(path, color = line, style = stroke)
    }
}

// A note owns at most the space between the two adjacent time midpoints.
internal fun noteBounds(xs: List<Float>, index: Int, width: Float): Pair<Float, Float> {
    val x = xs[index]
    val left = if (index == 0) 0f else (xs[index - 1] + x) / 2
    val right = if (index == xs.lastIndex) width else (x + xs[index + 1]) / 2
    return left to right
}

private fun DrawScope.drawNoteLabels(
    fractions: List<Float>,
    notes: List<String?>,
    selected: Int,
    leftPad: Float,
    plotW: Float,
    topPad: Float,
    pointColor: (Int) -> Color,
    measurer: TextMeasurer,
) {
    val xs = fractions.map { leftPad + it * plotW }
    val gap = 2.dp.toPx()
    val height = topPad - 20.dp.toPx()
    notes.forEachIndexed { index, text ->
        if (text == null) return@forEachIndexed
        val x = xs[index]
        if (fractions[index] !in -0.0001f..1.0001f) return@forEachIndexed
        val color = pointColor(index)
        val style = NumericCaptionStyle.copy(color = color, fontSize = 12.sp)
        val (l, r) = noteBounds(xs, index, size.width)
        val left = l.coerceAtLeast(0f)
        val right = r.coerceAtMost(size.width)
        val width = (right - left - 2 * gap).coerceAtMost(124.dp.toPx())
        val active = index == selected
        // A small time tick remains visible even when a glyph cannot fit.
        drawLine(
            color = color.copy(alpha = if (active) 1f else 0.65f),
            start = Offset(x, height + gap),
            end = Offset(x, topPad - 9.dp.toPx()),
            strokeWidth = if (active) 2.dp.toPx() else 1.dp.toPx(),
        )
        if (width < 12.sp.toPx()) return@forEachIndexed
        val pad = minOf(6.dp.toPx(), (width - 12.sp.toPx()) / 2)
        val label = measurer.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            maxLines = 1,
            constraints = Constraints(maxWidth = (width - 2 * pad).toInt()),
        )
        val boxW = (label.size.width + 2 * pad).coerceAtMost(width)
        val boxX = (x - boxW / 2).coerceIn(left + gap, (right - gap - boxW).coerceAtLeast(left + gap))
        clipRect(boxX, 0f, boxX + boxW, height) {
            drawRoundRect(
                color.copy(alpha = if (active) 0.2f else 0.1f),
                topLeft = Offset(boxX, 0f),
                size = Size(boxW, height),
                cornerRadius = CornerRadius(7.dp.toPx()),
            )
            drawText(label, topLeft = Offset(boxX + pad, (height - label.size.height) / 2))
        }
    }
}

@Composable
private fun rememberAxisWidth(
    numbers: NumberFormatter,
    minY: Double,
    maxY: Double,
    textMeasurer: TextMeasurer,
    minWidth: Int,
): Float {
    val density = LocalDensity.current
    return remember(numbers, minY, maxY, textMeasurer, density) {
        with(density) {
            val normal = minWidth.dp.toPx()
            if (numbers.scientific) normal else {
                val longest = (0..4).maxOf { i ->
                    val label = numbers.plainLabel(maxY - (maxY - minY) * i / 4)
                    textMeasurer.measure(label, NumericCaptionStyle.copy(fontSize = 10.sp)).size.width
                }
                (longest + 8.dp.toPx()).coerceIn(normal, 108.dp.toPx())
            }
        }
    }
}

private fun computeNumericRange(
    values: List<Double>,
    includeZeroIfNear: Boolean,
): Pair<Double, Double> {
    if (values.isEmpty()) return 0.0 to 1.0
    var minVal = values.min()
    var maxVal = values.max()
    if (includeZeroIfNear) {
        minVal = minOf(minVal, 0.0)
        maxVal = maxOf(maxVal, 0.0)
    }
    val span = maxVal - minVal
    return if (span < 1e-9) {
        val pad = if (abs(minVal) < 1e-9) 1.0 else abs(minVal) * 0.2
        (minVal - pad) to (maxVal + pad)
    } else {
        val pad = span * 0.14
        (minVal - pad) to (maxVal + pad)
    }
}

private fun DrawScope.drawHorizontalGridAndYAxis(
    numbers: NumberFormatter,
    minY: Double,
    maxY: Double,
    leftPad: Float,
    topPad: Float,
    plotW: Float,
    plotH: Float,
    gridColor: Color,
    labelColor: Color,
    textMeasurer: TextMeasurer,
) {
    val steps = 4
    val tickStyle = NumericCaptionStyle.copy(color = labelColor)
    val maxWidth = (leftPad - 6.dp.toPx()).coerceAtLeast(1f)
    val small = tickStyle.copy(fontSize = 10.sp)
    val available = maxWidth.toInt().coerceAtLeast(1)
    // Use consistent precision across the whole axis, with a shorter decimal before an exponent.
    val ticks = (0..steps).map { maxY - (maxY - minY) * (it.toDouble() / steps) }
    fun fits(labels: List<String>) = labels.all { textMeasurer.measure(it, small).size.width <= available }
    var labels = ticks.map { numbers.plainLabel(it) }
    if (!fits(labels)) {
        val shorter = ticks.map { numbers.plainLabel(it, places = 2) }
        if (shorter.distinct().size == labels.distinct().size) labels = shorter
        if (numbers.scientific && !fits(labels)) {
            for (digits in 4 downTo 2) {
                val exponents = ticks.map { numbers.exponent(it, digits = digits) }
                if (fits(exponents)) {
                    labels = exponents
                    break
                }
            }
        }
    }
    for (i in 0..steps) {
        val fraction = i.toFloat() / steps.toFloat()
        val y = topPad + plotH * fraction
        drawLine(
            color = gridColor,
            start = Offset(leftPad, y),
            end = Offset(leftPad + plotW, y),
            strokeWidth = 1.dp.toPx(),
        )
        val label = labels[i]
        val measured = textMeasurer.measure(
            label, style = if (textMeasurer.measure(label, tickStyle).size.width > available) small else tickStyle,
            constraints = Constraints(maxWidth = available),
            maxLines = if (numbers.wrap) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
        val textX = (leftPad - 6.dp.toPx() - measured.size.width).coerceAtLeast(0f)
        val textY = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(textX, textY),
        )
    }
}

private fun DrawScope.drawXAxisTicks(
    ticks: List<Pair<Float, String>>,
    leftPad: Float,
    plotW: Float,
    baselineY: Float,
    labelColor: Color,
    textMeasurer: TextMeasurer,
) {
    val tickStyle = NumericCaptionStyle.copy(color = labelColor)
    var lastRightEdge = Float.NEGATIVE_INFINITY
    ticks.forEach { (fraction, label) ->
        val measured = textMeasurer.measure(
            text = label,
            style = tickStyle,
            maxLines = 1,
        )
        val rawX = leftPad + fraction * plotW - measured.size.width / 2f
        val clampedX = rawX.coerceIn(leftPad, (leftPad + plotW - measured.size.width).coerceAtLeast(leftPad))
        if (clampedX >= lastRightEdge + 6.dp.toPx()) {
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(clampedX, baselineY),
            )
            lastRightEdge = clampedX + measured.size.width
        }
    }
}
