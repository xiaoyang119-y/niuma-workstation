package com.niuma.workstation.ui.editor

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.data.icon.IconStorage
import com.niuma.workstation.ui.EditorState
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.home.LinkIconTile
import com.yalantis.ucrop.UCrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkEditorSheet(viewModel: LinkViewModel, dark: Boolean) {
    val state by viewModel.editor.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cropLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val outputUri = result.data?.let { UCrop.getOutput(it) }
            if (outputUri != null) {
                scope.launch {
                    val path = IconStorage.saveFromUri(context, outputUri)
                    viewModel.onCustomImageSaved(path)
                }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val cropIntent = prepareCropIntent(context, uri)
                cropLauncher.launch(cropIntent)
            }
        }
    }

    if (!state.visible) return

    ModalBottomSheet(
        onDismissRequest = viewModel::dismissEditor,
        sheetState = sheetState,
        containerColor = if (dark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (state.isEdit) "编辑链接" else "添加链接",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(18.dp))

            val previewType = when {
                state.iconChoice == LinkEntity.ICON_CUSTOM -> LinkEntity.ICON_CUSTOM
                state.iconChoice == LinkEntity.ICON_LETTER -> LinkEntity.ICON_LETTER
                !state.iconData.isNullOrBlank() -> LinkEntity.ICON_FAVICON
                else -> LinkEntity.ICON_LETTER
            }
            LinkIconTile(
                link = LinkEntity(
                    id = state.editingId ?: 0L,
                    title = state.title.ifBlank { "预览" },
                    url = state.url,
                    iconType = previewType,
                    iconData = state.iconData,
                    colorSeed = state.colorSeed
                ),
                dark = dark
            )

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.iconChoice == LinkEntity.ICON_FAVICON ||
                        state.iconChoice == EditorState.CHOICE_AUTO,
                    onClick = viewModel::fetchMetadata,
                    label = { Text(if (state.loadingMeta) "抓取中" else "抓取图标") },
                    leadingIcon = if (state.loadingMeta) {
                        { CircularProgressIndicator(modifier = Modifier.width(15.dp).height(15.dp), strokeWidth = 2.dp) }
                    } else null
                )
                FilterChip(
                    selected = state.iconChoice == LinkEntity.ICON_CUSTOM,
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    label = { Text("上传裁剪") }
                )
                FilterChip(
                    selected = state.iconChoice == LinkEntity.ICON_LETTER,
                    onClick = viewModel::chooseLetterIcon,
                    label = { Text("字母图标") }
                )
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = state.url,
                onValueChange = viewModel::updateUrl,
                label = { Text("网址（含 query 参数会完整保留）") },
                placeholder = { Text("https://example.com/?code=abc") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = KeyboardType.Uri
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("显示名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.tags,
                onValueChange = viewModel::updateTags,
                label = { Text("标签（逗号分隔）") },
                placeholder = { Text("工作, 后台, AI") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::updateNote,
                label = { Text("备注（可选）") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            if (!state.error.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::dismissEditor,
                    modifier = Modifier.weight(1f)
                ) { Text("取消") }

                Button(
                    onClick = viewModel::saveEditor,
                    enabled = !state.saving,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.width(18.dp).height(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (state.isEdit) "保存" else "添加")
                    }
                }
            }
        }
    }
}

/**
 * 先把系统选择器返回的图片复制到本应用缓存，再交给 uCrop 裁剪，
 * 避免部分机型对 PickVisualMedia 临时 URI 的跨 Activity 读取限制。
 */
private suspend fun prepareCropIntent(
    context: android.content.Context,
    source: android.net.Uri
): Intent = withContext(Dispatchers.IO) {
    val cropDir = File(context.cacheDir, "crop").apply { mkdirs() }
    val input = File(cropDir, "input_${UUID.randomUUID()}.jpg")
    val output = File(cropDir, "output_${UUID.randomUUID()}.jpg")

    context.contentResolver.openInputStream(source).use { inputStream ->
        requireNotNull(inputStream) { "无法读取所选图片" }
        input.outputStream().use { inputStream.copyTo(it) }
    }

    val authority = "${context.packageName}.fileprovider"
    val inputUri = FileProvider.getUriForFile(context, authority, input)
    val outputUri = FileProvider.getUriForFile(context, authority, output)

    val options = UCrop.Options().apply {
        setCompressionQuality(92)
        setHideBottomControls(false)
        setFreeStyleCropEnabled(false)
        setToolbarTitle("裁剪图标")
    }

    UCrop.of(inputUri, outputUri)
        .withAspectRatio(1f, 1f)
        .withMaxResultSize(512, 512)
        .withOptions(options)
        .getIntent(context)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}
