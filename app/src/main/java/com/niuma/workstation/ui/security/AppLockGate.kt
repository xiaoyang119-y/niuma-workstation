package com.niuma.workstation.ui.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * 应用锁。
 *
 * 使用系统指纹/面容/锁屏凭证，不在 App 内保存第二套密码。
 * 从后台返回超过 30 秒后重新验证；系统验证页造成的短暂 onStop 不会反复弹窗。
 */
@Composable
fun AppLockGate(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        content()
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var unlocked by remember { mutableStateOf(false) }
    var lastStoppedAt by remember { mutableLongStateOf(0L) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun authenticate() {
        val activity = context as? FragmentActivity ?: run {
            errorMessage = "当前页面不支持系统验证"
            return
        }

        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val manager = BiometricManager.from(context)
        when (manager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Unit
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                errorMessage = "请先在系统设置中录入指纹、面容或锁屏密码"
                return
            }
            else -> {
                errorMessage = "系统验证暂不可用，请确认已设置锁屏密码"
                return
            }
        }

        errorMessage = null
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked = true
                    errorMessage = null
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // 用户主动取消时保留锁屏页，不展示刺眼错误。
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        errorMessage = errString.toString()
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁牛马的工位")
            .setSubtitle("验证后查看链接、日程和账号信息")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(info)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val backgroundFor = if (lastStoppedAt == 0L) {
                        Long.MAX_VALUE
                    } else {
                        System.currentTimeMillis() - lastStoppedAt
                    }
                    if (!unlocked || backgroundFor > 30_000L) {
                        unlocked = false
                        authenticate()
                    }
                }

                Lifecycle.Event.ON_STOP -> {
                    lastStoppedAt = System.currentTimeMillis()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (unlocked) {
        content()
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "牛马的工位",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            SpacerHeight()
            Text(
                errorMessage ?: "请验证身份后进入",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
            )
            SpacerHeight(20)
            Button(onClick = { authenticate() }) {
                Text("立即验证")
            }
        }
    }
}

@Composable
private fun SpacerHeight(value: Int = 10) {
    Spacer(Modifier.height(value.dp))
}
