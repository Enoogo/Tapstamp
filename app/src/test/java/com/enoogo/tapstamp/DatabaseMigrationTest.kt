package com.enoogo.tapstamp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.RoomLogEntryRepository
import com.enoogo.tapstamp.data.TapstampDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {
    @Test
    fun upgradePreservesNumericHistoryAndStoresTextWithNullValue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """CREATE TABLE categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                   name TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)""",
            )
            db.execSQL("INSERT INTO categories VALUES(2, 'Test', 0)")
            db.execSQL(
                """CREATE TABLE log_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                   value REAL NOT NULL, startTimestampMillis INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL,
                   categoryId INTEGER NOT NULL DEFAULT 1,
                   FOREIGN KEY(categoryId) REFERENCES categories(id) ON DELETE CASCADE)""",
            )
            db.execSQL("INSERT INTO log_entries VALUES(3, -7.5, 100, 105, 2)")
            db.version = 2
        }
        val db = Room.databaseBuilder(context, TapstampDatabase::class.java, name)
            .addMigrations(
                TapstampDatabase.MIGRATION_2_3,
                TapstampDatabase.MIGRATION_3_4,
                TapstampDatabase.MIGRATION_4_5,
                TapstampDatabase.MIGRATION_5_6,
            ).build()
        try {
            runBlocking {
                val dao = db.logEntryDao()
                dao.insert(LogEntryEntity(value = null, text = "暂停", startTimestampMillis = 110, categoryId = 2))
                val entries = dao.observeAllOrdered().first()
                assertEquals(2, entries.size)
                assertEquals(LogEntryEntity(3, -7.5, 100, 105, 2), entries.first())
                assertNull(entries.last().value)
                assertEquals("暂停", entries.last().text)
                val categories = db.categoryDao()
                categories.deleteById(2)
                assertEquals(2, dao.observeAllOrdered().first().size)
                val other = categories.insert(CategoryEntity(name = "Other"))
                val repository = RoomLogEntryRepository(db)
                repository.renameCategory(2, "Renamed")
                repository.reorderCategories(listOf(other, 2L))
                repository.createCategory("Last")
                assertEquals(listOf("Other", "Renamed", "Last"), categories.observeAll().first().map { it.name })
                assertEquals(2L, dao.observeAllOrdered().first().first().categoryId)
                categories.deleteById(2)
                assertEquals(0, dao.observeAllOrdered().first().size)
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
