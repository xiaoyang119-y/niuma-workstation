package com.niuma.workstation.ui.home

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.data.db.ScheduleEntity
import com.niuma.workstation.data.prefs.SortMode
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.accounts.AccountSheet
import com.niuma.workstation.ui.components.glassCard
import com.niuma.workstation.ui.components.pressScale
import com.niuma.workstation.ui.theme.AmberHeat
import com.niuma.workstation.util.IconStyle
import com.niuma.workstation.util.NiuMaQuotes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import java.io.File

@Composable
fun HomeScreen(
    viewModel: LinkViewModel,
    dark: Boolean,
    onOpenInternal: (Long) -> Unit,
    onOpenSchedule: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nextSchedule by viewModel.nextSchedule.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var sortArmed by remember { mutableStateOf(false) }
    var accountLink by remember { mutableStateOf<LinkEntity?>(null) }
    var manualQuote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.settings.onlineQuoteEnabled) {
        viewModel.refreshOnlineQuote()
    }

    LaunchedEffect(state.settings.onlineQuote, state.settings.remoteQuotes) {
        manualQuote = null
    }

    val quote = manualQuote ?: when {
        state.settings.remoteQuotes.isNotEmpty() ->
            NiuMaQuotes.dailyQuote(state.settings.remoteQuotes)
        state.settings.onlineQuote.isNotBlank() -> state.settings.onlineQuote
        else -> NiuMaQuotes.dailyQuote()
    }
    val upcomingSchedule = nextSchedule
    val canDrag = state.settings.sortMode == SortMode.MANUAL &&
        state.query.isBlank() && state.selectedTag == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPaddingCompat()
            .padding(horizontal = 18.dp)
    ) {
        HomeHeader(count = state.links.size, onAdd = viewModel::openCreateEditor)

        Spacer(Modifier.height(14.dp))

        SearchBox(
            query = state.query,
            onQueryChange = viewModel::setQuery,
            dark = dark
        )

        Spacer(Modifier.height(12.dp))

        SortRow(
            sortMode = state.settings.sortMode,
            onSortChange = viewModel::setSortMode,
            canManualSort = canDrag,
            sortArmed = sortArmed,
            onToggleSortArmed = { sortArmed = !sortArmed }
        )

        if (state.allTags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TagRow(
                tags = state.allTags,
                selected = state.selectedTag,
                onSelect = viewModel::selectTag
            )
        }

        Spacer(Modifier.height(10.dp))

        DailyQuoteCard(
            quote = quote,
            dark = dark,
            onRefresh = {
                manualQuote = if (state.settings.remoteQuotes.isNotEmpty()) {
                    NiuMaQuotes.randomQuote(state.settings.remoteQuotes)
                } else {
                    NiuMaQuotes.randomQuote()
                }
                viewModel.refreshOnlineQuote(force = true)
            }
        )

        if (upcomingSchedule != null) {
            Spacer(Modifier.height(10.dp))
            NextScheduleCard(upcomingSchedule, dark, onOpenSchedule)
        }

        if (canDrag && sortArmed) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassCard(dark, 16.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "长按任意图标拖动排序，顺序会自动保存",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { sortArmed = false }) { Text("完成") }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (state.links.isEmpty()) {
            EmptyState(
                hasAnyLink = state.query.isBlank() && state.selectedTag == null,
                onAdd = viewModel::openCreateEditor
            )
        } else {
            LinkGrid(
                links = state.links,
                canDrag = canDrag,
                sortArmed = sortArmed,
                dark = dark,
                onOpen = { link ->
                    viewModel.recordOpen(link.id)
                    if (state.settings.openInExternalBrowser) {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link.url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    } else {
                        onOpenInternal(link.id)
                    }
                },
                onEdit = viewModel::openEditEditor,
                onDelete = viewModel::delete,
                onTogglePin = viewModel::togglePinned,
                onManageAccounts = { accountLink = it },
                onMove = viewModel::move
            )
        }
    }

    if (accountLink != null) {
        AccountSheet(
            link = accountLink!!,
            viewModel = viewModel,
            onDismiss = { accountLink = null }
        )
    }
}

