package com.enoogo.tapstamp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Query("UPDATE categories SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE categories SET sortOrder = :position WHERE id = :id")
    suspend fun setOrder(id: Long, position: Int)

    @Query("DELETE FROM categories WHERE id = :id AND (SELECT COUNT(*) FROM categories) > 1")
    suspend fun deleteById(id: Long)

    @Query("UPDATE categories SET createdAtMillis = :createdAt WHERE id = :id")
    suspend fun restoreCreationTime(id: Long, createdAt: Long)
}
