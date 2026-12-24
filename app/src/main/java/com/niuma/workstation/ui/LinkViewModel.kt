package com.niuma.workstation.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.niuma.workstation.BuildConfig
import com.niuma.workstation.NiumaApplication
import com.niuma.workstation.data.backup.BackupManager
import com.niuma.workstation.data.config.RemoteConfigSyncer
import com.niuma.workstation.data.db.AccountEntity
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.data.db.ScheduleEntity
import com.niuma.workstation.data.icon.IconStorage
import com.niuma.workstation.data.net.LinkMetadataFetcher
import com.niuma.workstation.data.prefs.AppSettings
import com.niuma.workstation.data.prefs.SettingsRepository
import com.niuma.workstation.data.prefs.SortMode
import com.niuma.workstation.data.quote.OnlineQuoteService
import com.niuma.workstation.data.repo.ExtraRepository
import com.niuma.workstation.data.repo.LinkRepository
import com.niuma.workstation.data.security.CryptoManager
import com.niuma.workstation.data.update.ApkInstallResult
import com.niuma.workstation.data.update.AppUpdateInfo
import com.niuma.workstation.data.update.AppUpdateManager
import com.niuma.workstation.util.IconStyle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 首页搜索、筛选、排序和列表数据的聚合状态。 */
data class HomeUiState(
    val links: List<LinkEntity> = emptyList(),
    val allTags: List<String> = emptyList(),
    val query: String = "",
    val selectedTag: String? = null,
    val settings: AppSettings = AppSettings()
)

/** 添加/编辑底部弹窗状态。 */
data class EditorState(
    val visible: Boolean = false,
    val editingId: Long? = null,
    val url: String = "",
    val title: String = "",
    val note: String = "",
    val tags: String = "",
    val colorSeed: String = "",
    val iconChoice: String = CHOICE_AUTO,
    val iconData: String? = null,
    val fetchedFavicon: String? = null,
    val loadingMeta: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null
) {
    val isEdit: Boolean get() = editingId != null

    companion object {
        /** AUTO 只用于编辑期；保存时会落成 favicon 或 letter。 */
        const val CHOICE_AUTO = "auto"
    }
}

