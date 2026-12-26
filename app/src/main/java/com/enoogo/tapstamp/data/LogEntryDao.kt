package com.enoogo.tapstamp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Update
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LogEntryDao {
    @Query("SELECT * FROM log_entries ORDER BY startTimestampMillis ASC, id ASC")
    fun observeAllOrdered(): Flow<List<LogEntryEntity>>

    @Query("SELECT * FROM log_entries WHERE id = :id")
    suspend fun get(id: Long): LogEntryEntity?

    @Update
    suspend fun update(entry: LogEntryEntity)

    @Query("""UPDATE log_entries SET latitude = :lat, longitude = :lon, accuracyMeters = :accuracy
        WHERE id = :id AND createdAtMillis = :created""")
    suspend fun setLocation(id: Long, created: Long, lat: Double, lon: Double, accuracy: Double?)

    @Query("UPDATE log_entries SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String?)

    @Insert
    suspend fun insert(entry: LogEntryEntity): Long

    @Query("DELETE FROM log_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM log_entries WHERE categoryId = :categoryId")
    suspend fun deleteByCategoryId(categoryId: Long)

    @Query("DELETE FROM log_entries")
    suspend fun deleteAll()
}
