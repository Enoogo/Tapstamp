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
) {
    init {
        require(if (value == null) !text.isNullOrBlank() else value.isFinite() && text == null)
    }
}