class LinkViewModel(
    app: Application,
    private val repository: LinkRepository,
    private val extraRepository: ExtraRepository,
    private val settingsRepository: SettingsRepository
) : AndroidViewModel(app) {

    private val fetcher = LinkMetadataFetcher()
    private val backupManager = BackupManager(app)
    private val configSyncer = RemoteConfigSyncer(repository, fetcher)
    private val onlineQuoteService = OnlineQuoteService()
    private val updateManager = AppUpdateManager(app)
    private val reorderMutex = Mutex()

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo = _updateInfo.asStateFlow()

    val appLockEnabled = settingsRepository.settings
        .map { it.appLockEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val schedules = extraRepository.schedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val nextSchedule = extraRepository.observeNextSchedule()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val query = MutableStateFlow("")
    private val searchKeyword = query.debounce(120)
    private val selectedTag = MutableStateFlow<String?>(null)
    private val editorState = MutableStateFlow(EditorState())

    private val messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messageFlow = messages.asSharedFlow()

    val editor = editorState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditorState())

    val uiState = combine(
        repository.links,
        query,
        searchKeyword,
        selectedTag,
        settingsRepository.settings
    ) { links, inputKeyword, keyword, tag, settings ->
        val filtered = links.filter { link ->
            val matchQuery = keyword.isBlank() || run {
                val q = keyword.trim().lowercase()
                link.title.lowercase().contains(q) ||
                    link.url.lowercase().contains(q) ||
                    link.tags.lowercase().contains(q) ||
                    link.note.lowercase().contains(q)
            }
            val matchTag = tag == null || splitTags(link.tags).contains(tag)
            matchQuery && matchTag
        }

        val sorted = when (settings.sortMode) {
            SortMode.MANUAL -> filtered // DAO 已按 pinned、sortOrder 排序
            SortMode.FREQUENCY -> filtered.sortedWith(
                compareByDescending<LinkEntity> { it.pinned }
                    .thenByDescending { it.openCount }
                    .thenByDescending { it.lastOpenedAt ?: 0L }
            )
            SortMode.RECENT -> filtered.sortedWith(
                compareByDescending<LinkEntity> { it.pinned }
                    .thenByDescending { it.lastOpenedAt ?: 0L }
                    .thenByDescending { it.createdAt }
            )
            SortMode.ADDED -> filtered.sortedWith(
                compareByDescending<LinkEntity> { it.pinned }
                    .thenByDescending { it.createdAt }
            )
        }

        val tags = links.flatMap { splitTags(it.tags) }
            .distinct()
            .sortedBy { it }

        HomeUiState(
            links = sorted,
            allTags = tags,
            query = inputKeyword,
            selectedTag = tag,
            settings = settings
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun selectTag(tag: String?) {
        selectedTag.value = tag
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch { settingsRepository.setSortMode(mode) }
    }

    fun setExternalBrowser(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setExternalBrowser(enabled) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAppLockEnabled(enabled) }
    }

    fun recordOpen(id: Long) {
        viewModelScope.launch { repository.recordOpen(id) }
    }

    suspend fun getLink(id: Long): LinkEntity? = repository.getById(id)

    fun togglePinned(link: LinkEntity) {
        viewModelScope.launch {
            repository.setPinned(link.id, !link.pinned)
            messages.tryEmit(if (link.pinned) "已取消置顶" else "已置顶")
        }
    }

    fun delete(link: LinkEntity) {
        viewModelScope.launch {
            repository.delete(link)
            if (link.iconType == LinkEntity.ICON_CUSTOM) {
                IconStorage.deleteIfOwned(link.iconData)
            }
            messages.tryEmit("已删除「${link.title}」")
        }
    }

    /** 拖拽排序回调；仅手动排序且无搜索筛选时由 UI 启用。 */
    suspend fun move(fromIndex: Int, toIndex: Int) {
        // 拖拽库可能连续触发相邻交换，加锁避免索引和 sortOrder 写入竞争。
        reorderMutex.withLock {
            repository.swapByIndex(fromIndex, toIndex)
        }
    }

    // ---------------- 添加 / 编辑 ----------------

    fun openCreateEditor() {
        editorState.value = EditorState(visible = true)
    }

    fun openEditEditor(link: LinkEntity) {
        editorState.value = EditorState(
            visible = true,
            editingId = link.id,
            url = link.url,
            title = link.title,
            note = link.note,
            tags = link.tags,
            colorSeed = link.colorSeed,
            iconChoice = link.iconType,
            iconData = link.iconData,
            fetchedFavicon = if (link.iconType == LinkEntity.ICON_FAVICON) link.iconData else null
        )
    }

    fun dismissEditor() {
        editorState.update { EditorState() }
    }

    fun updateUrl(value: String) {
        editorState.update {
            it.copy(
                url = value,
                colorSeed = IconStyle.domainOf(value).ifBlank { it.colorSeed },
                error = null
            )
        }
    }

    fun updateTitle(value: String) {
        editorState.update { it.copy(title = value) }
    }

    fun updateNote(value: String) {
        editorState.update { it.copy(note = value) }
    }

    fun updateTags(value: String) {
        editorState.update { it.copy(tags = value) }
    }

    fun chooseLetterIcon() {
        editorState.update {
            it.copy(iconChoice = LinkEntity.ICON_LETTER, iconData = null)
        }
    }

    fun chooseFaviconIcon() {
        editorState.update {
            it.copy(
                iconChoice = LinkEntity.ICON_FAVICON,
                iconData = it.fetchedFavicon ?: it.iconData
            )
        }
    }

    fun onCustomImageSaved(path: String) {
        editorState.update {
            it.copy(iconChoice = LinkEntity.ICON_CUSTOM, iconData = path)
        }
    }

    /** 主动抓取标题和 favicon。保存时也会兜底调用一次。 */
    fun fetchMetadata() {
        val current = editorState.value
        if (current.url.isBlank()) {
            editorState.update { it.copy(error = "请先输入链接地址") }
            return
        }

        viewModelScope.launch {
            editorState.update { it.copy(loadingMeta = true, error = null) }
            runCatching { fetcher.fetch(current.url) }
                .onSuccess { meta ->
                    editorState.update { state ->
                        val shouldUseFavicon = state.iconChoice != LinkEntity.ICON_LETTER &&
                            state.iconChoice != LinkEntity.ICON_CUSTOM
                        state.copy(
                            url = meta.url,
                            title = state.title.ifBlank { meta.title },
                            colorSeed = meta.colorSeed,
                            fetchedFavicon = meta.faviconUrl,
                            iconChoice = if (shouldUseFavicon && !meta.faviconUrl.isNullOrBlank()) {
                                LinkEntity.ICON_FAVICON
                            } else if (shouldUseFavicon) {
                                LinkEntity.ICON_LETTER
                            } else {
                                state.iconChoice
                            },
                            iconData = if (shouldUseFavicon && !meta.faviconUrl.isNullOrBlank()) {
                                meta.faviconUrl
                            } else {
                                state.iconData
                            },
                            loadingMeta = false
                        )
                    }
                }
                .onFailure { e ->
                    editorState.update {
                        it.copy(
                            loadingMeta = false,
                            error = "抓取失败，将使用字母图标：${e.message ?: "网络异常"}"
                        )
                    }
                }
        }
    }

    fun saveEditor() {
        val state = editorState.value
        if (state.saving) return

        val normalizedUrl = runCatching { fetcher.normalize(state.url) }.getOrElse {
            editorState.update { e -> e.copy(error = it.message ?: "链接格式不正确") }
            return
        }

        viewModelScope.launch {
            editorState.update { it.copy(saving = true, error = null) }

            // 即使用户没有点“抓取”，保存时也尝试一次；失败不阻塞保存。
            val meta = runCatching { fetcher.fetch(normalizedUrl) }.getOrNull()
            val domain = meta?.colorSeed ?: IconStyle.domainOf(normalizedUrl)
            val title = state.title.ifBlank {
                meta?.title?.takeIf { it.isNotBlank() } ?: domain.ifBlank { "未命名链接" }
            }

            var iconType = state.iconChoice
            var iconData = state.iconData
            if (iconType == EditorState.CHOICE_AUTO || iconType == LinkEntity.ICON_FAVICON) {
                val favicon = meta?.faviconUrl ?: state.fetchedFavicon
                if (!favicon.isNullOrBlank()) {
                    iconType = LinkEntity.ICON_FAVICON
                    iconData = favicon
                } else if (iconType != LinkEntity.ICON_CUSTOM) {
                    iconType = LinkEntity.ICON_LETTER
                    iconData = null
                }
            }

            val tags = normalizeTags(state.tags)

            if (state.editingId == null) {
                val link = LinkEntity(
                    title = title,
                    url = normalizedUrl,
                    iconType = iconType,
                    iconData = iconData,
                    colorSeed = domain,
                    tags = tags,
                    note = state.note.trim(),
                    createdAt = System.currentTimeMillis()
                )
                repository.save(link)
                messages.tryEmit("已添加到工位")
            } else {
                val old = repository.getById(state.editingId)
                if (old != null) {
                    if (old.iconType == LinkEntity.ICON_CUSTOM &&
                        iconData != old.iconData &&
                        iconType == LinkEntity.ICON_CUSTOM
                    ) {
                        // 更换自定义图后删除旧文件；若改成 favicon/字母也清理。
                        IconStorage.deleteIfOwned(old.iconData)
                    } else if (old.iconType == LinkEntity.ICON_CUSTOM &&
                        iconType != LinkEntity.ICON_CUSTOM
                    ) {
                        IconStorage.deleteIfOwned(old.iconData)
                    }

                    repository.save(
                        old.copy(
                            title = title,
                            url = normalizedUrl,
                            iconType = iconType,
                            iconData = iconData,
                            colorSeed = domain,
                            tags = tags,
                            note = state.note.trim(),
                            locallyEdited = true
                        )
                    )
                    messages.tryEmit("已保存修改")
                }
            }

            editorState.value = EditorState()
        }
    }

    // ---------------- 账号密码 ----------------

    fun accounts(linkId: Long) = extraRepository.accounts(linkId)

    suspend fun accountsOnce(linkId: Long) = extraRepository.accountsOnce(linkId)

    /** 登录提交后判断是否为已保存凭据，避免每次自动填充登录都重复弹保存框。 */
    suspend fun isCredentialSaved(linkId: Long, username: String, password: String): Boolean {
        if (password.isBlank()) return false
        val targetUsername = username.trim()
        return extraRepository.accountsOnce(linkId).any { account ->
            if (account.username.trim() != targetUsername) return@any false
            runCatching { CryptoManager.decrypt(account.passwordCipher) == password }
                .getOrDefault(false)
        }
    }

    fun saveAccount(linkId: Long, accountId: Long, label: String, username: String, password: String) {
        val trimmedUsername = username.trim()
        viewModelScope.launch {
            if (accountId == 0L && password.isBlank()) {
                messages.tryEmit("请输入要保存的密码")
                return@launch
            }

            val encrypted = CryptoManager.encrypt(password)
            val accounts = extraRepository.accountsOnce(linkId)

            val editing = if (accountId != 0L) {
                accounts.firstOrNull { it.id == accountId }
            } else {
                // 同一用户名直接更新密码；仅密码站点按明文去重，避免每次登录生成重复记录。
                accounts.firstOrNull { existing ->
                    existing.username == trimmedUsername && when {
                        trimmedUsername.isNotBlank() -> true
                        password.isNotBlank() -> runCatching {
                            CryptoManager.decrypt(existing.passwordCipher) == password
                        }.getOrDefault(false)
                        else -> false
                    }
                }
            }

            if (editing != null) {
                extraRepository.saveAccount(
                    editing.copy(
                        label = label.trim().ifBlank { editing.label },
                        username = trimmedUsername,
                        passwordCipher = if (password.isBlank()) editing.passwordCipher else encrypted
                    )
                )
                messages.tryEmit("密码已更新")
            } else {
                val defaultLabel = if (trimmedUsername.isBlank()) "访问密码" else "默认账号"
                extraRepository.saveAccount(
                    AccountEntity(
                        linkId = linkId,
                        label = label.trim().ifBlank { defaultLabel },
                        username = trimmedUsername,
                        passwordCipher = encrypted
                    )
                )
                messages.tryEmit(
                    if (trimmedUsername.isBlank()) "访问密码已加密保存" else "账号密码已加密保存"
                )
            }
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch { extraRepository.deleteAccount(account) }
    }

    fun markAccountUsed(accountId: Long) {
        viewModelScope.launch { extraRepository.markAccountUsed(accountId) }
    }

    // ---------------- 日程 ----------------

    fun saveSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            val id = if (schedule.id == 0L) {
                extraRepository.saveSchedule(schedule)
            } else {
                extraRepository.saveSchedule(schedule)
                schedule.id
            }
            com.niuma.workstation.widget.ScheduleWidgetProvider.refresh(getApplication())
            com.niuma.workstation.data.reminder.ReminderScheduler.schedule(getApplication(), schedule.copy(id = id))
        }
    }

    fun toggleScheduleDone(schedule: ScheduleEntity) {
        viewModelScope.launch {
            extraRepository.saveSchedule(schedule.copy(done = !schedule.done))
            com.niuma.workstation.widget.ScheduleWidgetProvider.refresh(getApplication())
        }
    }

    fun deleteSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            com.niuma.workstation.data.reminder.ReminderScheduler.cancel(getApplication(), schedule.id)
            extraRepository.deleteSchedule(schedule)
            com.niuma.workstation.widget.ScheduleWidgetProvider.refresh(getApplication())
        }
    }

    // ---------------- 在线文案 ----------------

    fun setOnlineQuoteEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setOnlineQuoteEnabled(enabled)
            if (enabled) refreshOnlineQuote(force = true)
        }
    }

    fun refreshOnlineQuote(force: Boolean = false) {
        val settings = uiState.value.settings
        if (!settings.onlineQuoteEnabled) return
        val fresh = settings.onlineQuoteAt?.let { System.currentTimeMillis() - it < 6 * 60 * 60_000L } == true
        if (!force && fresh && settings.onlineQuote.isNotBlank()) return

        viewModelScope.launch {
            val quote = onlineQuoteService.fetchRandom()
            if (!quote.isNullOrBlank()) {
                settingsRepository.cacheOnlineQuote(System.currentTimeMillis(), quote)
            } else if (force) {
                messages.tryEmit("在线文案暂时不可用，已使用本地文案")
            }
        }
    }

    // ---------------- 远程配置 ----------------

    fun setConfigUrl(url: String) {
        viewModelScope.launch { settingsRepository.setConfigUrl(url) }
    }

    fun syncRemoteConfig() {
        val url = uiState.value.settings.configUrl
        viewModelScope.launch {
            messages.tryEmit("开始同步配置")
            runCatching { configSyncer.sync(url) }
                .onSuccess { result ->
                    settingsRepository.cacheSyncResult(System.currentTimeMillis(), result.quotes)
                    messages.tryEmit("同步完成：新增 ${result.added}，更新 ${result.updated}，跳过 ${result.skipped}")
                    checkAppUpdate(silent = true)
                }
                .onFailure { messages.tryEmit("同步失败：${it.message}") }
        }
    }

    fun checkAppUpdate(silent: Boolean = false) {
        // 更新地址固定在 BuildConfig，不依赖隐藏管理员配置，避免用户误填后无法更新。
        val url = BuildConfig.UPDATE_URL
        if (url.isBlank()) {
            if (!silent) messages.tryEmit("更新通道暂不可用")
            return
        }
        viewModelScope.launch {
            runCatching { updateManager.check(url, BuildConfig.VERSION_CODE) }
                .onSuccess { info ->
                    _updateInfo.value = info
                    if (info == null && !silent) messages.tryEmit("当前已是最新版本")
                }
                .onFailure {
                    if (!silent) messages.tryEmit("检查更新失败：${it.message}")
                }
        }
    }

    fun dismissUpdate() {
        _updateInfo.value = null
    }

    fun startUpdateDownload(info: AppUpdateInfo): Long {
        return runCatching { updateManager.enqueueDownload(info) }
            .onSuccess { messages.tryEmit("已开始下载，完成后请确认安装") }
            .getOrDefault(-1L)
    }

    fun installDownloadedUpdate(versionCode: Int): ApkInstallResult {
        val file = updateManager.downloadedApk(versionCode)
            ?: return ApkInstallResult.APK_NOT_FOUND

        if (!updateManager.canInstallApk()) {
            val opened = updateManager.openUnknownSourceSettings()
            if (opened) {
                messages.tryEmit("请先允许安装未知应用，返回后再次点击安装")
            } else {
                messages.tryEmit("请在系统设置中允许安装未知应用")
            }
            return ApkInstallResult.NEED_INSTALL_PERMISSION
        }

        return runCatching {
            updateManager.install(file)
            ApkInstallResult.STARTED
        }.getOrElse {
            messages.tryEmit("无法调起安装器，请重试或使用系统安装器打开 APK")
            ApkInstallResult.APK_NOT_FOUND
        }
    }

    // ---------------- 备份 ----------------

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                // 导出数据库中的全部链接，而不是当前搜索/筛选结果。
                val allLinks = repository.links.first()
                backupManager.exportTo(uri, allLinks)
            }.onSuccess { count ->
                messages.tryEmit("已导出 $count 条链接")
            }.onFailure {
                messages.tryEmit("导出失败：${it.message}")
            }
        }
    }

    fun importJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val links = backupManager.importFrom(uri)
                repository.replaceAll(links)
                links.size
            }.onSuccess { count ->
                messages.tryEmit("已导入 $count 条链接")
            }.onFailure {
                messages.tryEmit("导入失败：${it.message}")
            }
        }
    }

    private fun splitTags(raw: String): List<String> {
        return raw.split(",", "，", ";", "；", "\n")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun normalizeTags(raw: String): String = splitTags(raw).joinToString(",")

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as NiumaApplication
                LinkViewModel(
                    app = app,
                    repository = app.linkRepository,
                    extraRepository = app.extraRepository,
                    settingsRepository = app.settingsRepository
                )
            }
        }
    }
}
