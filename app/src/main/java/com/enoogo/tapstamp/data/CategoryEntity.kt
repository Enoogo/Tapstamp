package com.enoogo.tapstamp.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "2147483647") val sortOrder: Int = Int.MAX_VALUE,
)
