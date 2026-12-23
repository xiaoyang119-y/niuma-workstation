package com.niuma.workstation.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {

    @Query("SELECT * FROM schedules ORDER BY startAt ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE startAt >= :from AND startAt < :to ORDER BY startAt ASC")
    fun observeRange(from: Long, to: Long): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY startAt ASC LIMIT :limit")
    suspend fun getUpcoming(limit: Int): List<ScheduleEntity>

    @Query(
        """
        SELECT * FROM schedules
        WHERE done = 0 AND startAt >= :from
        ORDER BY startAt ASC
        LIMIT 1
        """
    )
    fun observeNext(from: Long): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun getById(id: Long): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)
}
