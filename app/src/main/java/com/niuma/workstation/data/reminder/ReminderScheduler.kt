package com.niuma.workstation.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.niuma.workstation.data.db.ScheduleEntity

object ReminderScheduler {

    fun schedule(context: Context, schedule: ScheduleEntity) {
        cancel(context, schedule.id)
        if (schedule.done || schedule.reminderMinutes <= 0) return

        val triggerAt = schedule.startAt - schedule.reminderMinutes * 60_000L
        if (triggerAt <= System.currentTimeMillis()) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleReminderReceiver::class.java).apply {
            putExtra(ScheduleReminderReceiver.EXTRA_ID, schedule.id)
            putExtra(ScheduleReminderReceiver.EXTRA_TITLE, schedule.title)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            schedule.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 使用非精确闹钟，避免申请精确闹钟权限；Doze 下可能有少量延迟，适合日程提醒。
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent
        )
    }

    fun cancel(context: Context, scheduleId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
