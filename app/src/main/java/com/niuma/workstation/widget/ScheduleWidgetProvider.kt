package com.niuma.workstation.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.niuma.workstation.MainActivity
import com.niuma.workstation.NiumaApplication
import com.niuma.workstation.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_schedule)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val text = runCatching {
                val dao = (context.applicationContext as NiumaApplication).database.scheduleDao()
                val list = dao.getUpcoming(20)
                    .filter { !it.done && it.startAt >= System.currentTimeMillis() - 24 * 3600_000L }
                    .take(4)
                if (list.isEmpty()) {
                    "今天暂无安排\n点一下添加你的下一个目标"
                } else {
                    list.joinToString("\n") { item ->
                        val time = if (item.allDay) "全天" else timeFormat.format(Date(item.startAt))
                        "$time  ${item.title}"
                    }
                }
            }.getOrDefault("日程加载失败")

            views.setTextViewText(R.id.widget_title, "牛马日程")
            views.setTextViewText(R.id.widget_content, text)
            manager.updateAppWidget(widgetId, views)
            pendingResult.finish()
        }
    }

    companion object {
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ScheduleWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
