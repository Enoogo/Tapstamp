package com.enoogo.tapstamp.data

import kotlinx.coroutines.flow.Flow

interface LogEntryRepository {
    val entries: Flow<List<LogEntryEntity>>
    val categories: Flow<List<CategoryEntity>>

    suspend fun insert(entry: LogEntryEntity): Long

    suspend fun deleteById(id: Long)

    suspend fun deleteByCategoryId(categoryId: Long)

    suspend fun deleteAll()

    suspend fun createCategory(name: String): Long

    suspend fun deleteCategory(id: Long)

    suspend fun ensureDefaultCategory(): Long
}

class RoomLogEntryRepository(
    private val dao: LogEntryDao,
    private val categoryDao: CategoryDao,
) : LogEntryRepository {
    override val entries: Flow<List<LogEntryEntity>> = dao.observeAllOrdered()
    override val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    override suspend fun insert(entry: LogEntryEntity): Long {
        return dao.insert(entry)
    }

    override suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteByCategoryId(categoryId: Long) {
        dao.deleteByCategoryId(categoryId)
    }

    override suspend fun deleteAll() {
        dao.deleteAll()
    }

    override suspend fun createCategory(name: String): Long {
        return categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun deleteCategory(id: Long) {
        categoryDao.deleteById(id)
    }

    override suspend fun ensureDefaultCategory(): Long {
        return if (categoryDao.count() == 0) {
            categoryDao.insert(CategoryEntity(name = "General", createdAtMillis = System.currentTimeMillis()))
        } else {
            1L
        }
    }
}
