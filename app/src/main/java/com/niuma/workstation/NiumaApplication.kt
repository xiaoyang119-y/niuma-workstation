package com.niuma.workstation

import android.app.Application
import androidx.room.Room
import com.niuma.workstation.data.backup.BackupManager
import com.niuma.workstation.data.db.AppDatabase
import com.niuma.workstation.data.prefs.SettingsRepository
import com.niuma.workstation.data.repo.ExtraRepository
import com.niuma.workstation.data.repo.LinkRepository

class NiumaApplication : Application() {

    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "niuma_workstation.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            // 仅在未来出现未提供迁移的大版本时兜底；正常升级必须写 Migration，避免清空用户数据。
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }

    val linkRepository: LinkRepository by lazy {
        LinkRepository(database, database.linkDao())
    }

    val extraRepository: ExtraRepository by lazy {
        ExtraRepository(database.accountDao(), database.scheduleDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val backupManager: BackupManager by lazy { BackupManager(this) }
}
