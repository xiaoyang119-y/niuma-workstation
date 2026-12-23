package com.niuma.workstation.data.icon

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 用户裁剪后的图标保存在应用私有目录，卸载会一起清除，不需要存储权限。
 */
object IconStorage {

    private const val DIR_NAME = "custom_icons"

    suspend fun saveFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val target = File(dir, "icon_${UUID.randomUUID()}.jpg")

        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "无法读取裁剪后的图片" }
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.absolutePath
    }

    fun deleteIfOwned(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        if (file.exists() && file.parentFile?.name == DIR_NAME) {
            runCatching { file.delete() }
        }
    }
}
