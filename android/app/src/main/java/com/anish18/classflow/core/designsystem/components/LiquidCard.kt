package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazeState

/**
 * 1:1 iOS Liquid Glass / Grouped Card Container (CFTheme.groupedCardFill + .liquidGlass):
 * - Dark fill: Color.White.copy(alpha = 0.065f) over #000000 canvas with subtle backdrop glass vibrancy
 * - Light fill: Pure Color.White over #F2F2F7 canvas
 * - Directional top-leading to bottom-trailing specular hairline border
 * - Tactile 0.985f press compression spring; NO curved corner-wrapping stripes
 */
@Composable
fun LiquidCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    shape: Shape = RoundedRectangle(cornerRadius),
    onClick: (() -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    borderWidth: Dp = 0.75.dp,
    glowColor: Color? = null,
    colorTag: Color? = null,
    @Suppress("UNUSED_PARAMETER") tint: Color = colorTag ?: glowColor ?: Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") hazeEnabled: Boolean = false,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    @Suppress("UNUSED_PARAMETER") stripeWidth: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER") showColorTag: Boolean = false,
    @Suppress("UNUSED_PARAMETER") breathingGlow: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    clipContent: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = ThemeState.isDark
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1.0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "liquid_card_scale"
    )

    val actualSurfaceColor = if (surfaceColor.isSpecified) surfaceColor
    else if (!isDark) Color.White
    else if (ThemeState.wallpaperType == "default") Color(0xFF202022)
    else Color(0xFF1F1F22).copy(alpha = 0.74f)

    val tintAccent = when {
        colorTag != null && colorTag.isSpecified && colorTag != Color.Transparent -> colorTag
        glowColor != null && glowColor.isSpecified && glowColor != Color.Transparent -> glowColor
        else -> Color.Unspecified
    }

    val cardBorderBrush = remember(isDark, tintAccent) {
        Brush.linearGradient(
            colors = if (isDark) listOf(
                if (tintAccent.isSpecified) tintAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.09f),
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.12f)
            ) else listOf(
                Color.White.copy(alpha = 0.95f),
                Color.Black.copy(alpha = 0.07f),
                Color.Black.copy(alpha = 0.05f),
                Color.Black.copy(alpha = 0.08f)
            )
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 6.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.06f)
            )
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(3f.dp.toPx())
                    lens(8f.dp.toPx(), 16f.dp.toPx())
                },
                highlight = { null },
                onDrawSurface = {
                    drawRect(actualSurfaceColor)
                    if (tintAccent.isSpecified) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    tintAccent.copy(alpha = if (isDark) 0.08f else 0.05f),
                                    Color.Transparent
                                ),
                                startX = 0f,
                                endX = size.width * 0.45f
                            )
                        )
                    }
                    // Subtle directional top-down specular highlight matching iOS LiquidGlassModifier
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.05f else 0.14f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = 28.dp.toPx()
                        )
                    )
                }
            )
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(
                        width = borderWidth,
                        brush = cardBorderBrush,
                        shape = shape
                    )
                } else Modifier
            )
            .then(if (clipContent) Modifier.clip(shape) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isPressed = true
                                tryAwaitRelease()
                                isPressed = false
                            },
                            onTap = { onClick() }
                        )
                    }
                } else Modifier
            )
            .padding(contentPadding)
    ) {
        content()
    }
}
