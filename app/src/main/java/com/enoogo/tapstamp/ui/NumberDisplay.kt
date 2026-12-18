package com.enoogo.tapstamp.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enoogo.tapstamp.domain.NumberFormatter
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.ui.theme.NumericReadoutStyle

internal val LocalNumbers = compositionLocalOf { NumberFormatter() }

internal class ThousandsTransformation(private val numbers: NumberFormatter) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (!numbers.grouping || !raw.matches(DECIMAL)) return TransformedText(text, OffsetMapping.Identity)
        val shown = numbers.group(raw)
        if (raw == shown) return TransformedText(text, OffsetMapping.Identity)
        val forward = IntArray(raw.length + 1)
        val reverse = IntArray(shown.length + 1)
        var original = 0
        shown.forEachIndexed { i, c ->
            if (c != ',') forward[++original] = i + 1
            reverse[i + 1] = original
        }
        return TransformedText(AnnotatedString(shown), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = forward[offset]
            override fun transformedToOriginal(offset: Int) = reverse[offset]
        })
    }

    companion object {
        private val DECIMAL = Regex("[+-]?[0-9]+([.][0-9]*)?")
    }
}

@Composable
internal fun AdaptiveNumber(
    value: Double,
    style: TextStyle,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
) {
    val numbers = LocalNumbers.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val (label, size) = remember(value, signed, numbers, width, measurer, style) {
            val plain = numbers.plainLabel(value, signed)
            val minSize = 11.sp
            val natural = measurer.measure(plain, style, maxLines = 1).size.width
            if (natural <= width) return@remember plain to style.fontSize
            val fitted = (style.fontSize.value * (width - 1).coerceAtLeast(0) / natural).coerceAtLeast(minSize.value).sp
            fun fits(text: String, size: TextUnit) =
                measurer.measure(text, style.copy(fontSize = size), maxLines = 1).size.width <= width
            if (fits(plain, fitted) || !numbers.scientific) return@remember plain to fitted
            for (digits in 4 downTo 2) {
                val short = numbers.exponent(value, signed, digits)
                if (short.length >= plain.length) continue
                if (fits(short, style.fontSize)) return@remember short to style.fontSize
                if (fits(short, minSize)) return@remember short to minSize
            }
            val shortest = numbers.exponent(value, signed, 2)
            (if (shortest.length < plain.length) shortest else plain) to minSize
        }
        Text(
            label, style = style.copy(fontSize = size),
            maxLines = if (numbers.wrap) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RateLabel(text: String, rate: RateStatus.Valid, style: TextStyle, modifier: Modifier) {
    val numbers = LocalNumbers.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val (label, font) = remember(text, rate, style, numbers, measurer, width) {
            fun fits(candidate: String, font: TextUnit) =
                measurer.measure(candidate, style.copy(fontSize = font), maxLines = 1).size.width <= width
            if (fits(text, style.fontSize)) return@remember text to style.fontSize
            val small = 10.sp
            if (!numbers.scientific || fits(text, small)) return@remember text to small
            fun compact(value: Double, digits: Int): String {
                val ordinary = numbers.formatSigned(value)
                val short = numbers.exponent(value, signed = true, digits = digits)
                return if (short.length < ordinary.length) short else ordinary
            }
            for (digits in 4 downTo 2) {
                val candidate = "${compact(rate.deltaValue, digits)} · ${compact(rate.ratePerMinute, digits)}/min"
                if (fits(candidate, small)) return@remember candidate to small
            }
            text to small
        }
        Text(
            label, style = style.copy(fontSize = font),
            maxLines = if (numbers.wrap) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun KpiTile(label: String, value: Double?, modifier: Modifier, signed: Boolean = false) {
    val numbers = LocalNumbers.current
    val full = value?.let { numbers.full(it, signed) } ?: "—"
    var details by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { details = true }, enabled = value != null,
        modifier = modifier.testTag("metric_$label").semantics { contentDescription = "$label $full" },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(horizontal = 7.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val style = NumericReadoutStyle.copy(fontWeight = FontWeight.SemiBold)
            if (value != null) AdaptiveNumber(value, style, Modifier.fillMaxWidth(), signed)
            else Text("—", style = style)
        }
    }
    if (details && value != null) {
        AlertDialog(
            onDismissRequest = { details = false },
            title = { Text(label) },
            text = {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                    SelectionContainer {
                        Text(
                            full, style = NumericReadoutStyle.copy(fontSize = 20.sp, lineHeight = 30.sp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()).padding(16.dp).testTag("metric_full"),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { details = false }) { Text("Close") } },
        )
    }
}
