package com.personal.puremusic.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.puremusic.model.PlayerMenuSurface

/**
 * 液态玻璃（Liquid Glass）视觉容器，与 PureMusic iOS 3.1.0 同步设计：
 * - 多层折射渐变底色 + 左上至右下高光镜面描边 + 柔和景深阴影；
 * - 支持在「液态玻璃」「磨砂玻璃」「纯色」三种表面之间切换。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    surface: PlayerMenuSurface = PlayerMenuSurface.GLASS,
    tint: Color? = null,
    elevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val backgroundModifier = when (surface) {
        PlayerMenuSurface.SOLID -> {
            Modifier
                .shadow(elevation, shape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.55f))
                .clip(shape)
                .background(Color(0xFF1E1E22))
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
        }

        PlayerMenuSurface.FROSTED -> {
            Modifier
                .shadow(elevation, shape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(shape)
                .background(Color(0xCC242429))
                .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
        }

        PlayerMenuSurface.GLASS -> {
            val baseGradient = if (tint != null) {
                Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.46f),
                        tint.copy(alpha = 0.28f),
                        Color.Black.copy(alpha = 0.34f)
                    )
                )
            } else {
                val topAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.22f else 0.20f
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topAlpha),
                        Color(0xFF282B36).copy(alpha = 0.54f),
                        Color(0xFF14161D).copy(alpha = 0.66f)
                    )
                )
            }
            val rimGradient = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.32f)
                )
            )
            Modifier
                .shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.36f),
                    spotColor = Color.Black.copy(alpha = 0.48f)
                )
                .clip(shape)
                .background(baseGradient)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.12f)
                        )
                    )
                )
                .border(width = 1.dp, brush = rimGradient, shape = shape)
        }
    }

    Box(modifier = modifier.then(backgroundModifier), content = content)
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        surface = PlayerMenuSurface.GLASS,
        tint = tint,
        elevation = 8.dp,
        content = content
    )
}

@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        surface = PlayerMenuSurface.GLASS,
        tint = tint,
        elevation = 6.dp,
        content = content
    )
}

@Composable
fun LiquidGlassCircle(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        surface = PlayerMenuSurface.GLASS,
        tint = tint,
        elevation = 6.dp,
        content = content
    )
}
