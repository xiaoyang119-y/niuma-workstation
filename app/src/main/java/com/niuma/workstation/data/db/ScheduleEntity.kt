package com.niuma.workstation.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 日程安排。allDay=true 时只使用 startAt 所在日期。
 * reminderMinutes 为提前提醒分钟数；0 表示不提醒。
 */
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val startAt: Long,
    val endAt: Long? = null,
    val allDay: Boolean = false,
    val reminderMinutes: Int = 0,
    val done: Boolean = false,
    val colorSeed: String = "#6D5DF6",
    val createdAt: Long = System.currentTimeMillis()
)
