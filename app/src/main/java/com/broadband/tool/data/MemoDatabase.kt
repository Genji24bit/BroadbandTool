package com.broadband.tool.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MemoEntity::class, ScanHistoryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MemoDatabase : RoomDatabase() {

    abstract fun memoDao(): MemoDao
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: MemoDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `scan_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `ssid` TEXT NOT NULL DEFAULT '',
                        `wifi_password` TEXT NOT NULL DEFAULT '',
                        `username` TEXT NOT NULL DEFAULT '',
                        `user_password` TEXT NOT NULL DEFAULT '',
                        `model` TEXT NOT NULL DEFAULT '',
                        `sn` TEXT NOT NULL DEFAULT '',
                        `ip` TEXT NOT NULL DEFAULT '',
                        `vendor` TEXT NOT NULL DEFAULT '',
                        `product_name` TEXT NOT NULL DEFAULT '',
                        `raw_data` TEXT NOT NULL DEFAULT '',
                        `created_at` INTEGER NOT NULL
                    )"""
                )
            }
        }

        fun getInstance(context: Context): MemoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MemoDatabase::class.java,
                    "broadband_memo_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
