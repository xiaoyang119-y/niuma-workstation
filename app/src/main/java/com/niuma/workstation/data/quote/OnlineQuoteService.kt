package com.niuma.workstation.data.quote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 在线文案源。
 *
 * 默认依次尝试多个免 Key 公共接口，避免单一服务抖动导致首页无法更新。
 * 若后续部署自己的 AI 文案 Worker，可通过隐藏管理员配置下发 quotes，
 * 不需要把 AI 平台密钥写进 APK。
 */
class OnlineQuoteService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun fetchRandom(): String? = withContext(Dispatchers.IO) {
        val sources = listOf(
            "https://api.shadiao.pro/du" to ::parseShadiao,
            "https://api.shadiao.pro/chp" to ::parseShadiao,
            "https://api.xygeng.cn/openapi/one" to ::parseXyGeng,
            "https://v1.hitokoto.cn/?c=d&c=i&c=k&min_length=8&max_length=48" to ::parseHitokoto
        )

        for ((url, parser) in sources) {
            val quote = runCatching { request(url, parser) }.getOrNull()
            if (!quote.isNullOrBlank()) return@withContext quote.trim()
        }
        null
    }

    private fun request(url: String, parser: (String) -> String?): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "NiumaWorkstation/Android")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            return parser(body)
        }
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
