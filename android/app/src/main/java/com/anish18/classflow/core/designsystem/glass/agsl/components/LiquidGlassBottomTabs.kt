package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.Ios27GlassPresets
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27FloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FloatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidIos27Material
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidSpringMotion
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Authentic iOS 26/27 Floating Liquid Glass Tab Bar:
 * - Zero per-frame RenderEffect reallocations: frosted blur (`16.dp`) lives on static sibling
 *   layers whose GPU alpha fades smoothly (`1 -> 0`) on hold/drag, keeping 120fps responsiveness.
 * - Clean smoky translucent container (`0.58f` dark / `0.78f` light) + subtle pill fill (`0.095f`)
 *   and delicate `LiquidSpecular.Default` corner highlights (`width = 0.55..0.95.dp`) — no heavy
 *   white box borders or blurry neon streaks over icons.
 * - Edge meniscus refraction (`refractionHeight = 10.dp, refractionAmount = 14.dp`) keeps center
 *   icons and text razor-sharp inside the crystal droplet while curving edges around the lens.
 * - Direct pointer `snapTo` during finger scrub + elastic spring (`0.68f, 360f`) on release/tap.
 */
@Composable
fun LiquidGlassBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: LiquidGlassBackdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    adaptiveLuminance: Boolean = false,
    luminance: () -> Float = { 0.5f },
    tintDropletContent: Boolean = true,
    dropletContentTint: Color? = null,
    specular: (() -> LiquidSpecular?)? = { LiquidSpecular.Default },
    isLightTheme: Boolean = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark,
    content: @Composable RowScope.() -> Unit
) {
    val effectiveDropletTint = dropletContentTint ?: if (isLightTheme) Color(0xFF007AFF) else Color(0xFF0099FF)
    val supportsIos27Shader = LiquidGlass.supportsRefraction
    val fallbackContainerColor = remember(isLightTheme) { ios27FallbackSurfaceColor(isLightTheme) }
    val barSpecular: (() -> LiquidSpecular?)? = remember(isLightTheme, specular, supportsIos27Shader) {
        if (specular == null || supportsIos27Shader) null
        else {
            {
                specular()?.copy(
                    width = 0.70.dp,
                    blurRadius = 0.28.dp,
                    alpha = if (isLightTheme) 0.58f else 0.34f
                )
            }
        }
    }

    val baseBarLayer = rememberLiquidGlassLayer()
    val loupeGlassBackdrop = rememberLiquidMergedSource(backdrop, baseBarLayer)

    baseBarLayer.readSamplingState()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        if (tabsCount <= 0) return@BoxWithConstraints
        val barPaddingPx = with(density) { 4.dp.toPx() }
        val tabWidth = ((constraints.maxWidth.toFloat() - barPaddingPx * 2f) / tabsCount).coerceAtLeast(1f)
        val tabWidthDp = with(density) { tabWidth.toDp().value }.coerceAtLeast(1f)

        val offsetAnimation = remember { Animatable(0f) }
        var liveRubberOffsetPx by remember { mutableFloatStateOf(0f) }
        var useLiveRubberOffset by remember { mutableStateOf(false) }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember {
            mutableIntStateOf(selectedTabIndex())
        }
        val latestSelectedTabIndex by rememberUpdatedState(selectedTabIndex)
        var dragHighlightIndex by remember { mutableStateOf<Int?>(null) }
        val highlightedTabIndex = dragHighlightIndex ?: latestSelectedTabIndex()
        val dropletTintPaint = remember(effectiveDropletTint) {
            Paint().apply {
                colorFilter = ColorFilter.tint(effectiveDropletTint)
            }
        }
        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth, isLtr) {
            LiquidSpringMotion(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.28f,
                pressedScaleY = 73f / 54f,
                valueDampingRatio = 0.78f,
                valueStiffness = 600f,
                pressDampingRatio = 0.76f,
                pressStiffness = 720f,
                releaseDampingRatio = 0.80f,
                releaseStiffness = 380f,
                releaseWaitThreshold = 0.25f,
                onDragStarted = {
                    dragHighlightIndex = value.fastRoundToInt().coerceIn(0, tabsCount - 1)
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    dragHighlightIndex = null
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat(), liftLoupe = false)
                    val startOffset = if (useLiveRubberOffset) liveRubberOffsetPx else offsetAnimation.value
                    animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        offsetAnimation.snapTo(startOffset)
                        useLiveRubberOffset = false
                        liveRubberOffsetPx = 0f
                        offsetAnimation.animateTo(
                            0f,
                            spring(0.54f, 360f, 0.5f)
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    val nextValue =
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f).fastCoerceIn(
                            0f,
                            (tabsCount - 1).toFloat()
                        )
                    trackDragValue(nextValue)
                    dragHighlightIndex = nextValue.fastRoundToInt().coerceIn(0, tabsCount - 1)
                }
            )
        }

        // True vsync 2nd-order jelly oscillator:
        // volume-conserving stretch during scrub/flick + lift/stop puff + boundary wall squish,
        // sleeping cleanly when idle with zero per-frame overhead at rest.
        val jellyDeformState = remember { mutableFloatStateOf(0f) }
        val edgeSquishState = remember { mutableFloatStateOf(0f) }
        LaunchedEffect(tabWidthDp, dampedDragAnimation) {
            while (coroutineContext.isActive) {
                snapshotFlow {
                    abs(dampedDragAnimation.dragVelocity) > 0.02f ||
                        abs(edgeSquishState.floatValue) > 0.002f ||
                        dampedDragAnimation.pressProgress > 0.005f ||
                        abs(jellyDeformState.floatValue) > 0.002f
                }.first { it }

                var lastNanos = 0L
                var jellyPos = jellyDeformState.floatValue
                var jellyVel = 0f
                var prevSpeedDp = abs(dampedDragAnimation.dragVelocity) * tabWidthDp
                var prevPressP = dampedDragAnimation.pressProgress
                val omega = 20.5f
                val damping = 2f * 0.34f * omega
                val kSq = omega * omega

                while (coroutineContext.isActive) {
                    val now = withFrameNanos { it }
                    if (lastNanos == 0L) {
                        lastNanos = now
                        prevSpeedDp = abs(dampedDragAnimation.dragVelocity) * tabWidthDp
                        prevPressP = dampedDragAnimation.pressProgress
                        continue
                    }
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                    lastNanos = now

                    val speedDp = abs(dampedDragAnimation.dragVelocity) * tabWidthDp
                    val pressP = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                    val edgeSquish = edgeSquishState.floatValue
                    val accelDp = ((speedDp - prevSpeedDp) / dt).coerceIn(-3500f, 3500f)
                    val pressRate = ((pressP - prevPressP) / dt).coerceIn(-8f, 8f)
                    prevSpeedDp = speedDp
                    prevPressP = pressP

                    val velocityStretch = 0.25f * speedDp / (speedDp + 200f)
                    val brakingPush = (accelDp / 3500f).coerceIn(-0.08f, 0.06f) * 0.45f
                    val liftPulse = -pressRate * 0.012f
                    val targetDeform = (velocityStretch + edgeSquish + brakingPush).coerceIn(-0.18f, 0.24f)

                    val subSteps = 4
                    val subDt = dt / subSteps
                    repeat(subSteps) {
                        val force = (targetDeform - jellyPos) * kSq - damping * jellyVel + liftPulse * 22f
                        jellyVel += force * subDt
                        jellyPos += jellyVel * subDt
                    }
                    jellyDeformState.floatValue = jellyPos.coerceIn(-0.18f, 0.26f)

                    if (abs(jellyPos) < 0.0015f &&
                        abs(jellyVel) < 0.01f &&
                        speedDp < 4f &&
                        abs(edgeSquish) < 0.002f &&
                        pressP <= 0.005f
                    ) {
                        jellyDeformState.floatValue = 0f
                        break
                    }
                }
            }
        }
        fun currentJellyScale(): Pair<Float, Float> {
            val j = jellyDeformState.floatValue.fastCoerceIn(-0.18f, 0.26f)
            val jx = (1f + j).coerceIn(0.84f, 1.24f)
            val jy = (1f - j * 0.62f).coerceIn(0.85f, 1.12f)
            return jx to jy
        }
        LaunchedEffect(Unit) {
            snapshotFlow { latestSelectedTabIndex() }
                .collectLatest { index ->
                    if (index != currentIndex) {
                        currentIndex = index
                        dampedDragAnimation.animateToValue(index.toFloat(), liftLoupe = true)
                    }
                    dragHighlightIndex = null
                }
        }

        fun xToContinuousUnclamped(x: Float): Float {
            val localX = if (isLtr) x - barPaddingPx else (constraints.maxWidth.toFloat() - barPaddingPx - x)
            return (localX / tabWidth) - 0.5f
        }

        fun xToContinuousIndex(x: Float): Float =
            xToContinuousUnclamped(x).fastCoerceIn(0f, (tabsCount - 1).toFloat())

        fun xToDiscreteIndex(x: Float): Int {
            val localX = if (isLtr) x - barPaddingPx else (constraints.maxWidth.toFloat() - barPaddingPx - x)
            return (localX / tabWidth).toInt().coerceIn(0, tabsCount - 1)
        }

        // Unified bar-wide hold, damped 1:1 scrub-drag, boundary rubber-band, velocity flick, and tap controller
        val barGestureModifier = Modifier.pointerInput(tabsCount, tabWidth, isLtr) {
            val velocityTracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                down.consume()
                velocityTracker.resetTracking()
                velocityTracker.addPosition(down.uptimeMillis, Offset(down.position.x, 0f))

                val startX = down.position.x
                val startTab = xToDiscreteIndex(startX)
                var totalDx = 0f
                var lastX = startX
                var isDragging = false
                var isHolding = false
                var lastHapticTab = currentIndex
                val holdDelayMs = if (startTab == currentIndex) 110L else 160L
                val holdJob: Job = animationScope.launch {
                    delay(holdDelayMs)
                    isHolding = true
                    if (startTab != currentIndex) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val targetContinuous = xToContinuousIndex(lastX)
                    dampedDragAnimation.trackDragValue(targetContinuous)
                    dampedDragAnimation.press()
                    lastHapticTab = targetContinuous.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    dragHighlightIndex = lastHapticTab
                }

                val dragTriggerSlop = viewConfiguration.touchSlop * 0.9f
                var releaseX = startX
                var released = false
                val dirMultiplier = if (isLtr) 1f else -1f
                fun settleRubberOffset() {
                    edgeSquishState.floatValue = 0f
                    val startOffset = if (useLiveRubberOffset) liveRubberOffsetPx else offsetAnimation.value
                    animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        offsetAnimation.snapTo(startOffset)
                        useLiveRubberOffset = false
                        liveRubberOffsetPx = 0f
                        offsetAnimation.animateTo(0f, spring(0.54f, 360f, 0.5f))
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocityTracker.addPosition(change.uptimeMillis, Offset(change.position.x, 0f))
                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            releaseX = change.position.x
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        lastX = change.position.x
                        totalDx += delta.x

                        if (!isDragging && abs(totalDx) > dragTriggerSlop) {
                            holdJob.cancel()
                            isDragging = true
                            if (!isHolding) {
                                isHolding = true
                                dampedDragAnimation.press()
                            }
                        }

                        if (isDragging || (isHolding && startTab != currentIndex)) {
                            val rawContinuous = xToContinuousUnclamped(change.position.x)
                            val clampedContinuous = rawContinuous.fastCoerceIn(0f, (tabsCount - 1).toFloat())
                            dampedDragAnimation.trackDragValue(clampedContinuous)
                            val nextHover = clampedContinuous.fastRoundToInt().coerceIn(0, tabsCount - 1)
                            dragHighlightIndex = nextHover
                            if (nextHover != lastHapticTab) {
                                lastHapticTab = nextHover
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (isDragging) {
                                val overscroll = when {
                                    rawContinuous < 0f -> rawContinuous
                                    rawContinuous > (tabsCount - 1) -> rawContinuous - (tabsCount - 1)
                                    else -> 0f
                                }
                                edgeSquishState.floatValue = if (overscroll != 0f) {
                                    -(0.12f * abs(overscroll) / (abs(overscroll) + 0.7f))
                                } else {
                                    0f
                                }
                                val rubberPullPx = with(density) {
                                    (2f * dirMultiplier * overscroll / (abs(overscroll) + 1.2f)).dp.toPx()
                                }
                                val rawVelPx = velocityTracker.calculateVelocity().x
                                val momentumLeanPx = with(density) {
                                    ((rawVelPx / 1800f).fastCoerceIn(-1f, 1f) * 0.6f.dp.toPx())
                                }
                                useLiveRubberOffset = true
                                liveRubberOffsetPx = rubberPullPx + momentumLeanPx
                            }
                        }
                        change.consume()
                    }

                    holdJob.cancel()
                    released = true

                    if (isDragging) {
                        val velX = velocityTracker.calculateVelocity().x * dirMultiplier
                        val baseContinuous = xToContinuousIndex(releaseX)
                        val projected = (baseContinuous + (velX / tabWidth) * 0.14f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                        val finalTab = projected.fastRoundToInt().coerceIn(0, tabsCount - 1)
                        val changed = finalTab != currentIndex
                        currentIndex = finalTab
                        dragHighlightIndex = null
                        val flickVelTabsPerSec = (velX / tabWidth).fastCoerceIn(-24f, 24f)
                        dampedDragAnimation.animateToValue(finalTab.toFloat(), initialVelocity = flickVelTabsPerSec, liftLoupe = false)
                        settleRubberOffset()
                        if (changed) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnTabSelected(finalTab)
                    } else if (isHolding && startTab != currentIndex) {
                        val finalTab = dragHighlightIndex ?: startTab
                        currentIndex = finalTab
                        dragHighlightIndex = null
                        dampedDragAnimation.animateToValue(finalTab.toFloat(), liftLoupe = false)
                        settleRubberOffset()
                        latestOnTabSelected(finalTab)
                    } else if (isHolding) {
                        dragHighlightIndex = null
                        dampedDragAnimation.release()
                        settleRubberOffset()
                    } else {
                        val tappedTab = xToDiscreteIndex(releaseX)
                        dragHighlightIndex = null
                        settleRubberOffset()
                        if (tappedTab != currentIndex) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentIndex = tappedTab
                            dampedDragAnimation.animateToValue(tappedTab.toFloat(), liftLoupe = true)
                            latestOnTabSelected(tappedTab)
                        } else {
                            dampedDragAnimation.animateToValue(tappedTab.toFloat(), liftLoupe = false)
                        }
                    }
                } finally {
                    holdJob.cancel()
                    if (!released) {
                        dragHighlightIndex = null
                        dampedDragAnimation.release()
                        settleRubberOffset()
                    }
                }
            }
        }

        // Layer 1 (Apple LoupeTabBar base): Regular 2.6.dp frosted capsule + concentric 4.dp-inset
        // resting platter + per-pixel clipped unselected and magnified active icon rows.
        val restPlatterWidthPx = tabWidth
        val loupeWidthPx = tabWidth + with(density) { 30.dp.toPx() }
        val rowHeightPx = with(density) { 54.dp.toPx() }
        val loupeHeightPx = with(density) { 73.dp.toPx() }
        val maxLoupeOverhangPx = with(density) { 4.dp.toPx() }
        fun clampedRowCenterX(rowWidth: Float, prog: Float, maskHalfW: Float): Float {
            val rawCx = if (isLtr) {
                (dampedDragAnimation.value + 0.5f) * tabWidth
            } else {
                rowWidth - (dampedDragAnimation.value + 0.5f) * tabWidth
            }
            val edgeMarginPx = lerp(0f, barPaddingPx + maxLoupeOverhangPx, prog.fastCoerceIn(0f, 1f))
            val minCx = minOf(maskHalfW - edgeMarginPx, rowWidth * 0.5f)
            val maxCx = maxOf(rowWidth - maskHalfW + edgeMarginPx, rowWidth * 0.5f)
            return rawCx.coerceIn(minCx, maxCx)
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .graphicsLayer {
                    translationX = if (useLiveRubberOffset) liveRubberOffsetPx else offsetAnimation.value
                }
                .liquidGlassLayer(baseBarLayer)
                .drawLiquidGlass(
                    backdrop = backdrop,
                    shape = { LiquidCapsule() },
                    specular = barSpecular,
                    effects = {
                        val intensity = if (adaptiveLuminance) {
                            lerp(0.62f, 0.78f, 1f - luminance().coerceIn(0f, 1f))
                        } else {
                            0.72f
                        }
                        applyIos27FloatingChromeGlass(
                            density = density,
                            isLightTheme = isLightTheme,
                            lightIntensity = intensity,
                        )
                    },
                    depthShadow = { ios27FloatingChromeDepthShadow(isLightTheme) },
                    onDrawSurface = if (supportsIos27Shader) null else {
                        { drawRect(fallbackContainerColor) }
                    }
                )
                .padding(4.dp)
        ) {
            val selectionClipPath = remember { Path() }
            val selectionShape = remember { LiquidCapsule() }
            fun updateSelectionPath(rowWidth: Float): Pair<Offset, Pair<Float, Float>> {
                val p = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                val (jellyX, jellyY) = currentJellyScale()
                val maskWidth = lerp(restPlatterWidthPx, loupeWidthPx, p).coerceAtLeast(rowHeightPx) * jellyX
                val maskHeight = lerp(rowHeightPx, loupeHeightPx, p).coerceAtLeast(1f) * jellyY
                val cx = clampedRowCenterX(rowWidth, p, maskWidth * 0.5f)
                val cy = rowHeightPx / 2f
                selectionClipPath.rewind()
                selectionClipPath.addOutline(
                    selectionShape.createOutline(
                        size = Size(maskWidth, maskHeight),
                        layoutDirection = LayoutDirection.Ltr,
                        density = density
                    )
                )
                selectionClipPath.translate(Offset(cx - maskWidth * 0.5f, cy - maskHeight * 0.5f))
                return Offset(cx, cy) to (jellyX to jellyY)
            }

            // Concentric resting platter pill inside the 62.dp bar (54.dp tall, 4.dp inset on all 4 edges).
            // Dark recessed cutout (#0A0A0A over #202020 bar in Dark mode) fading smoothly as Loupe rises.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val restOpacity = (1f - dampedDragAnimation.pressProgress).fastCoerceIn(0f, 1f)
                        if (restOpacity > 0.005f) {
                            updateSelectionPath(size.width)
                            val platterColor = if (isLightTheme) {
                                Color(0xFF000000).copy(alpha = 0.075f * restOpacity)
                            } else {
                                Color(0xFF000000).copy(alpha = 0.68f * restOpacity)
                            }
                            drawPath(selectionClipPath, color = platterColor)
                        }
                    }
            )

            // Unselected icon/label row: clipped OUTSIDE the active indicator/loupe capsule.
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides { 1f },
                LocalLiquidBottomTabHighlightedIndex provides { -1 }
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            updateSelectionPath(size.width)
                            clipPath(selectionClipPath, ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }

            // Selected tinted icon/label row: clipped INSIDE the indicator/loupe capsule and scaled
            // up by 1/(1 - 0.14) around the loupe center so 0.86x loupe shrink restores natural size.
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.10f, dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f))
                },
                LocalLiquidBottomTabHighlightedIndex provides { highlightedTabIndex }
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val (center, _) = updateSelectionPath(size.width)
                            val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                            val tintScale = lerp(1f, 1f / (1f - 0.14f), p)
                            clipPath(selectionClipPath, ClipOp.Intersect) {
                                scale(scaleX = tintScale, scaleY = tintScale, pivot = center) {
                                    if (tintDropletContent) {
                                        drawContext.canvas.saveLayer(
                                            Rect(-64f, -64f, size.width + 64f, size.height + 64f),
                                            dropletTintPaint
                                        )
                                        this@drawWithContent.drawContent()
                                        drawContext.canvas.restore()
                                    } else {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }

        // Layer 2 (Loupe): Unfrosted clear crystal lens positioned over the active indicator.
        // Hidden cleanly at rest (pressProgress <= 0.01); on hold/drag, shrinks baseBar + backdrop
        // by 14% and applies rim-only 15dp/10dp refraction with -0.30 chromatic dispersion.
        if (dampedDragAnimation.pressProgress > 0.01f) {
            val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
            val loupeLayerBlock: GraphicsLayerScope.() -> Unit = {
                val prog = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                val (jellyX, jellyY) = currentJellyScale()
                scaleX = lerp(restPlatterWidthPx / loupeWidthPx, 1f, prog).coerceAtLeast(0.5f) * jellyX
                scaleY = lerp(54f / 73f, 1f, prog).coerceAtLeast(0.5f) * jellyY
            }

            Box(
                Modifier
                    .layout { measurable, _ ->
                        val w = loupeWidthPx.roundToInt().coerceAtLeast(1)
                        val h = loupeHeightPx.roundToInt().coerceAtLeast(1)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(0, 0) {
                            placeable.place(0, -h / 2)
                        }
                    }
                    .graphicsLayer {
                        clip = false
                        val rowWidth = (constraints.maxWidth.toFloat() - barPaddingPx * 2f).coerceAtLeast(1f)
                        val prog = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                        val (jellyX, _) = currentJellyScale()
                        val maskWidth = lerp(restPlatterWidthPx, loupeWidthPx, prog).coerceAtLeast(rowHeightPx) * jellyX
                        val rowCx = clampedRowCenterX(rowWidth, prog, maskWidth * 0.5f)
                        val rubberPx = if (useLiveRubberOffset) liveRubberOffsetPx else offsetAnimation.value
                        val cx = barPaddingPx + rowCx + rubberPx
                        translationX = cx - loupeWidthPx / 2f
                    }
                    .drawLiquidGlass(
                        backdrop = loupeGlassBackdrop,
                        shape = { LiquidCapsule() },
                        effects = {
                            val rawProg = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                            val prog = rawProg.fastCoerceIn(0f, 1f)
                            liquidLens(
                                refractionHeight = with(density) { (16f * rawProg).dp.toPx().coerceAtLeast(0f) },
                                refractionAmount = with(density) { (15.5f * rawProg).dp.toPx().coerceAtLeast(0f) },
                                depthEffect = false,
                                chromaticAberration = -0.34f * prog,
                                fitToShape = false,
                                backdropScale = lerp(1f, 0.86f, prog),
                                outwardLens = false,
                            )
                            liquidIos27Material(
                                Ios27GlassPresets.dropletLens(
                                    isLightTheme = isLightTheme,
                                    pressProgress = prog,
                                )
                            )
                        },
                        specular = if (supportsIos27Shader) null else {
                            {
                                LiquidSpecular.Default.copy(
                                    width = lerp(0.35f, 1.0f, p).dp,
                                    blurRadius = 0.28.dp,
                                    alpha = lerp(0.10f, 0.82f, p)
                                )
                            }
                        },
                        depthShadow = {
                            val prog = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                            LiquidDepthShadow(
                                radius = lerp(4f, 18f, prog).dp,
                                offset = DpOffset(0.dp, lerp(1f, 6f, prog).dp),
                                color = Color.Black.copy(alpha = lerp(0.03f, if (isLightTheme) 0.12f else 0.22f, prog))
                            )
                        },
                        layerBlock = loupeLayerBlock,
                        onDrawSurface = null,
                    )
            )
        }

        // Full-width hit target overlay
        Box(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .then(barGestureModifier)
        )
    }
}
