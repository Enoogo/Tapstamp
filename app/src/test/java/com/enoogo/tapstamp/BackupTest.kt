package com.enoogo.tapstamp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.EntryEdit
import com.enoogo.tapstamp.data.EntryLocation
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.RoomLogEntryRepository
import com.enoogo.tapstamp.data.TapstampDatabase
import com.enoogo.tapstamp.domain.ExportSerializer
import com.enoogo.tapstamp.domain.ImportParser
import com.enoogo.tapstamp.ui.parseEntryTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val labels = mapOf(2L to "测量,\"A\"")
    private val created = mapOf(2L to 90L)
    private val sample = LogEntryEntity(
        id = 3, value = null, text = "  a,\r\n\"暂停\" 🪴\n", categoryId = 2,
        startTimestampMillis = 1718317119123, createdAtMillis = 1718317120123,
        history = listOf(
            EntryEdit(1718317120456, 1718317119000, -1.2345678901234567E-7, null),
            EntryEdit(1718317120789, 1718317119123, null, "orig,\n\"🌞\""),
        ),
        latitude = -33.12345678901234, longitude = 175.0, accuracyMeters = 3.25,
    )
    private val entries = listOf(
        sample, sample.copy(id = 4),
        LogEntryEntity(6, 1.0020000000000002, sample.startTimestampMillis + 1, categoryId = 2),
    )

    private fun backups() = listOf(
        "\uFEFF" + ExportSerializer.toCsv(entries, labels, categoryCreated = created),
        ExportSerializer.toJson(entries, "all", labels, categoryCreated = created),
    )

    @Test
    fun csvAndJsonAreLosslessIncludingDuplicates() {
        for (file in backups()) {
            val rows = ImportParser.parse(file.reader())
            assertEquals(entries, rows.map { it.entry })
            assertEquals(labels[2L], rows.first().categoryName)
            assertEquals(90L, rows.first().categoryCreatedAtMillis)
        }
    }

    @Test
    fun legacyDataAndInvalidFiles() {
        val csv = "id,category_id,category_name,value,start_timestamp_iso,start_timestamp_epoch_ms,delta_value,elapsed_minutes,rate_per_minute,rate_status,text\r\n" +
            "3,2,General,42.125,ignored,120,,,,baseline,\r\n4,2,General,,ignored,122,,,,text,\"note, \"\"X\"\"\""
        val json = """{"app":"Tapstamp","count":2,"entries":[
            {"id":3,"categoryId":2,"categoryName":"General","value":42.125,"text":null,"startTimestampEpochMs":120},
            {"id":4,"categoryId":2,"categoryName":"General","value":null,"text":"note, \"X\"","startTimestampEpochMs":122}]}"""
        val parsed = ImportParser.parse(csv.reader())
        assertEquals(parsed, ImportParser.parse(json.reader()))
        assertEquals(120L, parsed.first().entry.createdAtMillis)
        assertEquals("note, \"X\"", parsed.last().entry.text)
        for (invalid in listOf(
            csv.dropLast(1), csv.replace("42.125", "NaN"), json.dropLast(2), json.replace("\"count\":2", "\"count\":5"),
            backups().last().replace("175.0", "181.0"), "bad csv", "",
        )) {
            assertTrue(invalid, runCatching { ImportParser.parse(invalid.reader()) }.isFailure)
        }
    }

    @Test
    fun mergeRemapsConflictsAndEditsPreserveLocationAndHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TapstampDatabase::class.java).build()
        try {
            runBlocking {
                val repo = RoomLogEntryRepository(db)
                db.categoryDao().insert(CategoryEntity(2, "Existing"))
                val local = LogEntryEntity(3, 99.0, 123, categoryId = 2)
                repo.insert(local)
                val (csv, json) = backups()
                assertEquals(3, repo.merge(ImportParser.parse(csv.reader())))
                assertEquals(0, repo.merge(ImportParser.parse(json.reader())))
                val saved = repo.entries.first()
                assertEquals(4, saved.size)
                assertEquals(local, saved.first())
                val mapped = saved[1]
                assertEquals(sample.copy(id = mapped.id, categoryId = 3), mapped)
                assertEquals(2, saved.count { it.text == sample.text })
                assertEquals(90, repo.categories.first().last().createdAtMillis)
                repo.edit(mapped.id, 2.0, null, 149, 152)
                repo.edit(mapped.id, 2.0, null, 149, 155)
                repo.attachLocation(mapped.id, mapped.createdAtMillis, EntryLocation(40.0, -110.0, 1.5))
                val edited = db.logEntryDao().get(mapped.id)!!
                assertEquals(3, edited.history.size)
                assertEquals(EntryEdit(152, mapped.startTimestampMillis, null, mapped.text), edited.history.last())
                assertEquals(40.0, edited.latitude)
                assertEquals(149L, edited.startTimestampMillis)
                repo.deleteById(edited.id)
                repo.insert(edited)
                assertEquals(edited, db.logEntryDao().get(edited.id))
            }
        } finally { db.close() }
    }

    @Test
    fun freshRestoreAndReexportPreserveEveryDataColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expected = listOf(sample.copy(id = 1, categoryId = 1)) + entries
        val names = labels + (1L to "General")
        val times = created + (1L to 1234L)
        val csv = ExportSerializer.toCsv(expected, names, categoryCreated = times)
        val json = ExportSerializer.toJson(expected, "all", names, categoryCreated = times)
        for (file in listOf(csv, json)) {
            val db = Room.inMemoryDatabaseBuilder(context, TapstampDatabase::class.java).build()
            try {
                runBlocking {
                    val repo = RoomLogEntryRepository(db)
                    repo.ensureDefaultCategory()
                    assertEquals(expected.size, repo.merge(ImportParser.parse(file.reader())))
                    val categories = repo.categories.first()
                    val restoredCsv = ExportSerializer.toCsv(
                        repo.entries.first(), categories.associate { it.id to it.name },
                        categoryCreated = categories.associate { it.id to it.createdAtMillis },
                    )
                    assertEquals(csv, restoredCsv)
                }
            } finally { db.close() }
        }
    }

    @Test
    fun timestampValidation() {
        assertNotNull(parseEntryTime("2024-02-29", "23:59:59.999"))
        assertNull(parseEntryTime("2025-02-29", "23:59"))
        assertNull(parseEntryTime("2025-02-28", "24:01:02"))
        assertNull(parseEntryTime("2025-02-28", "12:34:56.1234"))
    }
}
