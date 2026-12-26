package com.enoogo.tapstamp.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "log_entries",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["startTimestampMillis"]),
        Index(value = ["categoryId"]),
    ],
)
data class LogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val value: Double?,
    val startTimestampMillis: Long,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "1") val categoryId: Long = 1L,
    val text: String? = null,
    @ColumnInfo(defaultValue = "'[]'") val history: List<EntryEdit> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    /** A free-form remark attached to this point, independent of its value or text content. */
    val note: String? = null,
) {
    init {
        require((latitude == null) == (longitude == null))
        require(latitude == null || latitude in -90.0..90.0)
        require(longitude == null || longitude in -180.0..180.0)
        require(accuracyMeters == null || (latitude != null && accuracyMeters.isFinite() && accuracyMeters >= 0))
        require(if (value == null) !text.isNullOrBlank() else value.isFinite() && text == null)
    }
}

/** State immediately before an edit. The following item or live entry gives the new state. */
data class EntryEdit(
    val editedAtMillis: Long,
    val startTimestampMillis: Long,
    val value: Double?,
    val text: String?,
) {
    init {
        require(if (value == null) !text.isNullOrBlank() else value.isFinite() && text == null)
    }
}
