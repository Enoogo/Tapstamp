package com.enoogo.tapstamp.ui

import androidx.compose.ui.graphics.Color
import com.enoogo.tapstamp.data.CategoryEntity

data class ChartCategory(val name: String, val color: Color)

internal fun buildChartCategories(selected: List<CategoryEntity>, dark: Boolean): Map<Long, ChartCategory> {
    // Space hues across the circle, keeping both charts and the list in sync.
    return selected.mapIndexed { index, category ->
        val hue = (185f + index * 137.508f) % 360f
        val color = Color.hsv(hue, if (dark) 0.54f else 0.84f, if (dark) 0.98f else 0.55f)
        category.id to ChartCategory(category.name, color)
    }.toMap()
}
