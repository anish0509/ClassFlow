package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * iOS 27 Cascade Ripple Stagger Engine:
 * - When opening screens or switching tabs, cards glide into the viewport with a cascade micro-stagger (index * 25ms).
 * - Each card floats up +18.dp while scaling from 0.94f ➔ 1.0f with Spring.DampingRatioLowBouncy.
 * - Creates an organic, physical waterfall flow as you browse your schedule and classes.
 */
@Composable
fun Modifier.liquidCascadeItem(
    index: Int,
    delayPerItemMs: Long = 20L,
    initialOffsetY: Dp = 16.dp,
    initialScale: Float = 0.96f,
    key: Any? = Unit
): Modifier {
    // Items past initial viewport (index > 6) should render immediately without blank flash during scroll
    val shouldAnimate = index in 0..6
    val progress = remember(key) { Animatable(if (shouldAnimate) 0f else 1f) }

    LaunchedEffect(key, index) {
        if (!shouldAnimate) {
            if (progress.value < 1f) progress.snapTo(1f)
            return@LaunchedEffect
        }
        val staggerDelay = (index.coerceIn(0, 6) * delayPerItemMs)
        if (staggerDelay > 0) {
            delay(staggerDelay)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = 380f
            )
        )
    }

    val p = progress.value
    val offsetY = (1f - p) * initialOffsetY.value
    val scale = initialScale + (1f - initialScale) * p
    val alpha = p.coerceIn(0f, 1f)

    return this.graphicsLayer {
        this.translationY = offsetY * density
        this.scaleX = scale
        this.scaleY = scale
        this.alpha = alpha
    }
}

@Composable
fun LiquidCascadeItem(
    index: Int,
    modifier: Modifier = Modifier,
    delayPerItemMs: Long = 25L,
    initialOffsetY: Dp = 18.dp,
    initialScale: Float = 0.94f,
    key: Any? = Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.liquidCascadeItem(
            index = index,
            delayPerItemMs = delayPerItemMs,
            initialOffsetY = initialOffsetY,
            initialScale = initialScale,
            key = key
        )
    ) {
        content()
    }
}
