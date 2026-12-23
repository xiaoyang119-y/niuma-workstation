package com.niuma.workstation.data.repo

import androidx.room.withTransaction
import com.niuma.workstation.data.db.AppDatabase
import com.niuma.workstation.data.db.LinkDao
import com.niuma.workstation.data.db.LinkEntity
import kotlinx.coroutines.flow.Flow

class LinkRepository(
    private val database: AppDatabase,
    private val dao: LinkDao
) {
    val links: Flow<List<LinkEntity>> = dao.observeAll()

    suspend fun getById(id: Long): LinkEntity? = dao.getById(id)

    suspend fun findByUrl(url: String): LinkEntity? = dao.getByUrl(url)

    suspend fun findByRemoteKey(key: String): LinkEntity? = dao.getByRemoteKey(key)

    suspend fun save(link: LinkEntity): Long {
        return if (link.id == 0L) {
            val order = dao.maxSortOrder() + 1
            dao.upsert(link.copy(sortOrder = order))
        } else {
            dao.upsert(link)
            link.id
        }
    }

    suspend fun delete(link: LinkEntity) = dao.delete(link)

    suspend fun recordOpen(id: Long) = dao.recordOpen(id)

    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)

    /**
     * 拖拽过程中列表库会连续回调相邻位置交换。
     * 直接交换两条记录的 sortOrder，简单且能保证重启后顺序保留。
     */
    suspend fun swapByIndex(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val current = dao.getAllOnce()
        if (fromIndex !in current.indices || toIndex !in current.indices) return

        val from = current[fromIndex]
        val to = current[toIndex]
        database.withTransaction {
            dao.updateSortOrder(from.id, to.sortOrder)
            dao.updateSortOrder(to.id, from.sortOrder)
        }
    }

    suspend fun replaceAll(links: List<LinkEntity>) {
        database.withTransaction {
            dao.clearAll()
            dao.upsertAll(links)
        }
    }
}
