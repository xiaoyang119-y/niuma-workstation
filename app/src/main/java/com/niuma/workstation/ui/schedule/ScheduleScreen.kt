package com.niuma.workstation.ui.schedule

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.db.ScheduleEntity
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.components.glassCard
import com.niuma.workstation.widget.ScheduleWidgetProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ScheduleScreen(viewModel: LinkViewModel, dark: Boolean) {
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedDay by remember { mutableLongStateOf(startOfDay(System.currentTimeMillis())) }
    var editing by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Toast.makeText(context, if (granted) "提醒权限已开启" else "未开启通知，仅能在 App 内查看日程", Toast.LENGTH_SHORT).show()
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun pinWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, ScheduleWidgetProvider::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(context, "当前桌面不支持自动添加，请长按桌面手动添加“牛马日程”小组件", Toast.LENGTH_LONG).show()
        }
    }

    val daySchedules = schedules
        .filter { isSameDay(it.startAt, selectedDay) }
        .sortedWith(compareBy({ it.done }, { it.startAt }))

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 58.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("日程安排", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "把今天的仗排明白，到点提醒，桌面也能看。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
                )
            }

            item { WeekStrip(selectedDay, onSelect = { selectedDay = it }) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            requestNotificationPermission()
                            editing = null
                            showEditor = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("新建日程")
                    }
                    FilterChip(
                        selected = false,
                        onClick = { pinWidget() },
                        label = { Text("桌面组件") },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(17.dp)) }
                    )
                }
            }

            if (daySchedules.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassCard(dark, 24.dp)
                            .padding(vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("今天还没有安排", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("不是没活，是还没记下来。", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f))
                    }
                }
            }

            items(daySchedules, key = { it.id }) { schedule ->
                ScheduleRow(
                    schedule = schedule,
                    dark = dark,
                    onToggle = { viewModel.toggleScheduleDone(schedule) },
                    onDelete = { viewModel.deleteSchedule(schedule) },
                    onClick = {
                        editing = schedule
                        showEditor = true
                    }
                )
            }
        }

        FloatingActionButton(
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 104.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "新建日程", tint = MaterialTheme.colorScheme.onPrimary)
        }
    }

    if (showEditor) {
        ScheduleEditorSheet(
            initial = editing,
            defaultDay = selectedDay,
            onDismiss = { showEditor = false },
            onSave = { schedule ->
                requestNotificationPermission()
                viewModel.saveSchedule(schedule)
                showEditor = false
            }
        )
    }
}

@Composable
private fun WeekStrip(selectedDay: Long, onSelect: (Long) -> Unit) {
    val days = remember {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val today = cal.timeInMillis
        (0..6).map { today + it * 86_400_000L }
    }
    val dateFmt = remember { SimpleDateFormat("d", Locale.CHINA) }
    val weekFmt = remember { SimpleDateFormat("EEE", Locale.CHINA) }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        items(days) { day ->
            val selected = isSameDay(day, selectedDay)
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    )
                    .clickable { onSelect(day) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    weekFmt.format(Date(day)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
                )
                Text(
                    dateFmt.format(Date(day)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun ScheduleRow(
    schedule: ScheduleEntity,
    dark: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val time = if (schedule.allDay) "全天" else SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(schedule.startAt))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 20.dp)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggle) {
            Icon(
                if (schedule.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = "完成",
                tint = if (schedule.done) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.42f)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "$time  ${schedule.title}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (schedule.done) TextDecoration.LineThrough else TextDecoration.None,
                color = if (schedule.done) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.42f)
                else MaterialTheme.colorScheme.onBackground
            )
            if (schedule.note.isNotBlank()) {
                Text(
                    schedule.note,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
                )
            }
            if (schedule.reminderMinutes > 0 && !schedule.done) {
                Text(
                    "提前 ${schedule.reminderMinutes} 分钟提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorSheet(
    initial: ScheduleEntity?,
    defaultDay: Long,
    onDismiss: () -> Unit,
    onSave: (ScheduleEntity) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var allDay by remember { mutableStateOf(initial?.allDay ?: false) }
    var reminder by remember { mutableStateOf(initial?.reminderMinutes ?: 15) }
    val calendar = remember {
        Calendar.getInstance().apply {
            timeInMillis = initial?.startAt ?: defaultDay
            if (initial == null) {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    var timeText by remember { mutableStateOf(formatEditorTime(calendar.timeInMillis, allDay)) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial == null) "新建日程" else "编辑日程", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("日程标题") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选）") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("全天", modifier = Modifier.weight(1f))
                Switch(checked = allDay, onCheckedChange = {
                    allDay = it
                    timeText = formatEditorTime(calendar.timeInMillis, it)
                })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                calendar.set(year, month, day)
                                timeText = formatEditorTime(calendar.timeInMillis, allDay)
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(SimpleDateFormat("M月d日", Locale.CHINA).format(Date(calendar.timeInMillis))) }

                if (!allDay) {
                    Button(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    calendar.set(Calendar.HOUR_OF_DAY, hour)
                                    calendar.set(Calendar.MINUTE, minute)
                                    timeText = formatEditorTime(calendar.timeInMillis, false)
                                },
                                calendar.get(Calendar.HOUR_OF_DAY),
                                calendar.get(Calendar.MINUTE),
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(calendar.timeInMillis))) }
                }
            }

            Text("提醒", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(0 to "不提醒", 5 to "5分钟", 15 to "15分钟", 30 to "30分钟", 60 to "1小时")
                items(options) { (value, label) ->
                    FilterChip(
                        selected = reminder == value,
                        onClick = { reminder = value },
                        label = { Text(label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            Toast.makeText(context, "先写个标题", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val start = if (allDay) startOfDay(calendar.timeInMillis) else calendar.timeInMillis
                        onSave(
                            (initial ?: ScheduleEntity(title = "", startAt = start)).copy(
                                title = title.trim(),
                                note = note.trim(),
                                startAt = start,
                                allDay = allDay,
                                reminderMinutes = if (allDay) 0 else reminder
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
            }
        }
    }
}

private fun startOfDay(time: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun isSameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

private fun formatEditorTime(time: Long, allDay: Boolean): String {
    val pattern = if (allDay) "yyyy年M月d日 全天" else "yyyy年M月d日 HH:mm"
    return SimpleDateFormat(pattern, Locale.CHINA).format(Date(time))
}
