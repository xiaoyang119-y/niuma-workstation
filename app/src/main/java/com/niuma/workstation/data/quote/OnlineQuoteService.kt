package com.niuma.workstation.data.quote

import com.niuma.workstation.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 在线文案源。
 *
 * 优先请求作者自己的 Cloudflare Worker（由服务端调用 AI 生成），
 * 失败后依次尝试公共文案接口，避免单一服务抖动导致首页无更新。
 * AI 平台凭证只能保存在 Worker 服务端，不能写进 APK。
 */
class OnlineQuoteService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    // 首次调用 AI 模型或 Worker 冷启动可能稍慢，给自建接口更长一点的读取时间。
    private val aiClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun fetchRandom(): String? = withContext(Dispatchers.IO) {
        val customUrl = BuildConfig.QUOTE_API_URL.trim()
        if (customUrl.isNotBlank()) {
            val aiQuote = runCatching {
                request(aiClient, customUrl, ::parseQuoteCollection)
            }.getOrNull()
            if (!aiQuote.isNullOrBlank()) {
                return@withContext aiQuote.trim()
            }
        }

        val sources = listOf(
            "https://api.shadiao.pro/du" to ::parseShadiao,
            "https://api.shadiao.pro/chp" to ::parseShadiao,
            "https://api.xygeng.cn/openapi/one" to ::parseXyGeng,
            "https://v1.hitokoto.cn/?c=d&c=i&c=k&min_length=8&max_length=48" to ::parseHitokoto
        )

        for ((url, parser) in sources) {
            val quote = runCatching { request(client, url, parser) }.getOrNull()
            if (!quote.isNullOrBlank()) return@withContext quote.trim()
        }
        null
    }

    private fun request(
        httpClient: OkHttpClient,
        url: String,
        parser: (String) -> String?
    ): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "NiumaWorkstation/Android")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            return parser(body)
        }
    }

    /**
     * 兼容自建 Worker 的多种返回格式：
     * {"quotes":["..."]}、{"quote":"..."}、{"data":{"text":"..."}}。
     */
    private fun parseQuoteCollection(body: String): String? {
        val json = JSONObject(body)

        json.optJSONArray("quotes")?.let { array ->
            val quotes = buildList {
                for (index in 0 until array.length()) {
                    array.optString(index).trim().takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            if (quotes.isNotEmpty()) return quotes.random()
        }

        json.optString("quote").takeIf { it.isNotBlank() }?.let { return it }
        json.optString("content").takeIf { it.isNotBlank() }?.let { return it }

        val data = json.optJSONObject("data")
        return data?.optString("text")?.takeIf { it.isNotBlank() }
            ?: data?.optString("content")?.takeIf { it.isNotBlank() }
    }

    private fun parseShadiao(body: String): String? {
        val json = JSONObject(body)
        return json.optJSONObject("data")?.optString("text")?.takeIf { it.isNotBlank() }
    }

    private fun parseXyGeng(body: String): String? {
        val json = JSONObject(body)
        if (json.optInt("code", 0) != 200) return null
        return json.optJSONObject("data")?.optString("content")?.takeIf { it.isNotBlank() }
    }

    private fun parseHitokoto(body: String): String? {
        val json = JSONObject(body)
        return json.optString("hitokoto").takeIf { it.isNotBlank() }
    }
}
