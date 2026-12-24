package com.niuma.workstation.ui.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.update.ApkInstallResult
import com.niuma.workstation.ui.LinkViewModel

@Composable
fun UpdateHost(viewModel: LinkViewModel) {
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    var downloadId by remember { mutableLongStateOf(-1L) }
    val context = androidx.compose.ui.platform.LocalContext.current

    DisposableEffect(downloadId, updateInfo?.versionCode) {
        if (downloadId < 0) return@DisposableEffect onDispose { }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                val info = updateInfo ?: return
                if (id == downloadId) {
                    val result = viewModel.installDownloadedUpdate(info.versionCode)
                    if (result == ApkInstallResult.APK_NOT_FOUND) {
                        Toast.makeText(context, "下载完成，但未找到安装包，请稍后重试", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val info = updateInfo ?: return
    AlertDialog(
        onDismissRequest = { if (!info.force) viewModel.dismissUpdate() },
        title = { Text("发现新版本 v${info.versionName}") },
        text = { Text(info.notes) },
        confirmButton = {
            Button(onClick = {
                when (viewModel.installDownloadedUpdate(info.versionCode)) {
                    ApkInstallResult.STARTED -> Unit
                    ApkInstallResult.NEED_INSTALL_PERMISSION -> Unit
                    ApkInstallResult.APK_NOT_FOUND -> {
                        downloadId = viewModel.startUpdateDownload(info)
                    }
                }
            }) { Text(if (downloadId >= 0) "重新下载" else "下载并安装") }
        },
        dismissButton = {
            if (!info.force) {
                TextButton(onClick = viewModel::dismissUpdate) { Text("以后再说") }
            }
        }
    )
}
