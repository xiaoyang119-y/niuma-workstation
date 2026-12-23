package com.niuma.workstation.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.niuma.workstation.ui.theme.CyanAccent
import com.niuma.workstation.ui.theme.DarkBackgroundBottom
import com.niuma.workstation.ui.theme.DarkBackgroundTop
import com.niuma.workstation.ui.theme.LightBackgroundBottom
import com.niuma.workstation.ui.theme.LightBackgroundTop
import com.niuma.workstation.ui.theme.PinkAccent
import com.niuma.workstation.ui.theme.PurplePrimary

/** 全局液态玻璃背景：底色渐变 + 大尺寸柔光晕。 */
@Composable
fun GlassBackground(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val base = if (dark) {
        Brush.verticalGradient(listOf(DarkBackgroundTop, DarkBackgroundBottom))
    } else {
        Brush.verticalGradient(listOf(LightBackgroundTop, LightBackgroundBottom))
    }

    Box(modifier = modifier.fillMaxSize().background(base)) {
        // 模糊的是背景光斑本身；低版本 blur 被忽略时，径向渐变仍然是柔和的。
        Box(
            modifier = Modifier
                .offset(x = (-70).dp, y = (-40).dp)
                .size(240.dp)
                .blur(72.dp)
                .background(
                    Brush.radialGradient(
                        listOf(PurplePrimary.copy(alpha = if (dark) 0.42f else 0.28f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .offset(x = 150.dp, y = 120.dp)
                .size(260.dp)
                .blur(80.dp)
                .background(
                    Brush.radialGradient(
                        listOf(CyanAccent.copy(alpha = if (dark) 0.28f else 0.22f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .offset(x = (-40).dp, y = 420.dp)
                .size(220.dp)
                .blur(76.dp)
                .background(
                    Brush.radialGradient(
                        listOf(PinkAccent.copy(alpha = if (dark) 0.22f else 0.16f), Color.Transparent)
                    )
                )
        )
        content()
    }
}

/** 毛玻璃卡片样式：半透明填充、顶部高光描边、柔和阴影。 */
fun Modifier.glassCard(
    dark: Boolean,
    cornerRadius: Dp = 24.dp,
    alpha: Float = 1f
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val surface = if (dark) Color(0xFF1B2440) else Color.White
    val gradient = Brush.linearGradient(
        listOf(
            surface.copy(alpha = if (dark) 0.62f * alpha else 0.72f * alpha),
            surface.copy(alpha = if (dark) 0.34f * alpha else 0.42f * alpha)
        )
    )
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.22f else 0.85f),
            Color.White.copy(alpha = if (dark) 0.06f else 0.28f)
        )
    )
    return this
        .shadow(
            elevation = if (dark) 18.dp else 14.dp,
            shape = shape,
            ambientColor = PurplePrimary.copy(alpha = 0.18f),
            spotColor = PurplePrimary.copy(alpha = 0.22f)
        )
        .clip(shape)
        .background(gradient)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
}

/** 点击时轻微缩放，模拟 App 图标按压反馈。 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.92f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
