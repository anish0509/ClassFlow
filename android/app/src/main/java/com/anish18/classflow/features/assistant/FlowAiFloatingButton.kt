package com.anish18.classflow.features.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.fill.Sparkle
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val BUTTON_SIZE: Dp = 56.dp

/**
 * Authentic Simple Liquid Glass Flow AI Floating Button.
 *
 * Uses the app's native Liquid Glass component system:
 * - Real-time lens refraction, vibrancy, and specular highlights via LiquidIconButton.
 * - Simple, sleek circular liquid glass pill matching the app's design system.
 * - Clean white Flow AI Sparkle icon.
 * - Hydrodynamic drag tracking with smooth viscous squish and spring snap.
 * - 100% native Compose, zero 3js, zero WebViews.
 */
@Composable
fun FlowAiFloatingButton(
    visible: Boolean,
    isSheetOpen: Boolean,
    onToggleSheet: () -> Unit,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val boundsPx = with(density) { BUTTON_SIZE.toPx() }

    // Absolute position offsets
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Drag speed
    var dragSpeed by remember { mutableFloatStateOf(0f) }

    // Snap animation
    val snapX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Spring jiggle on drag release
    val releaseJiggle = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(200f)
            .navigationBarsPadding()
            .statusBarsPadding()
    ) {
        val maxX = with(density) { maxWidth.toPx() } - boundsPx
        val maxY = with(density) { maxHeight.toPx() } - boundsPx

        val startX = with(density) { 20.dp.toPx() }
        val startY = maxY - with(density) { 92.dp.toPx() }

        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f)
            ) + fadeIn(tween(200)),
            exit = scaleOut(targetScale = 0.4f) + fadeOut(tween(150)),
            modifier = Modifier
                .offset {
                    val x = (startX + offsetX + snapX.value).coerceIn(0f, maxX)
                    val y = (startY + offsetY).coerceIn(0f, maxY)
                    IntOffset(x.roundToInt(), y.roundToInt())
                }
        ) {
            // Hydrodynamic viscous deformation along motion
            val normSpeed = (dragSpeed / 18f).coerceIn(0f, 1f)
            val stretchFactor = 1.0f + normSpeed * 0.14f + releaseJiggle.value
            val squishFactor = 1.0f / sqrt(stretchFactor.coerceAtLeast(0.5f))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(BUTTON_SIZE)
                    .graphicsLayer {
                        scaleX = squishFactor
                        scaleY = stretchFactor
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDragEnd = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                                val energy = (dragSpeed / 16f).coerceIn(0.06f, 0.18f)
                                scope.launch {
                                    releaseJiggle.snapTo(energy)
                                    releaseJiggle.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 320f)
                                    )
                                }

                                dragSpeed = 0f

                                // Magnetic edge snapping
                                val currentX = startX + offsetX + snapX.value
                                val midX = maxX / 2f
                                val targetSnapX = if (currentX < midX) {
                                    val leftMargin = with(density) { 20.dp.toPx() }
                                    leftMargin - startX - offsetX
                                } else {
                                    val rightEdge = maxX - with(density) { 20.dp.toPx() }
                                    rightEdge - startX - offsetX
                                }
                                scope.launch {
                                    snapX.animateTo(
                                        targetSnapX,
                                        animationSpec = spring(dampingRatio = 0.70f, stiffness = 380f)
                                    )
                                }
                            },
                            onDragCancel = {
                                dragSpeed = 0f
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y

                            val rawDist = hypot(dragAmount.x, dragAmount.y)
                            dragSpeed = dragSpeed * 0.55f + rawDist * 0.45f
                            scope.launch { snapX.snapTo(0f) }
                        }
                    }
            ) {
                // 1. Soft Dynamic Contact Drop Shadow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val radius = size.width * 0.48f
                    val shadowOffsetY = 6.dp.toPx()
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.40f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset(center.x - radius * 0.85f, center.y + shadowOffsetY),
                        size = Size(radius * 1.70f, radius * 0.70f)
                    )
                }

                // 2. Liquid Glass Icon Button with Real-Time Backdrop Refraction
                LiquidIconButton(
                    onClick = onToggleSheet,
                    icon = PhosphorIcons.Fill.Sparkle,
                    contentDescription = "Flow AI",
                    backdrop = backdrop,
                    tint = if (isDark) Color.White else Color(0xFF0F141C),
                    backgroundColor = if (isDark) Color(0xFF14171F).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.70f),
                    size = BUTTON_SIZE,
                    iconSize = 24.dp,
                    shape = CircleShape,
                    consumesDrag = false
                )
            }
        }
    }
}
