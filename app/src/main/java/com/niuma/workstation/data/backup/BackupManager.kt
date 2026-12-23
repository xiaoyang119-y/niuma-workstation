package com.niuma.workstation.data.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.niuma.workstation.data.db.LinkEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * JSON 导入导出。
 *
 * 自定义图标原本是私有目录文件，备份时转成 Base64 放进 JSON，
 * 这样只导出一个文件也能完整迁移；favicon 只保存 URL。
 */
class BackupManager(private val context: Context) {

    suspend fun exportTo(uri: Uri, links: List<LinkEntity>): Int = withContext(Dispatchers.IO) {
        val array = JSONArray()

        links.forEach { link ->
            val json = JSONObject()
                .put("id", link.id)
                .put("title", link.title)
                .put("url", link.url)
                .put("iconType", link.iconType)
                .put("iconData", link.iconData)
                .put("colorSeed", link.colorSeed)
                .put("tags", link.tags)
                .put("note", link.note)
                .put("createdAt", link.createdAt)
                .put("lastOpenedAt", link.lastOpenedAt)
                .put("openCount", link.openCount)
                .put("pinned", link.pinned)
                .put("sortOrder", link.sortOrder)

            if (link.iconType == LinkEntity.ICON_CUSTOM && !link.iconData.isNullOrBlank()) {
                runCatching {
                    val bytes = File(link.iconData).readBytes()
                    json.put("iconBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                }
            }
            array.put(json)
        }

        val root = JSONObject()
            .put("app", "牛马的工位")
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("links", array)

        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            output.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("无法写入所选文件")

        links.size
    }

    suspend fun importFrom(uri: Uri): List<LinkEntity> = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: error("无法读取所选文件")

        val root = JSONObject(text)
        val array = root.optJSONArray("links") ?: JSONArray()
        val result = mutableListOf<LinkEntity>()

        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val type = o.optString("iconType", LinkEntity.ICON_LETTER)
            var iconData: String? = o.optString("iconData").ifBlank { null }

            val base64 = o.optString("iconBase64")
            if (type == LinkEntity.ICON_CUSTOM && base64.isNotBlank()) {
                runCatching {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
                    val file = File(dir, "restored_${UUID.randomUUID()}.jpg")
                    file.writeBytes(bytes)
                    iconData = file.absolutePath
                }
            }

            result += LinkEntity(
                id = o.optLong("id", 0L),
                title = o.optString("title", "未命名链接"),
                url = o.optString("url"),
                iconType = type,
                iconData = iconData,
                colorSeed = o.optString("colorSeed"),
                tags = o.optString("tags"),
                note = o.optString("note"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                lastOpenedAt = if (o.isNull("lastOpenedAt")) null else o.optLong("lastOpenedAt"),
                openCount = o.optInt("openCount", 0),
                pinned = o.optBoolean("pinned", false),
                sortOrder = o.optInt("sortOrder", i)
            )
        }

        result
    }
}
