package com.enoogo.tapstamp.domain

import android.util.JsonReader
import android.util.JsonToken
import androidx.room.TypeConverter
import com.enoogo.tapstamp.data.EntryEdit
import com.enoogo.tapstamp.data.LogEntryEntity
import java.io.BufferedReader
import java.io.Reader

data class ImportRow(
    val entry: LogEntryEntity,
    val categoryName: String,
    val categoryCreatedAtMillis: Long?,
    val legacy: Boolean,
)

private inline fun JsonReader.fields(read: (String) -> Unit) {
    val keys = mutableSetOf<String>()
    beginObject()
    while (hasNext()) {
        val field = nextName()
        require(keys.add(field))
        read(field)
    }
    endObject()
}

private fun JsonReader.scalar(): String? = when (peek()) {
    JsonToken.NULL -> { nextNull(); null }
    JsonToken.NUMBER, JsonToken.STRING -> nextString()
    else -> error("Expected scalar")
}

class HistoryCodec {
    @TypeConverter
    fun toColumn(history: List<EntryEdit>) = encode(history)

    @TypeConverter
    fun fromColumn(json: String): List<EntryEdit> = decode(json)

    companion object {
        fun encode(history: List<EntryEdit>) = history.joinToString(",", "[", "]") {
            val note = it.text?.let(ExportSerializer::jsonString) ?: "null"
            """{"editedAtMillis":${it.editedAtMillis},"startTimestampEpochMs":${it.startTimestampMillis},"value":${it.value},"text":$note}"""
        }

        fun decode(json: String): List<EntryEdit> = JsonReader(json.reader()).use {
            readArray(it).also { _ -> require(it.peek() == JsonToken.END_DOCUMENT) }
        }

        fun readArray(reader: JsonReader): List<EntryEdit> = buildList {
            reader.beginArray()
            while (reader.hasNext()) {
                val fields = mutableMapOf<String, String?>()
                reader.fields { fields[it] = reader.scalar() }
                add(
                    EntryEdit(
                        editedAtMillis = fields.getValue("editedAtMillis")!!.toLong(),
                        startTimestampMillis = fields.getValue("startTimestampEpochMs")!!.toLong(),
                        value = fields.getValue("value")?.toDouble(),
                        text = fields.getValue("text"),
                    ),
                )
            }
            reader.endArray()
        }
    }
}

object ImportParser {
    private val columns = mapOf(
        "id" to "id", "category_id" to "categoryId", "category_name" to "categoryName",
        "value" to "value", "text" to "text", "start_timestamp_epoch_ms" to "startTimestampEpochMs",
        "note" to "note",
        "created_at_ms" to "createdAtMillis", "latitude" to "latitude", "longitude" to "longitude",
        "accuracy_meters" to "accuracyMeters", "category_created_at_ms" to "categoryCreatedAtMillis",
    )

    fun parse(input: Reader): List<ImportRow> {
        val reader = input.buffered()
        var first: Int
        do {
            reader.mark(1)
            first = reader.read()
        } while (first >= 0 && (first.toChar().isWhitespace() || first == 0xfeff))
        reader.reset()
        val rows = if (first == '{'.code) json(reader) else csv(reader)
        val ids = mutableSetOf<Long>()
        val categories = mutableMapOf<Long, String>()
        for (row in rows) {
            require(row.legacy == rows.first().legacy && ids.add(row.entry.id))
            require(categories.getOrPut(row.entry.categoryId) { row.categoryName } == row.categoryName)
        }
        return rows
    }

    private fun row(fields: Map<String, String?>, history: List<EntryEdit>?): ImportRow {
        fun id(name: String) = fields.getValue(name)!!.toLong().also { require(it in 1 until Long.MAX_VALUE) }
        val start = fields.getValue("startTimestampEpochMs")!!.toLong()
        val legacy = "createdAtMillis" !in fields
        require(legacy == (history == null))
        if (!legacy) require(fields.keys.containsAll(columns.values - "note"))
        return ImportRow(
            entry = LogEntryEntity(
                id = id("id"),
                categoryId = id("categoryId"),
                value = fields.getValue("value")?.toDouble(),
                text = fields.getValue("text"),
                note = fields["note"],
                startTimestampMillis = start,
                createdAtMillis = if (legacy) start else fields.getValue("createdAtMillis")!!.toLong(),
                history = history.orEmpty(),
                latitude = fields["latitude"]?.toDouble(),
                longitude = fields["longitude"]?.toDouble(),
                accuracyMeters = fields["accuracyMeters"]?.toDouble(),
            ),
            categoryName = fields.getValue("categoryName")!!.also { require(it.isNotBlank()) },
            categoryCreatedAtMillis = fields["categoryCreatedAtMillis"]?.toLong(),
            legacy = legacy,
        )
    }

    private fun json(input: Reader): List<ImportRow> = JsonReader(input).use { reader ->
        val rows = mutableListOf<ImportRow>()
        var count: Int? = null
        var app: String? = null
        var foundEntries = false
        reader.fields { field ->
            when (field) {
                "app" -> app = reader.nextString()
                "count" -> count = reader.nextInt()
                "entries" -> {
                    foundEntries = true
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val values = mutableMapOf<String, String?>()
                        var history: List<EntryEdit>? = null
                        reader.fields { key ->
                            when (key) {
                                "history" -> history = HistoryCodec.readArray(reader)
                                in columns.values -> values[key] = reader.scalar()
                                else -> reader.skipValue()
                            }
                        }
                        rows.add(row(values, history))
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        require(app == "Tapstamp" && foundEntries && count == rows.size && reader.peek() == JsonToken.END_DOCUMENT)
        rows
    }

    private fun csv(input: BufferedReader): List<ImportRow> = buildList {
        val records = csvRecords(input).iterator()
        val header = records.next()
        require(header.size == header.distinct().size && "start_timestamp_epoch_ms" in header)
        for (record in records) {
            require(record.size == header.size)
            val fields = header.zip(record).toMap()
            val values = mutableMapOf<String, String?>()
            for ((column, key) in columns) {
                if (column in fields) values[key] = fields.getValue(column).ifEmpty { null }
            }
            add(row(values, fields["history"]?.let(HistoryCodec::decode)))
        }
    }

    // Read whole logical records, preserving CR/LF and doubled quotes inside quoted cells.
    private fun csvRecords(reader: BufferedReader) = sequence {
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var closed = false
        while (true) {
            val next = reader.read()
            if (next == -1) {
                require(!quoted)
                if (row.isNotEmpty() || cell.isNotEmpty() || closed) yield(row + cell.toString())
                break
            }
            val ch = next.toChar()
            when {
                quoted && ch != '"' -> cell.append(ch)
                ch == '"' -> when {
                    quoted -> { quoted = false; closed = true }
                    closed -> { cell.append('"'); closed = false; quoted = true }
                    else -> { require(cell.isEmpty()); quoted = true }
                }
                ch == ',' || ch == '\r' || ch == '\n' -> {
                    if (ch != ',' && row.isEmpty() && cell.isEmpty() && !closed) continue
                    row.add(cell.toString())
                    cell.clear()
                    closed = false
                    if (ch != ',') {
                        yield(row.toList())
                        row.clear()
                    }
                }
                else -> { require(!closed); cell.append(ch) }
            }
        }
    }
}
