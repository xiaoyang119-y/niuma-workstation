package com.niuma.workstation.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LinkEntity::class,
        AccountEntity::class,
        ScheduleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun linkDao(): LinkDao
    abstract fun accountDao(): AccountDao
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        /**
         * v1 -> v2：只新增字段和表，不删除旧 links 数据。
         * 已安装旧 Debug 包的用户覆盖升级后，链接、次数、排序、置顶都会保留。
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE links ADD COLUMN source TEXT NOT NULL DEFAULT 'local'")
                db.execSQL("ALTER TABLE links ADD COLUMN remoteKey TEXT")
                db.execSQL("ALTER TABLE links ADD COLUMN locallyEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_links_url ON links(url)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_links_remoteKey ON links(remoteKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        linkId INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        username TEXT NOT NULL,
                        passwordCipher TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        lastUsedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_accounts_linkId ON accounts(linkId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS schedules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        note TEXT NOT NULL,
                        startAt INTEGER NOT NULL,
                        endAt INTEGER,
                        allDay INTEGER NOT NULL,
                        reminderMinutes INTEGER NOT NULL,
                        done INTEGER NOT NULL,
                        colorSeed TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
