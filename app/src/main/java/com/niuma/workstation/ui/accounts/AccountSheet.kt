package com.niuma.workstation.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niuma.workstation.data.db.AccountEntity
import com.niuma.workstation.data.db.LinkEntity
import com.niuma.workstation.ui.LinkViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    link: LinkEntity,
    viewModel: LinkViewModel,
    onDismiss: () -> Unit,
    initialLabel: String = "",
    initialUsername: String = "",
    initialPassword: String = "",
    onSaved: () -> Unit = {}
) {
    val accounts by viewModel.accounts(link.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var label by remember(link.id, initialLabel) { mutableStateOf(initialLabel) }
    var username by remember(link.id, initialUsername) { mutableStateOf(initialUsername) }
    var password by remember(link.id, initialPassword) { mutableStateOf(initialPassword) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("登录密码 · ${link.title}", style = MaterialTheme.typography.titleLarge)
            Text(
                "有账号就填账号；如果网站只需要访问密码，账号留空即可。密码使用 Android Keystore 加密保存。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f)
            )

            Spacer(Modifier.height(14.dp))

            if (accounts.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(accounts, key = { it.id }) { account ->
                        AccountRow(account) { viewModel.deleteAccount(account) }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("备注（可选），如：主号/测试密码") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("账号/手机号/邮箱；仅密码登录可留空") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("登录密码或访问密码") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("完成")
                }
                Button(
                    onClick = {
                        if (password.isNotBlank()) {
                            viewModel.saveAccount(link.id, 0L, label, username, password)
                            label = ""
                            username = ""
                            password = ""
                            onSaved()
                        }
                    },
                    enabled = password.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (username.isBlank()) "保存密码" else "保存账号密码")
                }
            }
        }
    }
}

@Composable
private fun AccountRow(account: AccountEntity, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(account.label, style = MaterialTheme.typography.titleMedium)
            Text(
                account.username.ifBlank { "仅访问密码，无用户名" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.Delete, contentDescription = "删除密码", tint = MaterialTheme.colorScheme.error)
        }
    }
}
