package com.niuma.workstation.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {

    @Query("SELECT * FROM links ORDER BY pinned DESC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links ORDER BY pinned DESC, sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<LinkEntity>

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun getById(id: Long): LinkEntity?

    @Query("SELECT * FROM links WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): LinkEntity?

    @Query("SELECT * FROM links WHERE remoteKey = :key LIMIT 1")
    suspend fun getByRemoteKey(key: String): LinkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: LinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(links: List<LinkEntity>)

    @Delete
    suspend fun delete(link: LinkEntity)

    @Query("UPDATE links SET openCount = openCount + 1, lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun recordOpen(id: Long, openedAt: Long = System.currentTimeMillis())

    @Query("UPDATE links SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE links SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM links")
    suspend fun maxSortOrder(): Int

    @Query("DELETE FROM links")
    suspend fun clearAll()
}
