package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangularShape

/**
 * Custom Compose Shape created dynamically from a Path producer lambda.
 */
class LiquidMorphShape(
    private val pathProducer: (Size, LayoutDirection, Density) -> Path
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = pathProducer(size, layoutDirection, density)
        return Outline.Generic(path)
    }
}

/**
 * Reusable Liquid Glass Surface component.
 *
 * Applies Apple iOS 27 Liquid Glass physics & optics:
 * - Dynamic backdrop vibrancy & depth blur for all shapes (including custom Bézier paths)
 * - Refractive lens distortion when shape is a CornerBasedShape or RoundedRectangularShape
 * - Pure matte glass surface fill without any harsh specular glare or washed-out top shadow
 * - Precise shape clipping and outline borders
 */
@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    surfaceColor: Color = if (ThemeState.isDark) Color(0xFF141418).copy(alpha = 0.72f) else Color(0xFFF5F5F7).copy(alpha = 0.85f),
    borderColor: Color = if (ThemeState.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(blurRadius.toPx())
                },
                highlight = { null },
                onDrawSurface = {
                    drawRect(surfaceColor)
                }
            )
            .then(
                if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else {
                    Modifier
                }
            )
            .clip(shape),
        content = content
    )
}
