package com.enoogo.tapstamp.data

import androidx.room.withTransaction
import com.enoogo.tapstamp.domain.ImportRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

interface LogEntryRepository {
    val entries: Flow<List<LogEntryEntity>>
    val categories: Flow<List<CategoryEntity>>

    suspend fun insert(entry: LogEntryEntity): Long

    suspend fun edit(id: Long, value: Double?, text: String?, timestamp: Long, editedAt: Long)
    suspend fun setNote(id: Long, note: String?) {}
    suspend fun attachLocation(id: Long, created: Long, point: EntryLocation)
    suspend fun merge(rows: List<ImportRow>): Int

    suspend fun deleteById(id: Long)

    suspend fun deleteByCategoryId(categoryId: Long)

    suspend fun deleteAll()

    suspend fun createCategory(name: String): Long

    suspend fun renameCategory(id: Long, name: String)
    suspend fun reorderCategories(ids: List<Long>)

    suspend fun deleteCategory(id: Long)

    suspend fun ensureDefaultCategory(): Long
}

class RoomLogEntryRepository(
    private val database: TapstampDatabase,
) : LogEntryRepository {
    private val dao = database.logEntryDao()
    private val categoryDao = database.categoryDao()
    override val entries: Flow<List<LogEntryEntity>> = dao.observeAllOrdered()
    override val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    override suspend fun insert(entry: LogEntryEntity): Long {
        return dao.insert(entry)
    }

    override suspend fun edit(id: Long, value: Double?, text: String?, timestamp: Long, editedAt: Long) {
        database.withTransaction {
            val old = dao.get(id) ?: return@withTransaction
            if (value == old.value && text == old.text && timestamp == old.startTimestampMillis) return@withTransaction
            val previous = EntryEdit(editedAt, old.startTimestampMillis, old.value, old.text)
            dao.update(old.copy(value = value, text = text, startTimestampMillis = timestamp, history = old.history + previous))
        }
    }

    override suspend fun attachLocation(id: Long, created: Long, point: EntryLocation) {
        dao.setLocation(id, created, point.latitude, point.longitude, point.accuracyMeters)
    }

    override suspend fun setNote(id: Long, note: String?) {
        dao.setNote(id, note)
    }

    override suspend fun merge(rows: List<ImportRow>): Int = database.withTransaction {
        val localCategories = categories.first()
        val categoryIds = localCategories.associate { it.name to it.id }.toMutableMap()
        val usedCategoryIds = localCategories.mapTo(mutableSetOf()) { it.id }
        val local = entries.first()
        val usedIds = local.mapTo(mutableSetOf()) { it.id }
        // A fresh installation already has a seeded General category. Restore its metadata too.
        if (local.isEmpty() && localCategories.singleOrNull()?.let { it.id == 1L && it.name == "General" } == true) {
            rows.firstOrNull { it.entry.categoryId == 1L && it.categoryName == "General" }
                ?.categoryCreatedAtMillis?.let { categoryDao.restoreCreationTime(1L, it) }
        }

        // Match a multiset, so even two identical measurements taken at the same millisecond survive.
        val legacy = rows.firstOrNull()?.legacy == true
        fun key(entry: LogEntryEntity) = entry.copy(id = 0, createdAtMillis = if (legacy) 0 else entry.createdAtMillis)
        val matches = local.groupingBy(::key).eachCount().toMutableMap()
        var added = 0
        for (row in rows.sortedBy { it.entry.id }) {
            val source = row.entry
            val categoryId = categoryIds.getOrPut(row.categoryName) {
                val category = CategoryEntity(
                    id = source.categoryId.takeUnless { it in usedCategoryIds } ?: 0L,
                    name = row.categoryName,
                    createdAtMillis = row.categoryCreatedAtMillis ?: source.createdAtMillis,
                )
                categoryDao.insert(category).also { usedCategoryIds.add(it) }
            }
            val mapped = source.copy(categoryId = categoryId)
            val match = key(mapped)
            val count = matches[match] ?: 0
            if (count > 0) {
                matches[match] = count - 1
                continue
            }
            val id = dao.insert(if (mapped.id in usedIds) mapped.copy(id = 0) else mapped)
            usedIds.add(id)
            added++
        }
        added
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

    override suspend fun renameCategory(id: Long, name: String) {
        categoryDao.rename(id, name)
    }

    override suspend fun reorderCategories(ids: List<Long>) {
        database.withTransaction {
            ids.forEachIndexed { index, id -> categoryDao.setOrder(id, index) }
        }
    }

    override suspend fun deleteCategory(id: Long) {
        categoryDao.deleteById(id)
    }

    override suspend fun ensureDefaultCategory(): Long {
        return database.withTransaction {
            categories.first().firstOrNull()?.id ?: categoryDao.insert(CategoryEntity(name = "General"))
        }
    }
}
