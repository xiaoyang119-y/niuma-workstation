package com.niuma.workstation.ui.settings

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.BuildConfig
import com.niuma.workstation.data.prefs.SortMode
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.components.glassCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: LinkViewModel, dark: Boolean) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var configUrl by remember(state.settings.configUrl) { mutableStateOf(state.settings.configUrl) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableStateOf(0) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportJson) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { importUri = it } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("设置", style = MaterialTheme.typography.headlineMedium)

        SettingCard(dark) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.OpenInBrowser, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("使用系统浏览器打开", fontWeight = FontWeight.SemiBold)
                    Text(
                        "关闭后使用应用内置 WebView，保留进度条、返回和分享",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
                    )
                }
                Switch(
                    checked = state.settings.openInExternalBrowser,
                    onCheckedChange = viewModel::setExternalBrowser
                )
            }
        }

        SettingCard(dark) {
            Text("默认排序", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            val modes = listOf(
                SortMode.MANUAL to "手动排序",
                SortMode.FREQUENCY to "使用频率",
                SortMode.RECENT to "最近使用",
                SortMode.ADDED to "添加时间"
            )
            modes.chunked(2).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowModes.forEach { (mode, label) ->
                        TextButton(
                            onClick = { viewModel.setSortMode(mode) },
                            modifier = Modifier.weight(1f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            colors = if (state.settings.sortMode == mode) {
                                androidx.compose.material3.ButtonDefaults.textButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                )
                            } else {
                                androidx.compose.material3.ButtonDefaults.textButtonColors()
                            }
                        ) {
                            Text(label)
                        }
                    }
                    if (rowModes.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        SettingCard(dark) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("在线每日文案", fontWeight = FontWeight.SemiBold)
                    Text(
                        "开启后自动获取在线更新的扎心文案；网络失败时使用本地文案。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
                    )
                }
                Switch(
                    checked = state.settings.onlineQuoteEnabled,
                    onCheckedChange = viewModel::setOnlineQuoteEnabled
                )
            }
        }

        SettingCard(dark) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Download, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("应用更新", fontWeight = FontWeight.SemiBold)
                    Text(
                        "启动时自动检查，也可以手动检查并下载覆盖安装。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
                    )
                }
                TextButton(onClick = { viewModel.checkAppUpdate() }) {
                    Text("检查")
                }
            }
        }

        SettingCard(dark) {
            Text("数据备份", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "导出 JSON 可迁移链接、统计、置顶状态；自定义图标会转成 Base64 一并保存。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    onClick = {
                        val name = "niuma_backup_${
                            SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        }.json"
                        exportLauncher.launch(name)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .glassCard(dark, 16.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Download, null)
                    Spacer(Modifier.width(6.dp))
                    Text("导出")
                }

                TextButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier
                        .weight(1f)
                        .glassCard(dark, 16.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Upload, null)
                    Spacer(Modifier.width(6.dp))
                    Text("导入")
                }
            }
        }

        SettingCard(dark) {
            Text("隐私与兼容", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Bullet("首次启动为空，不预置任何测试链接。")
            Bullet("网络仅用于抓取网页标题、favicon 和打开网页。")
            Bullet("链接、日程和统计保存在 Room 本地数据库；账号密码经 Android Keystore 加密。")
            Bullet("日程提醒仅在本机调度，通知权限可随时在系统设置中关闭。")
            Bullet("支持 Android 8.0 及以上；低版本自动使用模拟玻璃渐变。")
        }

        Text(
            text = "牛马的工位 v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.42f),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    versionTapCount += 1
                    if (versionTapCount >= 7) {
                        versionTapCount = 0
                        showAdminPanel = true
                    }
                }
                .padding(vertical = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (showAdminPanel) {
        AlertDialog(
            onDismissRequest = { showAdminPanel = false },
            title = { Text("管理员配置") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "此入口仅用于远程文案、推荐链接和应用内更新清单；普通用户无需填写。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = configUrl,
                        onValueChange = { configUrl = it },
                        label = { Text("远程 JSON / 更新清单 URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.settings.lastSyncAt?.let { time ->
                        Text(
                            "上次同步：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(time))}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setConfigUrl(configUrl)
                    viewModel.syncRemoteConfig()
                    viewModel.checkAppUpdate(silent = true)
                }) { Text("保存并同步") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.checkAppUpdate() }) { Text("检查更新") }
                    TextButton(onClick = { showAdminPanel = false }) { Text("关闭") }
                }
            }
        )
    }

    if (importUri != null) {
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text("导入备份？") },
            text = { Text("导入会用备份内容覆盖当前全部链接，建议先导出当前数据。") },
            confirmButton = {
                TextButton(onClick = {
                    importUri?.let(viewModel::importJson)
                    importUri = null
                }) { Text("覆盖导入") }
            },
            dismissButton = {
                TextButton(onClick = { importUri = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingCard(dark: Boolean, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 24.dp)
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
private fun Bullet(text: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text("· ", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun Modifier.statusBarPadding(): Modifier =
    windowInsetsPadding(WindowInsets.statusBars)
