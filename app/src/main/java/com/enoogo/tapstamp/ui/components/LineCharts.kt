package com.enoogo.tapstamp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.NumberFormatter
import com.enoogo.tapstamp.domain.RateChartPoint
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.domain.ValueChartPoint
import com.enoogo.tapstamp.ui.LocalNumbers
import com.enoogo.tapstamp.ui.theme.LocalPulseChartColors
import com.enoogo.tapstamp.ui.theme.NumericCaptionStyle
import com.enoogo.tapstamp.ui.theme.NumericReadoutStyle
import kotlin.math.abs

@Composable
fun ValuesLineChartCard(
    points: List<ValueChartPoint>,
    xTicks: List<Pair<Float, String>>,
    timeframe: Timeframe,
    aggregation: BucketAggregation,
    onAggregationChange: (BucketAggregation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chartColors = LocalPulseChartColors.current
    val numbers = LocalNumbers.current
    val fractions = remember(points) { points.map { it.xFraction } }
    val notes = remember(points) { points.map { if (it.value == null) it.detailTitle else null } }
    val hasNotes = notes.any { it != null }
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }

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
                            imageVector = Icons.AutoMirrored.Rounded.ShowChart,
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
                val activePoint = points.getOrNull(selectedIdx) ?: points.last()
                SelectedPointBanner(
                    title = activePoint.detailTitle,
                    subtitle = activePoint.detailSubtitle,
                    selectedIndex = selectedIdx,
                    pointCount = if (hasNotes) points.size else 0,
                    onSelect = { selectedIdx = it },
                    accentColor = chartColors.valueLine,
                )

                val textMeasurer = rememberTextMeasurer()
                val (minY, maxY) = remember(points) {
                    computeNumericRange(points.mapNotNull { it.value }, includeZeroIfNear = false)
                }
                val axisWidth = rememberAxisWidth(numbers, minY, maxY, textMeasurer, 56)
                val surfaceDotBorder = MaterialTheme.colorScheme.surfaceContainerLow

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasNotes) 242.dp else 210.dp)
                        .testTag("values_line_canvas")
                        .semantics {
                            contentDescription = "Recorded values line chart with ${points.size} points. Selected: ${activePoint.detailTitle}"
                        }
                        .pointerInput(points, axisWidth) {
                            detectTapGestures { offset ->
                                selectedIdx = findNearestPointIndex(
                                    touchX = offset.x,
                                    width = size.width.toFloat() - 14.dp.toPx(),
                                    leftPad = axisWidth.coerceAtMost(size.width * 0.4f),
                                    fractions = fractions,
                                )
                            }
                        }
                        .pointerInput(points, axisWidth) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                selectedIdx = findNearestPointIndex(
                                    touchX = change.position.x,
                                    width = size.width.toFloat() - 14.dp.toPx(),
                                    leftPad = axisWidth.coerceAtMost(size.width * 0.4f),
                                    fractions = fractions,
                                )
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val leftPad = axisWidth.coerceAtMost(size.width * 0.4f)
                        val rightPad = 14.dp.toPx()
                        val topPad = if (hasNotes) 32.dp.toPx() + 16.sp.toPx() else 14.dp.toPx()
                        val bottomPad = 26.dp.toPx()
                        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        if (hasNotes) {
                            drawNoteLabels(
                                fractions, notes, selectedIdx, leftPad, plotW, topPad,
                                chartColors.valueLine, textMeasurer,
                            )
                        }
                        if (points.any { it.value != null }) drawHorizontalGridAndYAxis(
                            numbers = numbers,
                            minY = minY,
                            maxY = maxY,
                            leftPad = leftPad,
                            topPad = topPad,
                            plotW = plotW,
                            plotH = plotH,
                            gridColor = chartColors.gridLine,
                            labelColor = chartColors.axisText,
                            textMeasurer = textMeasurer,
                        )

                        drawXAxisTicks(
                            ticks = xTicks,
                            leftPad = leftPad,
                            plotW = plotW,
                            baselineY = topPad + plotH + 6.dp.toPx(),
                            labelColor = chartColors.axisText,
                            textMeasurer = textMeasurer,
                        )

                        val coords = points.map { pt ->
                            val value = pt.value ?: return@map null
                            val x = leftPad + pt.xFraction * plotW
                            val yNorm = ((value - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f)
                            Offset(x, topPad + plotH * (1f - yNorm))
                        }
                        drawSeries(coords, topPad, topPad + plotH, topPad + plotH,
                            chartColors.valueLine, chartColors.valueFillTop)
                        if (coords.size == 1 && !hasNotes) {
                            val only = requireNotNull(coords.first())
                            drawLine(
                                color = chartColors.valueLine.copy(alpha = 0.35f),
                                start = Offset(leftPad, only.y),
                                end = Offset(leftPad + plotW, only.y),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                            )
                        }

                        coords.forEachIndexed { idx, center ->
                            if (center == null) return@forEachIndexed
                            val isSelected = idx == selectedIdx
                            if (isSelected) {
                                drawLine(
                                    color = chartColors.valueLine.copy(alpha = 0.35f),
                                    start = Offset(center.x, topPad),
                                    end = Offset(center.x, topPad + plotH),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                                )
                                drawCircle(
                                    color = chartColors.valueLine.copy(alpha = 0.22f),
                                    radius = 10.dp.toPx(),
                                    center = center,
                                )
                            }
                            drawCircle(
                                color = surfaceDotBorder,
                                radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
                                center = center,
                            )
                            drawCircle(
                                color = chartColors.valueLine,
                                radius = if (isSelected) 4.2.dp.toPx() else 3.dp.toPx(),
                                center = center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RateOfChangeChartCard(
    points: List<RateChartPoint>,
    xTicks: List<Pair<Float, String>>,
    modifier: Modifier = Modifier,
) {
    val chartColors = LocalPulseChartColors.current
    val numbers = LocalNumbers.current
    val validRates = remember(points) {
        points.mapNotNull { (it.rateStatus as? RateStatus.Valid)?.ratePerMinute }
    }
    val hasInvalidIntervals = remember(points) {
        points.any { it.rateStatus is RateStatus.InvalidInterval }
    }
    val fractions = remember(points) { points.map { it.xFraction } }
    val notes = remember(points) { points.map { if (it.value == null) it.detailTitle else null } }
    val hasNotes = notes.any { it != null }
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }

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
                            imageVector = Icons.Rounded.Speed,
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
                LegendPill(
                    color = chartColors.rateLine,
                    filled = true,
                    text = "Valid rate (${validRates.size})",
                )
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
                val activePoint = points.getOrNull(selectedIdx) ?: points.last()
                val activeAccent = when (val st = activePoint.rateStatus) {
                    RateStatus.Text -> chartColors.valueLine
                    is RateStatus.Baseline -> chartColors.baselineBadge
                    is RateStatus.InvalidInterval -> chartColors.negativeRate
                    is RateStatus.Valid -> if (st.ratePerMinute < 0.0) chartColors.negativeRate else chartColors.rateLine
                }

                SelectedPointBanner(
                    title = activePoint.detailTitle,
                    subtitle = activePoint.detailSubtitle,
                    selectedIndex = selectedIdx,
                    pointCount = if (hasNotes) points.size else 0,
                    onSelect = { selectedIdx = it },
                    accentColor = activeAccent,
                )

                val textMeasurer = rememberTextMeasurer()
                val (minY, maxY) = remember(points) {
                    computeNumericRange(validRates.ifEmpty { listOf(0.0) }, includeZeroIfNear = true)
                }
                val axisWidth = rememberAxisWidth(numbers, minY, maxY, textMeasurer, 60)
                val surfaceDotBorder = MaterialTheme.colorScheme.surfaceContainerLow

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasNotes) 242.dp else 210.dp)
                        .testTag("rate_line_canvas")
                        .semantics {
                            contentDescription = "Rate of change line chart with ${validRates.size} computed intervals. Selected: ${activePoint.detailTitle}"
                        }
                        .pointerInput(points, axisWidth) {
                            detectTapGestures { offset ->
                                selectedIdx = findNearestPointIndex(
                                    touchX = offset.x,
                                    width = size.width.toFloat() - 14.dp.toPx(),
                                    leftPad = axisWidth.coerceAtMost(size.width * 0.4f),
                                    fractions = fractions,
                                )
                            }
                        }
                        .pointerInput(points, axisWidth) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                selectedIdx = findNearestPointIndex(
                                    touchX = change.position.x,
                                    width = size.width.toFloat() - 14.dp.toPx(),
                                    leftPad = axisWidth.coerceAtMost(size.width * 0.4f),
                                    fractions = fractions,
                                )
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val leftPad = axisWidth.coerceAtMost(size.width * 0.4f)
                        val rightPad = 14.dp.toPx()
                        val topPad = if (hasNotes) 32.dp.toPx() + 16.sp.toPx() else 14.dp.toPx()
                        val bottomPad = 26.dp.toPx()
                        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        if (hasNotes) {
                            drawNoteLabels(
                                fractions, notes, selectedIdx, leftPad, plotW, topPad,
                                chartColors.valueLine, textMeasurer,
                            )
                        }
                        if (points.any { it.value != null }) drawHorizontalGridAndYAxis(
                            numbers = numbers,
                            minY = minY,
                            maxY = maxY,
                            leftPad = leftPad,
                            topPad = topPad,
                            plotW = plotW,
                            plotH = plotH,
                            gridColor = chartColors.gridLine,
                            labelColor = chartColors.axisText,
                            textMeasurer = textMeasurer,
                        )

                        drawXAxisTicks(
                            ticks = xTicks,
                            leftPad = leftPad,
                            plotW = plotW,
                            baselineY = topPad + plotH + 6.dp.toPx(),
                            labelColor = chartColors.axisText,
                            textMeasurer = textMeasurer,
                        )

                        // Draw zero reference line
                        val zeroY = if (0.0 in minY..maxY) {
                            val yNorm = ((0.0 - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f)
                            topPad + plotH * (1f - yNorm)
                        } else {
                            topPad + plotH / 2f
                        }

                        if (points.any { it.value != null } && 0.0 in minY..maxY) {
                            drawLine(
                                color = chartColors.zeroLine,
                                start = Offset(leftPad, zeroY),
                                end = Offset(leftPad + plotW, zeroY),
                                strokeWidth = 1.4.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
                            )
                        }

                        val coords = points.map { pt ->
                            val rate = (pt.rateStatus as? RateStatus.Valid)?.ratePerMinute ?: return@map null
                            val x = leftPad + pt.xFraction * plotW
                            val yNorm = ((rate - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f)
                            Offset(x, topPad + plotH * (1f - yNorm))
                        }
                        drawSeries(coords, topPad, topPad + plotH, zeroY,
                            chartColors.rateLine, chartColors.rateFillTop)
                        points.forEachIndexed { idx, pt ->
                            if (pt.rateStatus == RateStatus.Text) return@forEachIndexed
                            val center = coords[idx] ?: Offset(leftPad + pt.xFraction * plotW, zeroY)
                            val isSelected = idx == selectedIdx
                            if (isSelected) {
                                drawLine(
                                    color = activeAccent.copy(alpha = 0.35f),
                                    start = Offset(center.x, topPad),
                                    end = Offset(center.x, topPad + plotH),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                                )
                                drawCircle(
                                    color = activeAccent.copy(alpha = 0.22f),
                                    radius = 10.dp.toPx(),
                                    center = center,
                                )
                            }

                            when (val st = pt.rateStatus) {
                                RateStatus.Text -> Unit
                                is RateStatus.Baseline -> {
                                    // Hollow marker on baseline
                                    drawCircle(
                                        color = surfaceDotBorder,
                                        radius = if (isSelected) 5.5.dp.toPx() else 4.2.dp.toPx(),
                                        center = center,
                                    )
                                    drawCircle(
                                        color = chartColors.baselineBadge,
                                        radius = if (isSelected) 5.5.dp.toPx() else 4.2.dp.toPx(),
                                        center = center,
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                                is RateStatus.InvalidInterval -> {
                                    // Hollow warning ring for Δt <= 0
                                    drawCircle(
                                        color = surfaceDotBorder,
                                        radius = if (isSelected) 5.5.dp.toPx() else 4.2.dp.toPx(),
                                        center = center,
                                    )
                                    drawCircle(
                                        color = chartColors.negativeRate,
                                        radius = if (isSelected) 5.5.dp.toPx() else 4.2.dp.toPx(),
                                        center = center,
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                                is RateStatus.Valid -> {
                                    val nodeColor = if (st.ratePerMinute < 0.0) {
                                        chartColors.negativeRate
                                    } else {
                                        chartColors.rateLine
                                    }
                                    drawCircle(
                                        color = surfaceDotBorder,
                                        radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
                                        center = center,
                                    )
                                    drawCircle(
                                        color = nodeColor,
                                        radius = if (isSelected) 4.2.dp.toPx() else 3.dp.toPx(),
                                        center = center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
            text = { Text(description) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun SelectedPointBanner(
    title: String,
    subtitle: String,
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
            }
            // Also reach points with identical or very closely spaced timestamps.
            if (pointCount > 1) {
                Row {
                    IconButton(onClick = { onSelect(selectedIndex - 1) }, enabled = selectedIndex > 0) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous_point))
                    }
                    IconButton(onClick = { onSelect(selectedIndex + 1) }, enabled = selectedIndex < pointCount - 1) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next_point))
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
                imageVector = Icons.Rounded.Timeline,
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
    color: Color,
    measurer: TextMeasurer,
) {
    val xs = fractions.map { leftPad + it * plotW }
    val style = NumericCaptionStyle.copy(color = color, fontSize = 12.sp)
    val gap = 2.dp.toPx()
    val height = topPad - 20.dp.toPx()
    notes.forEachIndexed { index, text ->
        if (text == null) return@forEachIndexed
        val x = xs[index]
        val (left, right) = noteBounds(xs, index, size.width)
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

private fun findNearestPointIndex(
    touchX: Float,
    width: Float,
    leftPad: Float,
    fractions: List<Float>,
): Int {
    if (fractions.isEmpty()) return -1
    val touchFraction = ((touchX - leftPad) / (width - leftPad).coerceAtLeast(1f)).coerceIn(0f, 1f)
    var bestIdx = 0
    var bestDist = Float.MAX_VALUE
    fractions.forEachIndexed { idx, frac ->
        val dist = abs(frac - touchFraction)
        if (dist < bestDist) {
            bestDist = dist
            bestIdx = idx
        }
    }
    return bestIdx
}
