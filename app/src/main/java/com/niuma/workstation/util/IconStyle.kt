package com.niuma.workstation.util

import androidx.compose.ui.graphics.Color
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.math.absoluteValue

/**
 * 字母图标的稳定视觉规则：
 * 同一个域名每次都得到同一组渐变色，不依赖服务端。
 */
object IconStyle {

    private val palette = listOf(
        Color(0xFF6D5DF6) to Color(0xFF9B7BFF),
        Color(0xFF0EA5E9) to Color(0xFF22D3EE),
        Color(0xFF10B981) to Color(0xFF6EE7B7),
        Color(0xFFF97316) to Color(0xFFFBBF24),
        Color(0xFFEC4899) to Color(0xFFF472B6),
        Color(0xFF8B5CF6) to Color(0xFFD946EF),
        Color(0xFF14B8A6) to Color(0xFF5EEAD4),
        Color(0xFFEF4444) to Color(0xFFFB7185)
    )

    fun domainOf(url: String): String {
        return runCatching {
            val normalized = if (url.contains("://")) url else "https://$url"
            normalized.toHttpUrlOrNull()?.host
                ?.removePrefix("www.")
                .orEmpty()
        }.getOrDefault("")
    }

    fun initial(title: String, url: String): String {
        val cleanedTitle = title.trim()
        if (cleanedTitle.isNotEmpty()) {
            return cleanedTitle.first().uppercaseChar().toString()
        }
        val domain = domainOf(url)
        if (domain.isNotEmpty()) {
            return domain.first().uppercaseChar().toString()
        }
        return "链"
    }

    fun gradient(seed: String): List<Color> {
        if (seed.isBlank()) return palette.first().toList()
        val index = seed.hashCode().absoluteValue % palette.size
        return palette[index].toList()
    }

    /** 高频链接的热度等级：0 普通，1 常用，2 高频。 */
    fun heatLevel(openCount: Int): Int = when {
        openCount >= 20 -> 2
        openCount >= 5 -> 1
        else -> 0
    }
}
