package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.interaction.DampedDragAnimation
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.backdrop.shadow.InnerShadow
import com.anish18.classflow.core.designsystem.glass.backdrop.shadow.Shadow
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import kotlin.math.abs

@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    visibilityThreshold: Float = 0.01f,
    backdrop: Backdrop = LocalBackdrop.current,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.Unspecified
) {
    val isLightTheme = !ThemeState.isDark
    val effectiveAccent =
        if (accentColor.isSpecified) accentColor
        else if (isLightTheme) Color(0xFF0088FF)
        else Color(0xFF0091FF)

    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.2f)
        else Color(0xFF787880).copy(0.36f)

    val trackBackdrop = rememberLayerBackdrop()

    val initialVal = remember { value() }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = initialVal,
            valueRange = valueRange,
            visibilityThreshold = visibilityThreshold,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> }
        )
    }

    val currentValue = value()
    LaunchedEffect(currentValue) {
        if (abs(dampedDragAnimation.targetValue - currentValue) > 0.001f) {
            dampedDragAnimation.updateValue(currentValue)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        val thumbWidthPx = with(density) { 40.dp.toPx() }
        val maxThumbTravel = (trackWidth - thumbWidthPx).coerceAtLeast(0f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(trackWidth, valueRange, isLtr) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        dampedDragAnimation.press()

                        var isDragging = false
                        var currentVal = dampedDragAnimation.value
                        val dragStartPos = down.position.x

                        val change = awaitTouchSlopOrCancellation(down.id) { touchChange, overSlop ->
                            touchChange.consume()
                            isDragging = true
                            val delta = rangeSpan * (overSlop.x / trackWidth)
                            currentVal = if (isLtr) {
                                (currentVal + delta).coerceIn(valueRange.start, valueRange.endInclusive)
                            } else {
                                (currentVal - delta).coerceIn(valueRange.start, valueRange.endInclusive)
                            }
                            dampedDragAnimation.snapValue(currentVal)
                            onValueChange(currentVal)
                        }


                        if (change != null && isDragging) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val dragEvent = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (dragEvent.changedToUpIgnoreConsumed()) {
                                    dragEvent.consume()
                                    break
                                }
                                val deltaPx = dragEvent.position.x - dragEvent.previousPosition.x
                                dragEvent.consume()
                                if (deltaPx != 0f) {
                                    val delta = rangeSpan * (deltaPx / trackWidth)
                                    currentVal = if (isLtr) {
                                        (currentVal + delta).coerceIn(valueRange.start, valueRange.endInclusive)
                                    } else {
                                        (currentVal - delta).coerceIn(valueRange.start, valueRange.endInclusive)
                                    }
                                    dampedDragAnimation.snapValue(currentVal)
                                    onValueChange(currentVal)
                                }
                            }
                            dampedDragAnimation.release()
                            onValueChangeFinished()
                        } else if (!isDragging) {
                            // Tap to seek
                            val progress = (dragStartPos / trackWidth).coerceIn(0f, 1f)
                            val targetVal = if (isLtr) {
                                (valueRange.start + progress * rangeSpan).coerceIn(valueRange.start, valueRange.endInclusive)
                            } else {
                                (valueRange.endInclusive - progress * rangeSpan).coerceIn(valueRange.start, valueRange.endInclusive)
                            }
                            dampedDragAnimation.animateToValue(targetVal)
                            onValueChange(targetVal)
                            dampedDragAnimation.release()
                            onValueChangeFinished()
                        }

                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Track Layer
            Box(Modifier.layerBackdrop(trackBackdrop)) {
                Box(
                    Modifier
                        .clip(Capsule())
                        .background(trackColor)
                        .height(5.dp)
                        .fillMaxWidth()
                )

                Box(
                    Modifier
                        .clip(Capsule())
                        .background(effectiveAccent)
                        .height(5.dp)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val width = (constraints.maxWidth * dampedDragAnimation.progress)
                                .fastRoundToInt()
                                .coerceIn(0, constraints.maxWidth)
                            layout(width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                )
            }

            // Glass Lens Bubble Thumb
            val thumbTranslationX = (maxThumbTravel * dampedDragAnimation.progress).coerceIn(0f, maxThumbTravel)

            Box(
                Modifier
                    .graphicsLayer {
                        translationX = if (isLtr) thumbTranslationX else (trackWidth - thumbWidthPx - thumbTranslationX)
                    }
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            backdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val scaleX = lerp(2f / 3f, 1f, progress)
                                val scaleY = lerp(0f, 1f, progress)
                                scale(scaleX, scaleY) {
                                    drawBackdrop()
                                }
                            }
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(8.dp.toPx() * (1f - progress))
                            lens(
                                10.dp.toPx() * progress,
                                14.dp.toPx() * progress,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 4.dp,
                                color = Color.Black.copy(alpha = 0.05f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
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
                            drawRect(Color.White.copy(alpha = 1f - progress))
                        }
                    )
                    .size(40.dp, 22.dp)
            )
        }
    }
}

@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    accentColor: Color = Color.Unspecified
) {
    LiquidSlider(
        value = { value },
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = modifier,
        accentColor = accentColor
    )
}
