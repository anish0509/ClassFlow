package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Option 1: 🔮 Mercury Droplet Bloom & Glow Settle (iOS 27 Fluid Spec)
 * - Tapping spawns a luminous droplet of liquid pigment expanding outward radially (0% ➔ 100%).
 * - The capsule softly inhales (scale 0.94f) and exhales with a critically-damped spring (1.02f ➔ 1.0f).
 * - Icon does a subtle elastic pop while the border settles into a backlit neon glass rim.
 * - Paired with synchronized crisp haptic tick feedback.
 */
@Composable
fun LiquidFillCapsuleButton(
    modifier: Modifier = Modifier,
    isSelected: Boolean,
    enabled: Boolean = true,
    activeColor: Color,
    inactiveBg: Color,
    inactiveBorder: Color,
    icon: ImageVector,
    text: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val dropletProgress = remember { Animatable(if (isSelected) 1f else 0f) }
    val settleScale = remember { Animatable(1f) }
    val iconScale = remember { Animatable(1f) }

    LaunchedEffect(isSelected) {
        if (isSelected && dropletProgress.value < 1f) {
            dropletProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            )
        } else if (!isSelected && dropletProgress.value > 0f) {
            dropletProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            )
        }
    }

    val handleClick = {
        if (enabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()

            // 1. Inhale & Settle Spring
            coroutineScope.launch {
                settleScale.animateTo(0.94f, tween(70, easing = FastOutSlowInEasing))
                settleScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = 300f
                    )
                )
            }

            // 2. Icon Elastic Pop
            coroutineScope.launch {
                iconScale.snapTo(1.22f)
                iconScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.55f,
                        stiffness = 340f
                    )
                )
            }

            // 3. Mercury Droplet Radial Bloom
            coroutineScope.launch {
                dropletProgress.snapTo(0f)
                dropletProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 260,
                        easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
                    )
                )
            }
        }
    }

    val currentProgress = dropletProgress.value
    val currentBg = lerp(inactiveBg, activeColor.copy(alpha = 0.16f), currentProgress)
    val currentBorder = lerp(inactiveBorder, activeColor.copy(alpha = 0.85f), currentProgress)
    val currentContentColor = lerp(com.anish18.classflow.core.designsystem.theme.TextPrimary, activeColor, currentProgress)

    Box(
        modifier = modifier
            .height(42.dp)
            .graphicsLayer {
                scaleX = settleScale.value
                scaleY = settleScale.value
            }
            .clip(CircleShape)
            .background(currentBg)
            .border(
                width = if (currentProgress > 0.3f) 1.2.dp else 1.dp,
                color = currentBorder,
                shape = CircleShape
            )
            .drawWithContent {
                drawContent()
                if (currentProgress > 0.01f) {
                    val maxRadius = size.maxDimension * 0.85f
                    val currentRadius = maxRadius * currentProgress
                    val dropletBrush = Brush.radialGradient(
                        colors = listOf(
                            activeColor.copy(alpha = 0.30f * currentProgress),
                            activeColor.copy(alpha = 0.18f * currentProgress),
                            activeColor.copy(alpha = 0.05f * currentProgress),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = currentRadius.coerceAtLeast(1f)
                    )
                    drawRect(brush = dropletBrush)
                }
            }
            .clickable(enabled = enabled, onClick = handleClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = currentContentColor,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = currentContentColor,
                fontSize = 13.sp,
                fontWeight = if (currentProgress > 0.3f) FontWeight.Bold else FontWeight.SemiBold
            )
        }
    }
}
