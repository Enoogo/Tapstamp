package com.enoogo.tapstamp.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// left is the data fraction visible at the left edge, before applying scale.
internal data class ChartWindow(val scale: Float = 1f, val left: Float = 0f) {
    fun screen(x: Float) = (x - left) * scale

    fun pan(distance: Float) = copy(left = (left - distance / scale).coerceIn(0f, 1f - 1f / scale))

    fun zoom(anchor: Float, factor: Float): ChartWindow {
        val next = (scale * factor).coerceIn(1f, 128f)
        val start = left + anchor / scale - anchor / next
        return ChartWindow(next, start.coerceIn(0f, 1f - 1f / next))
    }

    fun reveal(x: Float) = if (screen(x) in 0f..1f) this else pan(0.5f - screen(x))
}

internal class ChartSelection(index: Int, initial: ChartWindow = ChartWindow()) {
    var selected by mutableIntStateOf(index)
    var window by mutableStateOf(initial)

    companion object {
        val Saver = listSaver<ChartSelection, Number>(
            save = { listOf(it.selected, it.window.scale, it.window.left) },
            restore = { ChartSelection(it[0].toInt(), ChartWindow(it[1].toFloat(), it[2].toFloat())) },
        )
    }
}

// These coordinates are shared by drawing and hit testing. The Y axis never scrolls.
internal class PlotArea(size: IntSize, density: Density, axis: Float, notes: Boolean) {
    val left = axis.coerceAtMost(size.width * 0.4f)
    val top = with(density) { if (notes) 32.dp.toPx() + 16.sp.toPx() else 14.dp.toPx() }
    val width = (size.width - left - with(density) { 14.dp.toPx() }).coerceAtLeast(1f)
    val height = (size.height - top - with(density) { 26.dp.toPx() }).coerceAtLeast(1f)
    fun fraction(x: Float) = ((x - left) / width).coerceIn(0f, 1f)
    fun at(x: Float, y: Float?) = Offset(left + x * width, if (y == null) top / 2 else top + y * height)
}

internal fun Modifier.chartGestures(
    selection: ChartSelection,
    axis: Float,
    points: List<PlotPoint>,
    hasNotes: Boolean,
) = pointerInput(selection, axis, points) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val plot = PlotArea(size, this, axis, hasNotes)
        val radius = 22.dp.toPx()
        fun center(i: Int) = plot.at(selection.window.screen(points[i].x), points[i].y)
        fun visible(i: Int) = selection.window.screen(points[i].x) in -0.0001f..1.0001f
        fun pick(position: Offset, dragging: Boolean) {
            val candidates = points.indices.asSequence().filter(::visible)
            // A direct hit wins over an adjacent timestamp on a different line.
            val hit = if (dragging) null else candidates.minByOrNull { (center(it) - position).getDistanceSquared() }
                ?.takeIf { (center(it) - position).getDistance() <= radius }
            val nearest = hit ?: candidates.minWithOrNull(
                compareBy<Int> { abs(center(it).x - position.x) }
                    .thenBy { abs(center(it).y - position.y) },
            )
            if (nearest != null) selection.selected = nearest
        }

        val scrub = visible(selection.selected) &&
            (down.position - center(selection.selected)).getDistance() <= radius
        var dragging = false
        var pinched = false
        var startSpan = 0f
        var anchor = 0f
        var startWindow = selection.window
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val a = pressed[0].position
                val b = pressed[1].position
                val span = (a - b).getDistance().coerceAtLeast(1f)
                if (!pinched) {
                    // Capture once, even if only one finger moves afterwards.
                    startWindow = selection.window
                    startSpan = span
                    anchor = plot.fraction((a.x + b.x) / 2)
                    pinched = true
                }
                selection.window = startWindow.zoom(anchor, span / startSpan)
                event.changes.forEach { it.consume() }
                continue
            }
            if (pinched) {
                // Do not turn the last finger into a tap or pan.
                event.changes.forEach { it.consume() }
                if (pressed.isEmpty()) break
                continue
            }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed) break
            if (!change.pressed) {
                if (!dragging) pick(change.position, false)
                change.consume()
                break
            }
            val delta = change.position - down.position
            if (!dragging) {
                if (delta.getDistance() <= viewConfiguration.touchSlop) continue
                if (abs(delta.y) > abs(delta.x)) break
                dragging = true
            }
            change.consume()
            if (scrub) pick(change.position, true)
            else selection.window = startWindow.pan(delta.x / plot.width)
        }
    }
}
