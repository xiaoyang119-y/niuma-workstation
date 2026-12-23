package com.niuma.workstation.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.components.glassCard
import com.niuma.workstation.ui.theme.CyanAccent
import com.niuma.workstation.ui.theme.PurplePrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(viewModel: LinkViewModel, dark: Boolean) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val links = state.links
    val totalOpens = links.sumOf { it.openCount }
    val usedLinks = links.count { it.openCount > 0 }
    val highFrequency = links.count { it.openCount >= 5 }
    val topLinks = links.sortedByDescending { it.openCount }.take(8)
    val recentLinks = links.filter { it.lastOpenedAt != null }
        .sortedByDescending { it.lastOpenedAt }
        .take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("使用统计", style = MaterialTheme.typography.headlineMedium)
            Text(
                "数据只保存在本机，统计打开次数和最近访问时间",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("总打开", totalOpens.toString(), PurplePrimary, Modifier.weight(1f), dark)
                StatCard("用过的入口", usedLinks.toString(), CyanAccent, Modifier.weight(1f), dark)
                StatCard("高频", highFrequency.toString(), Color(0xFFFFB020), Modifier.weight(1f), dark)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassCard(dark, 24.dp)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BarChart, null, tint = PurplePrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("使用次数排行", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(18.dp))

                if (topLinks.none { it.openCount > 0 }) {
                    EmptyChart()
                } else {
                    BarChart(topLinks.filter { it.openCount > 0 }, dark)
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassCard(dark, 24.dp)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("最近打开", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                if (recentLinks.isEmpty()) {
                    Text(
                        "还没有打开记录，去首页点一个图标吧。",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        }

        if (recentLinks.isNotEmpty()) {
            items(recentLinks, key = { "recent-${it.id}" }) { link ->
                RecentRow(link, dark)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier, dark: Boolean) {
    Column(
        modifier = modifier
            .glassCard(dark, 20.dp)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
        )
    }
}

@Composable
private fun BarChart(links: List<LinkEntity>, dark: Boolean) {
    val max = (links.maxOfOrNull { it.openCount } ?: 1).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        links.take(7).forEach { link ->
            val fraction = link.openCount.toFloat() / max
            Column(
                modifier = Modifier.weight(1f).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    link.openCount.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((105 * fraction).coerceAtLeast(8f).dp)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(PurplePrimary, CyanAccent.copy(alpha = 0.72f))
                            )
                        )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    link.title.take(4),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
                )
            }
        }
    }
}

@Composable
private fun EmptyChart() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.LocalFireDepartment,
            contentDescription = null,
            tint = Color(0xFFFFB020).copy(alpha = 0.7f),
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text("打开链接后，这里会生成频率柱状图")
    }
}

@Composable
private fun RecentRow(link: LinkEntity, dark: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 18.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(link.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                formatTime(link.lastOpenedAt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f)
            )
        }
        Text(
            "${link.openCount} 次",
            color = PurplePrimary,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatTime(time: Long?): String {
    if (time == null) return "尚未打开"
    val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return sdf.format(Date(time))
}

@Composable
private fun Modifier.statusBarPadding(): Modifier =
    windowInsetsPadding(WindowInsets.statusBars)
