package com.niuma.workstation.data.config

import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.data.net.LinkMetadataFetcher
import com.niuma.workstation.data.repo.LinkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RemoteSyncResult(
    val added: Int,
    val updated: Int,
    val skipped: Int,
    val quotes: List<String>
)

/**
 * 远程 JSON 配置同步。
 *
 * 安全原则：
 * 1. 只新增远程链接，或更新“未被用户手动编辑”的远程链接；
 * 2. 不删除本地链接，不覆盖打开次数、最后打开时间、置顶、排序和账号；
 * 3. 用户编辑过的条目记为 locallyEdited，后续同步跳过其文案覆盖。
 */
class RemoteConfigSyncer(
    private val repository: LinkRepository,
    private val fetcher: LinkMetadataFetcher = LinkMetadataFetcher()
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun sync(configUrl: String): RemoteSyncResult = withContext(Dispatchers.IO) {
        require(configUrl.isNotBlank()) { "请先填写配置地址" }

        val request = Request.Builder()
            .url(configUrl.trim())
            .header("Accept", "application/json")
            .build()

        val text = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("配置请求失败：HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        if (text.isBlank()) error("配置内容为空")

        val root = JSONObject(text)
        val quoteArray = root.optJSONArray("quotes")
        val quotes = if (quoteArray == null) emptyList() else {
            (0 until quoteArray.length()).map { quoteArray.optString(it) }
                .filter { it.isNotBlank() }
        }

        val linkArray = root.optJSONArray("links")
        var added = 0
        var updated = 0
        var skipped = 0

        if (linkArray != null) {
            for (i in 0 until linkArray.length()) {
                val item = linkArray.getJSONObject(i)
                val rawUrl = item.optString("url")
                if (rawUrl.isBlank()) {
                    skipped++
                    continue
                }

                val normalizedUrl = runCatching { fetcher.normalize(rawUrl) }.getOrNull()
                if (normalizedUrl.isNullOrBlank()) {
                    skipped++
                    continue
                }
                val url = normalizedUrl
                val remoteKey = item.optString("key").ifBlank { url }
                val existing = repository.findByRemoteKey(remoteKey)
                    ?: repository.findByUrl(url)

                if (existing == null) {
                    val title = item.optString("title").ifBlank {
                        runCatching { fetcher.fetch(url).title }.getOrDefault(url)
                    }
                    val colorSeed = item.optString("colorSeed").ifBlank {
                        runCatching {
                            android.net.Uri.parse(url).host?.removePrefix("www.").orEmpty()
                        }.getOrDefault(url).ifBlank { url }
                    }
                    val iconType = item.optString("iconType")
                        .ifBlank { LinkEntity.ICON_LETTER }
                    val iconData = item.optString("iconData").ifBlank { null }

                    repository.save(
                        LinkEntity(
                            title = title,
                            url = url,
                            iconType = iconType,
                            iconData = iconData,
                            colorSeed = colorSeed,
                            tags = item.optString("tags"),
                            note = item.optString("note"),
                            source = LinkEntity.SOURCE_REMOTE,
                            remoteKey = remoteKey,
                            locallyEdited = false
                        )
                    )
                    added++
                } else if (existing.source == LinkEntity.SOURCE_REMOTE && !existing.locallyEdited) {
                    val newTitle = item.optString("title").ifBlank { existing.title }
                    repository.save(
                        existing.copy(
                            url = url,
                            title = newTitle,
                            tags = if (item.has("tags")) item.optString("tags") else existing.tags,
                            note = if (item.has("note")) item.optString("note") else existing.note,
                            iconType = item.optString("iconType").ifBlank { existing.iconType },
                            iconData = if (item.has("iconData")) {
                                item.optString("iconData").ifBlank { existing.iconData }
                            } else {
                                existing.iconData
                            },
                            remoteKey = remoteKey
                        )
                    )
                    updated++
                } else {
                    // 用户自建或手动改过：只补 remoteKey 关联，不覆盖内容。
                    if (existing.remoteKey.isNullOrBlank()) {
                        repository.save(existing.copy(remoteKey = remoteKey))
                    }
                    skipped++
                }
            }
        }

        RemoteSyncResult(added, updated, skipped, quotes)
    }
}
