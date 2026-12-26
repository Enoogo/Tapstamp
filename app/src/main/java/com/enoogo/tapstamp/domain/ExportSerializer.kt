package com.enoogo.tapstamp.domain

import com.enoogo.tapstamp.data.LogEntryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object NumberInputParser {
    /**
     * Filters raw user input so only valid numeric characters are kept:
     * optional single leading '-', digits '0'..'9', and at most one '.'.
     */
    fun sanitizeNumericInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        var hasDot = false
        raw.forEachIndexed { index, ch ->
            when {
                ch == '-' && index == 0 && sb.isEmpty() -> sb.append(ch)
                ch in '0'..'9' -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    fun containsDigit(text: String): Boolean = text.any { it in '0'..'9' }

    fun parseOrNull(text: String): Double? {
        // Double.toDoubleOrNull also accepts JVM suffixes such as "4F".
        if (!containsDigit(text) || text.any { it !in "0123456789+-.eE" }) return null
        val normalized = if (text.startsWith(".")) "0$text" else if (text.startsWith("-.")) "-0.${text.drop(2)}" else text
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

object ExportSerializer {
    private fun enrichByCategory(entries: List<LogEntryEntity>): List<EnrichedLogEntry> {
        val order = compareBy<LogEntryEntity> { it.startTimestampMillis }.thenBy { it.id }
        return entries.sortedWith(order).groupBy { it.categoryId }.values
            .flatMap { LogAnalyticsEngine.enrichEntries(it) }
            .sortedWith(compareBy(order) { it.entry })
    }

    fun toCsv(
        entries: List<LogEntryEntity>,
        categoryNamesById: Map<Long, String> = emptyMap(),
        timeZone: TimeZone = TimeZone.getDefault(),
        categoryCreated: Map<Long, Long> = emptyMap(),
    ): String {
        val enriched = enrichByCategory(entries)
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).apply {
            this.timeZone = timeZone
        }
        val sb = StringBuilder()
        sb.appendLine("id,category_id,category_name,value,start_timestamp_iso,start_timestamp_epoch_ms,delta_value,elapsed_minutes,rate_per_minute,rate_status,text,note,created_at_ms,latitude,longitude,accuracy_meters,history,category_created_at_ms")
        enriched.forEach { item ->
            val iso = isoFormat.format(Date(item.entry.startTimestampMillis))
            val catName = categoryNamesById[item.entry.categoryId] ?: "General"
            val deltaStr = item.deltaValue?.toString() ?: ""
            val elapsedStr = item.elapsedMinutes?.toString() ?: ""
            val (rateStr, statusStr) = when (val status = item.rateStatus) {
                RateStatus.Text -> "" to "text"
                is RateStatus.Baseline -> "" to "baseline"
                is RateStatus.InvalidInterval -> "" to "invalid_interval"
                is RateStatus.Valid -> status.ratePerMinute.toString() to "valid"
            }
            sb.appendLine(
                listOf(
                    item.entry.id.toString(),
                    item.entry.categoryId.toString(),
                    escapeCsv(catName),
                    item.entry.value?.toString().orEmpty(),
                    escapeCsv(iso),
                    item.entry.startTimestampMillis.toString(),
                    deltaStr,
                    elapsedStr,
                    rateStr,
                    statusStr,
                    escapeCsv(item.entry.text.orEmpty()),
                    escapeCsv(item.entry.note.orEmpty()),
                    item.entry.createdAtMillis.toString(),
                    item.entry.latitude?.toString().orEmpty(),
                    item.entry.longitude?.toString().orEmpty(),
                    item.entry.accuracyMeters?.toString().orEmpty(),
                    escapeCsv(HistoryCodec.encode(item.entry.history)),
                    categoryCreated[item.entry.categoryId]?.toString().orEmpty(),
                ).joinToString(","),
            )
        }
        return sb.toString()
    }

    fun toJson(
        entries: List<LogEntryEntity>,
        scopeLabel: String,
        categoryNamesById: Map<Long, String> = emptyMap(),
        timeZone: TimeZone = TimeZone.getDefault(),
        categoryCreated: Map<Long, Long> = emptyMap(),
    ): String {
        val enriched = enrichByCategory(entries)
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).apply {
            this.timeZone = timeZone
        }
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"app\": \"Tapstamp\",")
        sb.appendLine("  \"scope\": ${jsonString(scopeLabel)},")
        sb.appendLine("  \"exportedAtIso\": ${jsonString(isoFormat.format(Date()))},")
        sb.appendLine("  \"count\": ${enriched.size},")
        sb.appendLine("  \"entries\": [")
        enriched.forEachIndexed { index, item ->
            val iso = isoFormat.format(Date(item.entry.startTimestampMillis))
            val catName = categoryNamesById[item.entry.categoryId] ?: "General"
            val deltaJson = item.deltaValue?.let { formatJsonDouble(it) } ?: "null"
            val elapsedJson = item.elapsedMinutes?.let { formatJsonDouble(it) } ?: "null"
            val (rateJson, statusStr) = when (val status = item.rateStatus) {
                RateStatus.Text -> "null" to "text"
                is RateStatus.Baseline -> "null" to "baseline"
                is RateStatus.InvalidInterval -> "null" to "invalid_interval"
                is RateStatus.Valid -> formatJsonDouble(status.ratePerMinute) to "valid"
            }
            sb.appendLine("    {")
            sb.appendLine("      \"id\": ${item.entry.id},")
            sb.appendLine("      \"categoryId\": ${item.entry.categoryId},")
            sb.appendLine("      \"categoryName\": ${jsonString(catName)},")
            sb.appendLine("      \"value\": ${item.entry.value?.let(::formatJsonDouble) ?: "null"},")
            sb.appendLine("      \"text\": ${item.entry.text?.let(::jsonString) ?: "null"},")
            sb.appendLine("      \"note\": ${item.entry.note?.let(::jsonString) ?: "null"},")
            sb.appendLine("      \"startTimestampIso\": ${jsonString(iso)},")
            sb.appendLine("      \"startTimestampEpochMs\": ${item.entry.startTimestampMillis},")
            sb.appendLine("      \"createdAtMillis\": ${item.entry.createdAtMillis},")
            sb.appendLine("      \"categoryCreatedAtMillis\": ${categoryCreated[item.entry.categoryId]},")
            sb.appendLine("      \"latitude\": ${item.entry.latitude},")
            sb.appendLine("      \"longitude\": ${item.entry.longitude},")
            sb.appendLine("      \"accuracyMeters\": ${item.entry.accuracyMeters},")
            sb.appendLine("      \"history\": ${HistoryCodec.encode(item.entry.history)},")
            sb.appendLine("      \"deltaValue\": $deltaJson,")
            sb.appendLine("      \"elapsedMinutes\": $elapsedJson,")
            sb.appendLine("      \"ratePerMinute\": $rateJson,")
            sb.appendLine("      \"rateStatus\": ${jsonString(statusStr)}")
            val trailingComma = if (index < enriched.lastIndex) "," else ""
            sb.appendLine("    }$trailingComma")
        }
        sb.appendLine("  ]")
        sb.appendLine("}")
        return sb.toString()
    }

    private fun formatJsonDouble(value: Double): String {
        if (!value.isFinite()) return "null"
        return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e15) {
            value.toLong().toString()
        } else {
            value.toString()
        }
    }

    internal fun jsonString(raw: String): String {
        val escaped = buildString(raw.length + 4) {
            raw.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 32) append("\\u%04x".format(ch.code)) else append(ch)
                }
            }
        }
        return "\"$escaped\""
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
