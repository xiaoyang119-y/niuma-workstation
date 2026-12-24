package com.niuma.workstation.data.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
    val force: Boolean
)

enum class ApkInstallResult {
    STARTED,
    NEED_INSTALL_PERMISSION,
    APK_NOT_FOUND
}

/**
 * 应用内更新检查。
 *
 * 远程 JSON 可直接包含 update 节点，也可以使用独立更新清单：
 * {
 *   "update": {
 *     "versionCode": 4,
 *     "versionName": "3.0.1",
 *     "apkUrl": "https://.../app.apk",
 *     "notes": "修复问题",
 *     "force": false
 *   }
 * }
 *
 * 这不是 dex 热修复；下载完成后仍需用户确认安装 APK。
 */
class AppUpdateManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun check(configUrl: String, currentVersionCode: Int): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            if (configUrl.isBlank()) return@withContext null
            val request = Request.Builder().url(configUrl).header("Accept", "application/json").build()
            val text = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("更新检查失败：HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
            parse(JSONObject(text), currentVersionCode)
        }

    fun parse(root: JSONObject, currentVersionCode: Int): AppUpdateInfo? {
        val update = root.optJSONObject("update") ?: root
        val code = update.optInt("versionCode", 0)
        val apkUrl = update.optString("apkUrl").ifBlank { update.optString("url") }
        if (code <= currentVersionCode || apkUrl.isBlank()) return null
        return AppUpdateInfo(
            versionCode = code,
            versionName = update.optString("versionName", code.toString()),
            apkUrl = apkUrl,
            notes = update.optString("notes", "优化体验与稳定性。"),
            force = update.optBoolean("force", false)
        )
    }

    fun enqueueDownload(info: AppUpdateInfo): Long {
        val dir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
        val target = File(dir, "niuma-workstation-${info.versionCode}.apk")
        if (target.exists()) target.delete()

        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("牛马的工位 ${info.versionName}")
            .setDescription("正在下载更新包")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(target))
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val manager = context.getSystemService(DownloadManager::class.java)
        return manager.enqueue(request)
    }

    fun downloadedApk(versionCode: Int): File? {
        val dir = File(context.getExternalFilesDir(null), "updates")
        val file = File(dir, "niuma-workstation-$versionCode.apk")
        return file.takeIf { it.exists() && it.length() > 10_000 }
    }

    /** Android 8.0+ 安装未知来源 APK 前，需要用户授予“安装未知应用”权限。 */
    fun canInstallApk(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownSourceSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun install(file: File) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
