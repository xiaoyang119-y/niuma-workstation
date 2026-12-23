package com.niuma.workstation.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

/** 抓取到的网页元信息。faviconUrl 可能为空，此时 UI 自动降级为字母图标。 */
data class UrlMetadata(
    val url: String,
    val title: String,
    val faviconUrl: String?,
    val colorSeed: String
)

class LinkMetadataFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetch(rawUrl: String): UrlMetadata = withContext(Dispatchers.IO) {
        val url = normalizeUrl(rawUrl)
        val host = url.host.removePrefix("www.")

        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("网页请求失败：HTTP ${response.code}")
            }
            val html = response.body?.string().orEmpty()
            if (html.isBlank()) {
                return@withContext UrlMetadata(url.toString(), host, fallbackFavicon(url.toString()), host)
            }

            val doc = Jsoup.parse(html, url.toString())

            val title = sequence {
                yield(doc.selectFirst("meta[property=og:title]")?.attr("content"))
                yield(doc.selectFirst("meta[name=twitter:title]")?.attr("content"))
                yield(doc.title())
            }.filterNotNull()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                ?.take(80)
                ?: host

            val favicon = selectFavicon(doc, url.toString()) ?: fallbackFavicon(url.toString())

            UrlMetadata(
                url = url.toString(),
                title = title,
                faviconUrl = favicon,
                colorSeed = host
            )
        }
    }

    /** 只做规范化，不发网络请求；保存链接时使用。 */
    fun normalize(rawUrl: String): String = normalizeUrl(rawUrl).toString()

    private fun normalizeUrl(rawUrl: String): okhttp3.HttpUrl {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotBlank()) { "请输入链接地址" }

        val withScheme = if (
            trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        return withScheme.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("链接格式不正确，请检查后重试")
    }

    private fun selectFavicon(doc: org.jsoup.nodes.Document, baseUrl: String): String? {
        val links = doc.select("link[rel]")
            .filter { element ->
                val rel = element.attr("rel").lowercase()
                rel.contains("icon")
            }
            .mapNotNull { element ->
                val href = element.absUrl("href").ifBlank {
                    element.attr("href")
                }
                href.takeIf { it.isNotBlank() }
            }

        // 高清苹果图标优先，其次普通 icon，最后任意包含 icon 的声明。
        return links.firstOrNull { it.contains("apple-touch", ignoreCase = true) }
            ?: links.firstOrNull { it.contains("icon", ignoreCase = true) }
            ?: links.firstOrNull()
    }

    private fun fallbackFavicon(url: String): String? {
        return runCatching {
            val httpUrl = url.toHttpUrl()
            "${httpUrl.scheme}://${httpUrl.host}/favicon.ico"
        }.getOrNull()
    }
}
