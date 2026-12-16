package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidWrappedSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidBlur
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidSpringMotion
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

/**
 * Glass-styled slider with a refracting thumb and damped drag physics.
 *
 * @param value Current value provider (read on each frame during drag).
 * @param onValueChange Called when the value changes.
 * @param valueRange Allowed value range.
 * @param visibilityThreshold Minimum change delta before [onValueChange] fires.
 * @param backdrop Source sampled through the track and thumb glass.
 */
@Composable
fun LiquidGlassSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier = Modifier,
    adaptiveLuminance: Boolean = false,
    luminance: () -> Float = { 0.5f },
    accentColor: Color = Color.Unspecified,
    step: Float = 0f,
    onValueChangeFinished: () -> Unit = {}
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val effectiveAccent =
        if (accentColor.isSpecified) accentColor
        else if (isLightTheme) Color(0xFF0088FF)
        else Color(0xFF0091FF)
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.20f)
        else Color(0xFF787880).copy(0.36f)
    fun quantize(raw: Float): Float {
        val clamped = raw.fastCoerceIn(valueRange.start, valueRange.endInclusive)
        if (step <= 0f) return clamped
        val steps = ((clamped - valueRange.start) / step).fastRoundToInt()
        return (valueRange.start + steps * step).fastCoerceIn(valueRange.start, valueRange.endInclusive)
    }

    val trackBackdrop = rememberLiquidGlassLayer()
    val parentGlassLayer = LocalParentGlassLayer.current
    val underlayBackdrop = parentGlassLayer ?: backdrop

    trackBackdrop.readSamplingState()
    parentGlassLayer?.readSamplingState()

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(34.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var lastReportedValue by remember { mutableFloatStateOf(value()) }
        val trackWidthState = remember { mutableIntStateOf(0) }
        trackWidthState.intValue = trackWidth
        val dampedDragAnimation = remember(
            animationScope,
            valueRange.start,
            valueRange.endInclusive,
        ) {
            LiquidSpringMotion(
                animationScope = animationScope,
                initialValue = value(),
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.38f,
                onDragStarted = {
                    isDragging = true
                    didDrag = false
                },
                onDragStopped = {
                    isDragging = false
                    if (didDrag) {
                        val finalVal = quantize(targetValue)
                        lastReportedValue = finalVal
                        updateValue(finalVal)
                        onValueChange(finalVal)
                        onValueChangeFinished()
                    }
                },
                onDrag = { _, dragAmount ->
                    val width = trackWidthState.intValue
                    if (width == 0) return@LiquidSpringMotion
                    if (!didDrag) {
                        didDrag = dragAmount.x != 0f
                    }
                    val delta =
                        (valueRange.endInclusive - valueRange.start) * (dragAmount.x / width.toFloat())
                    val nextValue = (
                            if (isLtr) targetValue + delta
                            else targetValue - delta
                            ).fastCoerceIn(valueRange.start, valueRange.endInclusive)
                    updateValue(nextValue)
                    val reported = quantize(nextValue)
                    if (abs(reported - lastReportedValue) >= visibilityThreshold) {
                        lastReportedValue = reported
                        if (step > 0f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onValueChange(reported)
                    }
                }
            )
        }
        var motionFrame by remember { mutableIntStateOf(0) }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { dampedDragAnimation.animationSnapshot() }
                .collect { motionFrame++ }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { value() }
                .collectLatest { current ->
                    lastReportedValue = current
                    if (!isDragging && dampedDragAnimation.targetValue != current) {
                        dampedDragAnimation.updateValue(current)
                    }
                }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(animationScope, trackWidth, valueRange, isLtr) {
                    detectTapGestures { position ->
                        val delta =
                            (valueRange.endInclusive - valueRange.start) * (position.x / trackWidth)
                        val targetValue = quantize(
                            (if (isLtr) valueRange.start + delta
                            else valueRange.endInclusive - delta)
                        )
                        dampedDragAnimation.animateToValue(targetValue)
                        lastReportedValue = targetValue
                        onValueChange(targetValue)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onValueChangeFinished()
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.liquidGlassLayer(trackBackdrop)) {
                Box(
                    Modifier
                        .clip(LiquidCapsule())
                        .background(trackColor)
                        .height(6.dp)
                        .fillMaxWidth()
                )

                Box(
                    Modifier
                        .clip(LiquidCapsule())
                        .background(effectiveAccent)
                        .height(6.dp)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val thumbPx = with(density) { 36.dp.toPx() }
                            val fillCenterX = lerp(thumbPx * 0.5f, constraints.maxWidth - thumbPx * 0.5f, dampedDragAnimation.progress)
                            val width = fillCenterX.fastRoundToInt().coerceIn(0, constraints.maxWidth)
                            layout(width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                )
            }
        }

        if (motionFrame >= 0) {
            Box(
                Modifier
                    .graphicsLayer {
                        val travel = (trackWidth - size.width).coerceAtLeast(0f)
                        val x = travel * dampedDragAnimation.progress
                        translationX = if (isLtr) x else (trackWidth - size.width - x)
                    }
                    .then(dampedDragAnimation.modifier)
                    .drawLiquidGlass(
                        backdrop = rememberLiquidMergedSource(
                            underlayBackdrop,
                            rememberLiquidWrappedSource(trackBackdrop) { drawLiquidGlass ->
                                val progress = dampedDragAnimation.pressProgress
                                val scaleX = lerp(2f / 3f, 1f, progress)
                                val scaleY = lerp(0f, 1f, progress)
                                scale(scaleX, scaleY) {
                                    drawLiquidGlass()
                                }
                            }
                        ),
                        shape = { LiquidCapsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            if (adaptiveLuminance) {
                                applyLiquidGlassEffects(
                                    density = density,
                                    adaptiveLuminance = true,
                                    luminance = luminance(),
                                    blurRadiusPx = with(density) { 8.dp.toPx() } * (1f - progress),
                                    refractionHeightPx = with(density) { 10.dp.toPx() } * progress,
                                    refractionAmountPx = with(density) { 14.dp.toPx() } * progress,
                                    chromaticAberration = 1f
                                )
                            } else {
                                liquidBlur(with(density) { 8.dp.toPx() } * (1f - progress))
                                liquidLens(
                                    refractionHeight = with(density) { 10.dp.toPx() } * progress,
                                    refractionAmount = with(density) { 14.dp.toPx() } * progress,
                                    chromaticAberration = 1f
                                )
                            }
                        },
                        specular = {
                            val progress = dampedDragAnimation.pressProgress
                            LiquidSpecular.Ambient.copy(
                                width = 0.65.dp,
                                blurRadius = 0.35.dp,
                                alpha = lerp(if (isLightTheme) 0.40f else 0.28f, 0.92f, progress)
                            )
                        },
                        depthShadow = {
                            LiquidDepthShadow(
                                radius = lerp(4f, 8f, dampedDragAnimation.pressProgress).dp,
                                color = Color.Black.copy(alpha = if (isLightTheme) 0.16f else 0.18f)
                            )
                        },
                        depthInset = {
                            val progress = dampedDragAnimation.pressProgress
                            LiquidDepthInset(
                                radius = 4.dp * progress,
                                alpha = progress
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = (1f - progress).coerceIn(0f, 1f)))
                        }
                    )
                    .size(36.dp, 22.dp)
            )
        }
    }
}
