package com.niuma.workstation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = PurplePrimary,
    secondary = CyanAccent,
    tertiary = PinkAccent,
    background = LightBackgroundTop,
    surface = Color(0xFFFFFFFF),
    onPrimary = Color.White,
    onBackground = Color(0xFF172033),
    onSurface = Color(0xFF172033)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA78BFA),
    secondary = CyanAccent,
    tertiary = PinkAccent,
    background = DarkBackgroundTop,
    surface = DarkGlass,
    onPrimary = Color(0xFF101426),
    onBackground = Color(0xFFEAF0FF),
    onSurface = Color(0xFFEAF0FF)
)

@Composable
fun NiumaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // 跟随系统深色/浅色。Android 12+ 的背景模糊由 Modifier.blur/RenderEffect 承接，
    // 低版本自动退化为半透明渐变和柔光圆形，不会调用高版本 API 而崩溃。
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = NiumaTypography,
        content = content
    )
}
