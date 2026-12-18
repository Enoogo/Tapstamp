package com.enoogo.tapstamp.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

data class NumberFormatter(
    val scientific: Boolean = true,
    val grouping: Boolean = true,
    val wrap: Boolean = false,
) {
    fun group(raw: String): String {
        if (!grouping) return raw
        val start = if (raw.startsWith("-") || raw.startsWith("+")) 1 else 0
        val end = raw.indexOfFirst { it !in "+-0123456789" }.let { if (it < 0) raw.length else it }
        if (end - start <= 3) return raw
        return buildString {
            raw.forEachIndexed { i, c ->
                if (i > start && i < end && (end - i) % 3 == 0) append(',')
                append(c)
            }
        }
    }

    private fun decimal(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros()

    // Keep the editable value round-trippable. Separators are visual only.
    fun editable(value: Double): String =
        if (scientific && prefersExponent(value)) value.toString() else decimal(value).toPlainString()

    private fun prefersExponent(value: Double) = abs(value) >= 1e9 || (value != 0.0 && abs(value) < 0.0001)

    fun full(value: Double, signed: Boolean = false): String {
        if (!value.isFinite()) return "—"
        return (if (signed && value >= 0) "+" else "") + group(decimal(value).toPlainString())
    }

    fun exponent(value: Double, signed: Boolean = false, digits: Int = 4): String {
        if (!scientific || !value.isFinite() || value == 0.0) return full(value, signed)
        val rounded = decimal(value).round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
        val power = rounded.precision() - rounded.scale() - 1
        val mantissa = rounded.scaleByPowerOfTen(-power).toPlainString()
        return (if (signed && value > 0) "+" else "") + mantissa + "E" + power
    }

    fun formatValue(value: Double, signed: Boolean = false): String {
        if (!value.isFinite()) return "—"
        if (scientific && prefersExponent(value)) return exponent(value, signed, 6)
        return plainLabel(value, signed)
    }

    fun plainLabel(value: Double, signed: Boolean = false, places: Int = 4): String {
        if (!value.isFinite()) return "—"
        val number = decimal(value)
        val shown = if (number.scale() <= places || abs(value) < (if (places == 2) 0.01 else 0.0001)) number
            else number.setScale(places, RoundingMode.HALF_UP).stripTrailingZeros()
        return (if (signed && value >= 0) "+" else "") + group(shown.toPlainString())
    }

    fun formatSigned(value: Double) = formatValue(value, true)
    fun formatRate(value: Double) = if (value.isFinite()) "${formatSigned(value)}/min" else "—"

    fun formatMinutes(minutes: Double) = when {
        minutes < 1.0 -> String.format(Locale.US, "%.1fs", minutes * 60.0)
        minutes < 60.0 -> String.format(Locale.US, "%.2f min", minutes)
        else -> String.format(Locale.US, "%.2f hr", minutes / 60.0)
    }
}
