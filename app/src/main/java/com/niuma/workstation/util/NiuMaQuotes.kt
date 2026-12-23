package com.niuma.workstation.util

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 本地精选“给牛马的话”。
 *
 * 数据策略：默认离线可用、内容可控、加载快；远程 JSON 配置中的 quotes 可覆盖/补充。
 * 不依赖第三方文案 API，避免广告、不稳定和内容不可控。
 */
object NiuMaQuotes {

    val localQuotes = listOf(
        "牛马不是命，是暂时没找到自己的草原。",
        "今天多存一个链接，明天少走一段弯路。",
        "老板画的饼别当真，自己攒的工具才是粮。",
        "工位可以小，效率不能低。",
        "你不是在摸鱼，你是在给灵感留呼吸空间。",
        "重复的事交给工具，珍贵的精力留给判断。",
        "先把入口整理好，再谈改变世界。",
        "牛马的尽头不是加班，是拥有自己的工作台。",
        "别慌，大佬也是从复制粘贴开始的。",
        "今天的每一次打开，都在训练未来的自动化。",
        "工作像导航，偏航了就重新规划路线。",
        "能一键找到的，就别再翻聊天记录。",
        "努力很重要，但方向和工具能让努力便宜点。",
        "你可以低头赶路，也要记得抬头看路。",
        "把常用的一切放近一点，把无意义的重复删远一点。",
        "所谓高效，就是少在不同网页之间迷路。",
        "今天当牛马，明天当自己的管理员。",
        "链接收藏得整齐，思路也会跟着整齐。",
        "不是你记性差，是入口还没聚合成抽屉。",
        "先完成，再完美；先打开，再优化。",
        "打鸡血不如打地基，工作台就是你的地基。",
        "每一个高频网站，都值得有自己的图标。",
        "别让浏览器标签页成为你的精神内耗。",
        "休息不是偷懒，是为了让系统继续运行。",
        "你不需要更努力地找资料，你需要更好的入口。",
        "把复杂留给系统，把简单留给自己。",
        "牛马也有春天，前提是先把常用工具安排明白。",
        "今天少点一次搜索，就多赚一分钟专注。",
        "真正的稳定，是你的数据和工具都在自己手里。",
        "工位虽小，装得下野心，也装得下喘息。"
    )

    fun dailyQuote(remote: List<String> = emptyList(), daySeed: Long = todaySeed()): String {
        val all = remote.filter { it.isNotBlank() }.ifEmpty { localQuotes }
        return all[(daySeed % all.size).toInt().coerceAtLeast(0)]
    }

    fun randomQuote(remote: List<String> = emptyList(), seed: Int = kotlin.random.Random.nextInt()): String {
        val all = remote.filter { it.isNotBlank() }.ifEmpty { localQuotes }
        return all[(seed and Int.MAX_VALUE) % all.size]
    }

    private fun todaySeed(): Long {
        return runCatching {
            val epoch = LocalDate.of(2026, 1, 1)
            ChronoUnit.DAYS.between(epoch, LocalDate.now())
        }.getOrDefault(0L)
    }
}
