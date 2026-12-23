package com.niuma.workstation.data.repo

import com.niuma.workstation.data.db.AccountDao
import com.niuma.workstation.data.db.AccountEntity
import com.niuma.workstation.data.db.ScheduleDao
import com.niuma.workstation.data.db.ScheduleEntity
import kotlinx.coroutines.flow.Flow

class ExtraRepository(
    private val accountDao: AccountDao,
    private val scheduleDao: ScheduleDao
) {
    fun accounts(linkId: Long): Flow<List<AccountEntity>> = accountDao.observeByLink(linkId)
    suspend fun accountsOnce(linkId: Long) = accountDao.getByLink(linkId)
    suspend fun saveAccount(account: AccountEntity) = accountDao.upsert(account)
    suspend fun deleteAccount(account: AccountEntity) = accountDao.delete(account)
    suspend fun markAccountUsed(id: Long) = accountDao.markUsed(id)

    val schedules: Flow<List<ScheduleEntity>> = scheduleDao.observeAll()
    fun observeNextSchedule(from: Long = System.currentTimeMillis() - 30 * 60_000L) =
        scheduleDao.observeNext(from)
    suspend fun upcomingSchedules(limit: Int = 5) = scheduleDao.getUpcoming(limit)
    suspend fun getSchedule(id: Long) = scheduleDao.getById(id)
    suspend fun saveSchedule(schedule: ScheduleEntity) = scheduleDao.upsert(schedule)
    suspend fun deleteSchedule(schedule: ScheduleEntity) = scheduleDao.delete(schedule)
}