@Composable
private fun HomeHeader(count: Int, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "牛马的工位",
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium
            )
            Text(
                text = if (count > 0) "今天也别迷路，$count 个常用入口" else "把常用网站摆成你的应用抽屉",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
            )
        }
        Box(
            modifier = Modifier
                .size(46.dp)
                .glassCard(dark = isAppDarkTheme(), cornerRadius = 16.dp)
                .clickableNoRipple(onAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "添加链接", tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SearchBox(query: String, onQueryChange: (String) -> Unit, dark: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 20.dp)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
        )
        Spacer(Modifier.width(10.dp))
        androidx.compose.material3.TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索名称、网址或标签") },
            singleLine = true,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SortRow(
    sortMode: SortMode,
    onSortChange: (SortMode) -> Unit,
    canManualSort: Boolean,
    sortArmed: Boolean,
    onToggleSortArmed: () -> Unit
) {
    val modes = listOf(
        SortMode.MANUAL to "手动",
        SortMode.FREQUENCY to "频率",
        SortMode.RECENT to "最近",
        SortMode.ADDED to "添加"
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(modes) { (mode, label) ->
            FilterChip(
                selected = sortMode == mode,
                onClick = { onSortChange(mode) },
                label = { Text(label) },
                leadingIcon = if (mode == SortMode.FREQUENCY && sortMode == mode) {
                    { Icon(Icons.Rounded.LocalFireDepartment, null, modifier = Modifier.size(15.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors()
            )
        }
        if (canManualSort) {
            item {
                FilterChip(
                    selected = sortArmed,
                    onClick = onToggleSortArmed,
                    label = { Text(if (sortArmed) "拖动中" else "排序") },
                    leadingIcon = { Icon(Icons.Rounded.DragIndicator, null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
private fun TagRow(tags: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("全部标签") }
            )
        }
        items(tags) { tag ->
            FilterChip(
                selected = selected == tag,
                onClick = { onSelect(if (selected == tag) null else tag) },
                label = { Text("#$tag") }
            )
        }
    }
}

@Composable
private fun LinkGrid(
    links: List<LinkEntity>,
    canDrag: Boolean,
    sortArmed: Boolean,
    dark: Boolean,
    onOpen: (LinkEntity) -> Unit,
    onEdit: (LinkEntity) -> Unit,
    onDelete: (LinkEntity) -> Unit,
    onTogglePin: (LinkEntity) -> Unit,
    onManageAccounts: (LinkEntity) -> Unit,
    onMove: suspend (Int, Int) -> Unit
) {
    val gridState = rememberLazyGridState()
    val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        onMove(from.index, to.index)
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 92.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        gridItems(items = links, key = { it.id }) { link ->
            ReorderableItem(reorderableState, key = link.id) { isDragging ->
                LinkCard(
                    link = link,
                    dark = dark,
                    dragging = isDragging,
                    showDragHandle = false,
                    onOpen = { onOpen(link) },
                    onEdit = { onEdit(link) },
                    onDelete = { onDelete(link) },
                    onTogglePin = { onTogglePin(link) },
                    onManageAccounts = { onManageAccounts(link) },
                    sortArmed = sortArmed,
                    dragHandleModifier = if (canDrag && sortArmed) {
                        Modifier.longPressDraggableHandle()
                    } else {
                        Modifier
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkCard(
    link: LinkEntity,
    dark: Boolean,
    dragging: Boolean,
    showDragHandle: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
    onManageAccounts: () -> Unit,
    sortArmed: Boolean,
    dragHandleModifier: Modifier
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val heat = IconStyle.heatLevel(link.openCount)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .pressScale(interactionSource, if (dragging) 1.06f else 0.92f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = if (sortArmed) ({}) else onOpen,
                onLongClick = if (sortArmed) null else ({ menuExpanded = true })
            )
            .then(dragHandleModifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            LinkIconTile(link = link, dark = dark)

            if (link.openCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFF7A59), AmberHeat)
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (link.openCount > 99) "99+" else link.openCount.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (link.pinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC111827)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = "已置顶",
                        tint = AmberHeat,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            if (showDragHandle) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xCC2A3558) else Color(0xCCFFFFFF))
                        .then(dragHandleModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.DragIndicator,
                        contentDescription = "拖拽排序",
                        modifier = Modifier.size(14.dp),
                        tint = androidx.compose.material3.MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box {
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("打开") },
                        onClick = { menuExpanded = false; onOpen() },
                        leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        onClick = { menuExpanded = false; onEdit() },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (link.pinned) "取消置顶" else "置顶") },
                        onClick = { menuExpanded = false; onTogglePin() },
                        leadingIcon = { Icon(Icons.Rounded.PushPin, null) }
                    )
                    DropdownMenuItem(
                        text = { Text("账号密码") },
                        onClick = { menuExpanded = false; onManageAccounts() },
                        leadingIcon = { Icon(Icons.Rounded.Key, null) }
                    )
                    DropdownMenuItem(
                        text = { Text("删除", color = Color(0xFFEF4444)) },
                        onClick = { menuExpanded = false; onDelete() },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFEF4444)) }
                    )
                }
            }
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = link.title,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth()
        )

        if (heat > 0) {
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = AmberHeat,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = if (heat >= 2) "高频" else "常用",
                    fontSize = 9.sp,
                    color = AmberHeat,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DailyQuoteCard(quote: String, dark: Boolean, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 22.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "今日牛马宣言",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            Text(
                quote,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Rounded.Refresh, contentDescription = "换一句")
        }
    }
}

@Composable
private fun NextScheduleCard(
    schedule: ScheduleEntity,
    dark: Boolean,
    onClick: () -> Unit
) {
    val time = remember(schedule.startAt, schedule.allDay) {
        if (schedule.allDay) {
            SimpleDateFormat("M月d日 全天", Locale.CHINA).format(Date(schedule.startAt))
        } else {
            SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(schedule.startAt))
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(dark, 20.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.EventNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("下一项安排 · $time", style = MaterialTheme.typography.labelMedium)
            Text(
                schedule.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text("日程", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun LinkIconTile(link: LinkEntity, dark: Boolean) {
    val gradient = IconStyle.gradient(link.colorSeed.ifBlank { link.url })
    var imageFailed by remember(link.id, link.iconData) { mutableStateOf(false) }
    val showImage = !imageFailed &&
        link.iconType != LinkEntity.ICON_LETTER &&
        !link.iconData.isNullOrBlank()

    Box(
        modifier = Modifier
            .size(64.dp)
            .glassCard(dark, cornerRadius = 20.dp)
            .padding(0.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            if (showImage) {
                val model = when (link.iconType) {
                    LinkEntity.ICON_CUSTOM -> File(link.iconData!!)
                    else -> link.iconData
                }
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(model)
                        .crossfade(true)
                        .build(),
                    contentDescription = link.title,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (link.iconType == LinkEntity.ICON_FAVICON) 9.dp else 0.dp)
                )
            } else {
                Text(
                    text = IconStyle.initial(link.title, link.url),
                    color = Color.White,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 顶部高光，增强“应用图标”质感
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun EmptyState(hasAnyLink: Boolean, onAdd: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(bottom = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .glassCard(isAppDarkTheme(), 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = null,
                modifier = Modifier.size(42.dp),
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (hasAnyLink) "工位还是空的" else "没有匹配的链接",
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (hasAnyLink) "添加第一个网址，自动生成专属图标" else "换个关键词或清除标签筛选试试",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            textAlign = TextAlign.Center
        )
        if (hasAnyLink) {
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .glassCard(isAppDarkTheme(), 18.dp)
                    .clickableNoRipple(onAdd)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, null, tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("添加链接", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/* 一些只在本文件使用的小扩展，避免引入额外 accompanist 依赖。 */

@Composable
private fun isAppDarkTheme(): Boolean =
    androidx.compose.foundation.isSystemInDarkTheme()

@Composable
private fun Modifier.statusBarsPaddingCompat(): Modifier =
    windowInsetsPadding(WindowInsets.statusBars)

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    return clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
    )
}
