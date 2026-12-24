package com.niuma.workstation.ui.web

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.db.AccountEntity
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.data.security.CryptoManager
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.accounts.AccountSheet
import com.niuma.workstation.ui.components.glassCard
import com.niuma.workstation.util.WebAutofill
import android.widget.Toast
import org.json.JSONObject
import org.json.JSONTokener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(
    linkId: Long,
    viewModel: LinkViewModel,
    dark: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var link by remember { mutableStateOf<LinkEntity?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val accounts by viewModel.accounts(linkId).collectAsStateWithLifecycle(initialValue = emptyList())
    val coroutineScope = rememberCoroutineScope()
    var showSaveSheet by remember { mutableStateOf(false) }
    var editingAccountId by remember { mutableStateOf(0L) }
    var prefillLabel by remember { mutableStateOf("") }
    var prefillUsername by remember { mutableStateOf("") }
    var prefillPassword by remember { mutableStateOf("") }

    fun openCreateSheet(username: String = "", password: String = "") {
        editingAccountId = 0L
        prefillLabel = ""
        prefillUsername = username
        prefillPassword = password
        showSaveSheet = true
    }

    fun openEditSheet(account: AccountEntity) {
        editingAccountId = account.id
        prefillLabel = account.label
        prefillUsername = account.username
        // 旧密码不明文回显；留空保存即保持原密码。
        prefillPassword = ""
        showSaveSheet = true
    }

    fun openSaveSheet(username: String, password: String) {
        if (password.isBlank()) {
            Toast.makeText(context, "未读取到已输入的密码，可在弹窗中手动填写", Toast.LENGTH_SHORT).show()
        }
        openCreateSheet(username, password)
    }

    fun extractAndSave() {
        val view = webView ?: return
        view.evaluateJavascript(WebAutofill.extractScript()) { raw ->
            runCatching {
                val text = raw.orEmpty().trim()
                val json = when {
                    text.isBlank() || text == "null" -> JSONObject()
                    text.startsWith("\"") -> {
                        val decoded = JSONTokener(text).nextValue() as? String
                        if (decoded.isNullOrBlank()) JSONObject() else JSONObject(decoded)
                    }
                    else -> JSONObject(text)
                }
                openSaveSheet(
                    json.optString("username").orEmpty(),
                    json.optString("password").orEmpty()
                )
            }.onFailure {
                openSaveSheet("", "")
            }
        }
    }

    fun fillAccount(account: AccountEntity) {
        val password = CryptoManager.decrypt(account.passwordCipher)
        val script = WebAutofill.fillScript(account.username, password)
        webView?.evaluateJavascript(script) { result ->
            val ok = result?.contains("true") == true
            val message = when {
                ok && account.username.isBlank() -> "已填充访问密码，请确认后登录"
                ok -> "已填充 ${account.label}，请确认后登录"
                else -> "未找到密码输入框，可手动输入后保存"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
        viewModel.markAccountUsed(account.id)
    }

    LaunchedEffect(linkId) {
        link = viewModel.getLink(linkId)
        pageTitle = link?.title.orEmpty()
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .glassCard(dark, 20.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (webView?.canGoBack() == true) webView?.goBack() else onClose()
            }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageTitle.ifBlank { link?.title ?: "加载中" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = link?.url.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
                )
            }

            IconButton(onClick = { extractAndSave() }) {
                Icon(Icons.Rounded.Key, contentDescription = "保存当前密码")
            }
            IconButton(onClick = { webView?.reload() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
            }
            IconButton(onClick = {
                val url = webView?.url ?: link?.url
                if (!url.isNullOrBlank()) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(Intent.createChooser(intent, "分享链接"))
                }
            }) {
                Icon(Icons.Rounded.Share, contentDescription = "分享")
            }
            IconButton(onClick = {
                val url = webView?.url ?: link?.url
                if (!url.isNullOrBlank()) {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "系统浏览器打开")
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            )
        } else {
            Spacer(Modifier.height(3.dp))
        }

        if (accounts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(accounts, key = { it.id }) { account ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .combinedClickable(
                                onClick = { fillAccount(account) },
                                onLongClick = { openEditSheet(account) }
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (account.username.isBlank()) {
                                "填充${account.label}"
                            } else {
                                "填充 ${account.label} · ${account.username}"
                            },
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        val currentUrl = link?.url
        if (currentUrl != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.mixedContentMode =
                            android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onLoginCaptured(username: String, password: String) {
                                    if (password.isBlank()) return
                                    coroutineScope.launch(Dispatchers.IO) {
                                        // 已保存密码自动填充并提交时不再重复弹保存框；
                                        // 只有新账号或密码发生变化时才询问。
                                        val alreadySaved = viewModel.isCredentialSaved(
                                            linkId = linkId,
                                            username = username,
                                            password = password
                                        )
                                        if (!alreadySaved) {
                                            webView?.post { openSaveSheet(username, password) }
                                        }
                                    }
                                }
                            },
                            "NiumaLoginCapture"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                // 所有跳转继续留在内置 WebView，query 参数由 WebView 原样携带。
                                return false
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                super.onPageFinished(view, url)
                                pageTitle = view.title ?: pageTitle
                                view.evaluateJavascript(WebAutofill.captureInstallScript(), null)
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }
                        }

                        tag = currentUrl
                        loadUrl(currentUrl)
                        webView = this
                    }
                },
                update = { view ->
                    // 链接 id 变化时由 LaunchedEffect 更新 currentUrl；只在首次或 URL 变化时加载。
                    if (view.url != currentUrl && view.tag != currentUrl) {
                        view.tag = currentUrl
                        view.loadUrl(currentUrl)
                    }
                }
            )
        }
    }

    if (showSaveSheet && link != null) {
        AccountSheet(
            link = link!!,
            viewModel = viewModel,
            initialAccountId = editingAccountId,
            initialLabel = prefillLabel,
            initialUsername = prefillUsername,
            initialPassword = prefillPassword,
            onDismiss = {
                showSaveSheet = false
                editingAccountId = 0L
            },
            onSaved = {
                showSaveSheet = false
                editingAccountId = 0L
            }
        )
    }
}

@Composable
private fun Modifier.statusBarPadding(): Modifier =
    windowInsetsPadding(WindowInsets.statusBars)
