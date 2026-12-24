package com.niuma.workstation.ui.settings

import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    var importUri by remember { mutableStateOf<Uri?>(null) }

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
        Spacer(Modifier.height(4.dp))
        Text("设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "浏览、安全、备份和更新都在这里管理。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
        )

        SettingsSection(title = "浏览与排序", dark = dark) {
            IconSwitchRow(
                icon = Icons.Rounded.OpenInBrowser,
                title = "系统浏览器打开",
                description = "关闭后使用内置浏览器，保留进度条、返回、刷新和账号填充。",
                checked = state.settings.openInExternalBrowser,
                onCheckedChange = viewModel::setExternalBrowser
            )

            SectionDivider()

            IconTitleRow(
                icon = Icons.Rounded.Sort,
                title = "首页排序"
            )
            Spacer(Modifier.height(10.dp))
            val modes = listOf(
                SortMode.MANUAL to "手动",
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
                        val selected = state.settings.sortMode == mode
                        TextButton(
                            onClick = { viewModel.setSortMode(mode) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = if (selected) {
                                androidx.compose.material3.ButtonDefaults.textButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                )
                            } else {
                                androidx.compose.material3.ButtonDefaults.textButtonColors()
                            }
                        ) {
                            Text(
                                label,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                    if (rowModes.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            SectionDivider()

            IconSwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "在线每日一言",
                description = "优先获取在线 AI 文案，失败时自动使用公共文案和本地句子。",
                checked = state.settings.onlineQuoteEnabled,
                onCheckedChange = viewModel::setOnlineQuoteEnabled
            )
        }

        SettingsSection(title = "安全与隐私", dark = dark) {
            IconSwitchRow(
                icon = Icons.Rounded.Lock,
                title = "启动应用锁",
                description = "进入应用或从后台返回时，使用指纹、面容或锁屏密码验证。",
                checked = appLockEnabled,
                onCheckedChange = viewModel::setAppLockEnabled
            )
            SectionDivider()
            Bullet("账号密码使用 Android Keystore 加密后保存在本机。")
            Bullet("链接、日程、统计和排序均保存在本地 Room 数据库。")
            Bullet("网络仅用于抓取网页信息、在线文案和应用更新。")
        }

        SettingsSection(title = "应用更新", dark = dark) {
            IconTitleRow(
                icon = Icons.Rounded.Download,
                title = "牛马的工位 v${BuildConfig.VERSION_NAME}"
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "更新地址已内置。发现新版本后会在启动时提示，也可以随时手动检查。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { viewModel.checkAppUpdate() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("检查更新")
            }
        }

        SettingsSection(title = "数据备份", dark = dark) {
            Text(
                "导出 JSON 可备份链接、标签、统计、置顶状态和自定义图标。覆盖升级会保留账号和日程；账号密文绑定本机密钥，暂不支持通过 JSON 跨设备迁移。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        val name = "niuma_backup_${
                            SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        }.json"
                        exportLauncher.launch(name)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Download, null)
                    Spacer(Modifier.width(6.dp))
                    Text("导出")
                }

                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Upload, null)
                    Spacer(Modifier.width(6.dp))
                    Text("导入")
                }
            }
        }

        SettingsSection(title = "兼容说明", dark = dark) {
            IconTitleRow(icon = Icons.Rounded.Info, title = "运行环境")
            Spacer(Modifier.height(8.dp))
            Bullet("首次启动为空，不会预置测试链接。")
            Bullet("支持 Android 8.0 及以上版本。")
            Bullet("日程提醒和桌面小组件受系统后台策略影响，不提醒时请检查通知和后台运行权限。")
            Bullet("内置浏览器可填充常见登录表单；复杂验证码、跨域 iframe 和多步登录可能需要手动完成。")
        }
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
private fun SettingsSection(
    title: String,
    dark: Boolean,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 24.dp)
            .padding(18.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun IconTitleRow(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IconSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(16.dp))
    androidx.compose.material3.HorizontalDivider(
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    )
    Spacer(Modifier.height(16.dp))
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
