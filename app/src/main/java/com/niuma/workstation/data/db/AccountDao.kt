package com.niuma.workstation.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE linkId = :linkId ORDER BY lastUsedAt DESC, id ASC")
    fun observeByLink(linkId: Long): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE linkId = :linkId ORDER BY lastUsedAt DESC, id ASC")
    suspend fun getByLink(linkId: Long): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity): Long

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("UPDATE accounts SET lastUsedAt = :time WHERE id = :id")
    suspend fun markUsed(id: Long, time: Long = System.currentTimeMillis())
}
