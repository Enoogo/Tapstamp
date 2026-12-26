package com.enoogo.tapstamp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.enoogo.tapstamp.domain.HistoryCodec

@TypeConverters(HistoryCodec::class)
@Database(
    entities = [CategoryEntity::class, LogEntryEntity::class],
    version = 6,
    exportSchema = false,
)
abstract class TapstampDatabase : RoomDatabase() {
    abstract fun logEntryDao(): LogEntryDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        @Volatile private var instance: TapstampDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "INSERT INTO `categories` (`id`, `name`, `createdAtMillis`) VALUES (1, 'General', ${System.currentTimeMillis()})",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `log_entries_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `value` REAL NOT NULL,
                        `startTimestampMillis` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `categoryId` INTEGER NOT NULL DEFAULT 1,
                        FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `log_entries_new` (`id`, `value`, `startTimestampMillis`, `createdAtMillis`, `categoryId`)
                    SELECT `id`, `value`, `startTimestampMillis`, `createdAtMillis`, 1 FROM `log_entries`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `log_entries`")
                db.execSQL("ALTER TABLE `log_entries_new` RENAME TO `log_entries`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_log_entries_startTimestampMillis` ON `log_entries` (`startTimestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_log_entries_categoryId` ON `log_entries` (`categoryId`)")
            }
        }

        // SQLite cannot drop a NOT NULL constraint in place.
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE log_entries_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        value REAL,
                        startTimestampMillis INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        categoryId INTEGER NOT NULL DEFAULT 1,
                        text TEXT,
                        FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """INSERT INTO log_entries_new (id, value, startTimestampMillis, createdAtMillis, categoryId)
                       SELECT id, value, startTimestampMillis, createdAtMillis, categoryId FROM log_entries""",
                )
                db.execSQL("DROP TABLE log_entries")
                db.execSQL("ALTER TABLE log_entries_new RENAME TO log_entries")
                db.execSQL("CREATE INDEX index_log_entries_startTimestampMillis ON log_entries(startTimestampMillis)")
                db.execSQL("CREATE INDEX index_log_entries_categoryId ON log_entries(categoryId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE log_entries ADD COLUMN history TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE log_entries ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE log_entries ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE log_entries ADD COLUMN accuracyMeters REAL")
            }
        }

        // Existing rows tie on rank and retain their original id order. New categories append.
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 2147483647")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE log_entries ADD COLUMN note TEXT")
            }
        }

        private val seedCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    "INSERT INTO `categories` (`id`, `name`, `createdAtMillis`) VALUES (1, 'General', ${System.currentTimeMillis()})",
                )
            }
        }

        fun getInstance(context: Context): TapstampDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TapstampDatabase::class.java,
                    "tapstamp_database",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(seedCallback)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
