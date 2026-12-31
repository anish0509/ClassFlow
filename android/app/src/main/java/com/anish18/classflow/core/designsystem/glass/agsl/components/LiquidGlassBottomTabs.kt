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
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toIntSize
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
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.drawPlainLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.GlassMaterialPresets
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidGlassSurfaceMaterial
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidIconLens
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLoupeDome
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidSpringMotion
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Authentic native glass Floating Liquid Glass Tab Bar:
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
    onPressProgressChanged: ((Float) -> Unit)? = null,
    onActiveTabFractionChanged: ((Float) -> Unit)? = null,
    hideBaseChromeForUnion: (() -> Float)? = null,
    unionBackgroundSource: LiquidGlassBackdrop? = null,
    content: @Composable RowScope.() -> Unit
) {
    val effectiveDropletTint = dropletContentTint ?: if (isLightTheme) Color(0xFF008DF5) else Color(0xFF069BFF)
    val pressedDropletTint = if (isLightTheme) Color(0xFF0095FF) else Color(0xFF26BAFF)
    val supportsLiquidShader = LiquidGlass.supportsRefraction
    val fallbackContainerColor = remember(isLightTheme) { glassFallbackSurfaceColor(isLightTheme) }
    val barSpecular: (() -> LiquidSpecular?)? = remember(isLightTheme, specular, supportsLiquidShader) {
        if (specular == null || supportsLiquidShader) null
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
    val activeIconsLayer = rememberLiquidGlassLayer()
    val loupeGlassBackdrop = if (unionBackgroundSource != null) {
        rememberLiquidMergedSource(backdrop, unionBackgroundSource)
    } else {
        rememberLiquidMergedSource(backdrop, baseBarLayer)
    }

    baseBarLayer.readSamplingState()
    activeIconsLayer.readSamplingState()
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
        var lastTintStep by remember(effectiveDropletTint, pressedDropletTint) { mutableIntStateOf(-1) }
        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth, isLtr) {
            LiquidSpringMotion(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.28f,
                pressedScaleY = 73f / 52f,
                valueDampingRatio = 0.72f,
                valueStiffness = 340f,
                pressDampingRatio = 0.74f,
                pressStiffness = 540f,
                releaseDampingRatio = 0.76f,
                releaseStiffness = 400f,
                releaseWaitThreshold = 0.30f,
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

        // True vsync 2nd-order asymmetric liquid-mercury oscillator:
        // elongates along travel velocity and subtly biases its center backward on launch /
        // forward on catch-up, matching iOS 27.2 leading-vs-trailing droplet dynamics.
        val jellyDeformState = remember { mutableFloatStateOf(0f) }
        val tailBiasState = remember { mutableFloatStateOf(0f) }
        val edgeSquishState = remember { mutableFloatStateOf(0f) }
        LaunchedEffect(tabWidthDp, dampedDragAnimation) {
            while (coroutineContext.isActive) {
                snapshotFlow {
                    abs(dampedDragAnimation.dragVelocity) > 0.02f ||
                        abs(edgeSquishState.floatValue) > 0.002f ||
                        dampedDragAnimation.pressProgress > 0.005f ||
                        abs(jellyDeformState.floatValue) > 0.002f ||
                        abs(tailBiasState.floatValue) > 0.002f
                }.first { it }

                var lastNanos = 0L
                var jellyPos = jellyDeformState.floatValue
                var jellyVel = 0f
                var tailPos = tailBiasState.floatValue
                var tailVel = 0f
                var prevSpeedDp = abs(dampedDragAnimation.dragVelocity) * tabWidthDp
                var prevPressP = dampedDragAnimation.pressProgress
                val omega = 20.5f
                val damping = 2f * 0.64f * omega
                val kSq = omega * omega
                val tailOmega = 19.5f
                val tailDamping = 2f * 0.70f * tailOmega
                val tailKSq = tailOmega * tailOmega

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

                    val signedVelTabs = dampedDragAnimation.dragVelocity * if (isLtr) 1f else -1f
                    val speedDp = abs(signedVelTabs) * tabWidthDp
                    val pressP = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                    val edgeSquish = edgeSquishState.floatValue
                    val accelDp = ((speedDp - prevSpeedDp) / dt).coerceIn(-3800f, 3800f)
                    val pressRate = ((pressP - prevPressP) / dt).coerceIn(-8f, 8f)
                    prevSpeedDp = speedDp
                    prevPressP = pressP

                    val velocityStretch = 0.42f * speedDp / (speedDp + 190f)
                    val brakingPush = (accelDp / 3800f).coerceIn(-0.08f, 0.06f) * 0.40f
                    val liftPulse = -pressRate * 0.010f
                    val targetDeform = (velocityStretch + edgeSquish + brakingPush).coerceIn(-0.15f, 0.36f)
                    // Slight trailing lag opposite velocity gives liquid-mercury asymmetry
                    val dirSign = if (signedVelTabs >= 0f) 1f else -1f
                    val targetTail = -dirSign * (0.11f * speedDp / (speedDp + 220f))

                    val subSteps = 4
                    val subDt = dt / subSteps
                    repeat(subSteps) {
                        val force = (targetDeform - jellyPos) * kSq - damping * jellyVel + liftPulse * 20f
                        jellyVel += force * subDt
                        jellyPos += jellyVel * subDt
                        val tForce = (targetTail - tailPos) * tailKSq - tailDamping * tailVel
                        tailVel += tForce * subDt
                        tailPos += tailVel * subDt
                    }
                    jellyDeformState.floatValue = jellyPos.coerceIn(-0.14f, 0.32f)
                    tailBiasState.floatValue = tailPos.coerceIn(-0.14f, 0.14f)

                    if (abs(jellyPos) < 0.0015f &&
                        abs(jellyVel) < 0.01f &&
                        abs(tailPos) < 0.0015f &&
                        abs(tailVel) < 0.01f &&
                        speedDp < 4f &&
                        abs(edgeSquish) < 0.002f &&
                        pressP <= 0.005f
                    ) {
                        jellyDeformState.floatValue = 0f
                        tailBiasState.floatValue = 0f
                        break
                    }
                }
            }
        }
        fun currentJellyScale(): Pair<Float, Float> {
            val j = jellyDeformState.floatValue.fastCoerceIn(-0.15f, 0.36f)
            val jx = (1f + j).coerceIn(0.85f, 1.38f)
            val jy = (1f - j * 0.44f).coerceIn(0.84f, 1.10f)
            return jx to jy
        }
        val latestOnPressProgressChanged by rememberUpdatedState(onPressProgressChanged)
        val latestOnActiveTabFractionChanged by rememberUpdatedState(onActiveTabFractionChanged)
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { dampedDragAnimation.pressProgress }
                .collectLatest { prog ->
                    latestOnPressProgressChanged?.invoke(prog)
                }
        }
        LaunchedEffect(dampedDragAnimation, tabsCount) {
            snapshotFlow {
                (dampedDragAnimation.value / (tabsCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            }.collectLatest { frac ->
                latestOnActiveTabFractionChanged?.invoke(frac)
            }
        }
        LaunchedEffect(Unit) {
            snapshotFlow { latestSelectedTabIndex() }
                .collectLatest { index ->
                    if (index != currentIndex) {
                        val jump = abs(index - currentIndex)
                        currentIndex = index
                        dragHighlightIndex = null
                        dampedDragAnimation.animateToValue(
                            index.toFloat(),
                            liftLoupe = true,
                            liftPeak = 0.94f,
                            glideDelayMs = if (jump > 1) 44L else 62L
                        )
                    }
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

        // Unified bar-wide hold, damped scrub-drag, boundary rubber-band, velocity flick, and tap controller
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
                        val projected = (baseContinuous + (velX / tabWidth) * 0.18f)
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
                            val jump = abs(tappedTab - currentIndex)
                            currentIndex = tappedTab
                            dampedDragAnimation.animateToValue(
                                tappedTab.toFloat(),
                                liftLoupe = true,
                                liftPeak = 0.94f,
                                glideDelayMs = if (jump > 1) 44L else 62L
                            )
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

        // Layer 1 (iOS 27.2 TabView base): RGB(31) rest capsule with crisp ~RGB(84..107) hairline rim,
        // subtle 62->64.7dp swell + position-dependent elastic pull (measured -13dp Home -> -7dp Settings).
        val restPlatterWidthPx = tabWidth + with(density) { 4.dp.toPx() }
        val loupeWidthPx = tabWidth + with(density) { 25.dp.toPx() }
        val rowHeightPx = with(density) { 52.dp.toPx() }
        val loupeHeightPx = with(density) { 73.dp.toPx() }
        val barPullLeftHomePx = with(density) { 2.5.dp.toPx() }
        val maxLeftOverhangPx = with(density) { 13.5.dp.toPx() }
        val maxRightOverhangPx = with(density) { 12.0.dp.toPx() }
        val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val barSwellScaleXTarget = (barWidthPx + with(density) { 6.dp.toPx() }) / barWidthPx
        val barSwellScaleYTarget = 64.7f / 62f
        fun currentElasticShiftPx(prog: Float): Float {
            val tabFrac = (dampedDragAnimation.value / (tabsCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            return -barPullLeftHomePx * (1f - tabFrac) * prog.fastCoerceIn(0f, 1f) * if (isLtr) 1f else -1f
        }
        fun clampedRowCenterX(rowWidth: Float, prog: Float, maskHalfW: Float): Float {
            val tailPx = tailBiasState.floatValue * tabWidth
            val rawCx = if (isLtr) {
                (dampedDragAnimation.value + 0.5f) * tabWidth + tailPx
            } else {
                rowWidth - (dampedDragAnimation.value + 0.5f) * tabWidth - tailPx
            }
            val leftMarginPx = lerp(0f, barPaddingPx + maxLeftOverhangPx, prog.fastCoerceIn(0f, 1f))
            val rightMarginPx = lerp(0f, barPaddingPx + maxRightOverhangPx, prog.fastCoerceIn(0f, 1f))
            val minCx = minOf(maskHalfW - leftMarginPx, rowWidth * 0.5f)
            val maxCx = maxOf(rowWidth - maskHalfW + rightMarginPx, rowWidth * 0.5f)
            return rawCx.coerceIn(minCx, maxCx)
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .graphicsLayer {
                    val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                    scaleX = lerp(1f, barSwellScaleXTarget, p)
                    scaleY = lerp(1f, barSwellScaleYTarget, p)
                    translationX = (if (useLiveRubberOffset) liveRubberOffsetPx else offsetAnimation.value) + currentElasticShiftPx(p)
                }
                .liquidGlassLayer(baseBarLayer)
        ) {
            // Separate chrome layer fades out smoothly when MainScreen swaps to the unified bar+orb metaball
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = (1f - (hideBaseChromeForUnion?.invoke() ?: 0f)).coerceIn(0f, 1f)
                    }
                    .drawLiquidGlass(
                        backdrop = backdrop,
                        shape = { LiquidCapsule() },
                        specular = barSpecular,
                        effects = {
                            val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                            val baseIntensity = if (adaptiveLuminance) {
                                lerp(0.62f, 0.78f, 1f - luminance().coerceIn(0f, 1f))
                            } else {
                                if (isLightTheme) 0.76f else 0.72f
                            }
                            applyFloatingChromeGlass(
                                density = density,
                                isLightTheme = isLightTheme,
                                lightIntensity = lerp(baseIntensity, baseIntensity + 0.18f, p),
                            )
                        },
                        depthShadow = { floatingChromeDepthShadow(isLightTheme) },
                        onDrawSurface = {
                            if (!supportsLiquidShader) {
                                drawRect(fallbackContainerColor)
                            }
                            val holdLift = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                            if (holdLift > 0.005f) {
                                drawRect(
                                    Color.White.copy(
                                        alpha = (if (isLightTheme) 0.03f else 0.068f) * holdLift
                                    )
                                )
                            }
                        }
                    )
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 5.dp)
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
                                Color(0xFF000000).copy(alpha = 0.074f * restOpacity)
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

            // Selected tinted icon/label row:
            // - At rest (p <= 0.01f): clipped straight inside the recessed active pill.
            // - On hold/drag (p > 0.01f): recorded to transparent [activeIconsLayer] so Layer 3
            //   refracts active icons independently through the thick-glass curved meniscus wall
            //   without folding the dark bar border into top/bottom eye-slot artifacts.
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.22f, dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f))
                },
                LocalLiquidBottomTabHighlightedIndex provides { highlightedTabIndex }
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                activeIconsLayer.layerCoordinates = coords
                            }
                        }
                        .drawWithContent {
                            val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                            if (tintDropletContent) {
                                val tintStep = (p * 16f).roundToInt().coerceIn(0, 16)
                                if (tintStep != lastTintStep) {
                                    lastTintStep = tintStep
                                    dropletTintPaint.colorFilter = ColorFilter.tint(
                                        lerpColor(effectiveDropletTint, pressedDropletTint, tintStep / 16f)
                                    )
                                }
                            }
                            if (p <= 0.01f) {
                                updateSelectionPath(size.width)
                                clipPath(selectionClipPath, ClipOp.Intersect) {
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
                            } else {
                                activeIconsLayer.graphicsLayer.record(size.toIntSize()) {
                                    val prevDensity = drawContext.density
                                    drawContext.density = density
                                    try {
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
                                    } finally {
                                        drawContext.density = prevDensity
                                    }
                                }
                                activeIconsLayer.notifyContentRecorded()
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
            }
        }

        // Layer 2 (Loupe Glass Dome) + Layer 3 (Independently Refracted Active Icons):
        // Separates bar/backdrop refraction (monotonic outward convex crescent, zero eye-slots)
        // from active icon refraction (strong inward meniscus wrap around curved left/right walls).
        if (dampedDragAnimation.pressProgress > 0.01f) {
            val p = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
            val loupeLayerBlock: GraphicsLayerScope.() -> Unit = {
                val prog = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                val (jellyX, jellyY) = currentJellyScale()
                scaleX = lerp(restPlatterWidthPx / loupeWidthPx, 1f, prog).coerceAtLeast(0.5f) * jellyX
                scaleY = lerp(52f / 73f, 1f, prog).coerceAtLeast(0.5f) * jellyY
            }
            val loupePlacementModifier = Modifier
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
                    val cx = barPaddingPx + rowCx + rubberPx + currentElasticShiftPx(prog)
                    translationX = cx - loupeWidthPx / 2f
                }

            // Layer 2: Crystal 3D liquid-glass dome refracting app backdrop (Layer 0) + frosted bar (Layer 1)
            Box(
                loupePlacementModifier.drawLiquidGlass(
                    backdrop = loupeGlassBackdrop,
                    shape = { LiquidCapsule() },
                    effects = {
                        val prog = dampedDragAnimation.pressProgress.fastCoerceIn(0f, 1f)
                        liquidLoupeDome(
                            pressProgress = prog,
                            isLightTheme = isLightTheme,
                            densityPx = density.density,
                        )
                    },
                    specular = if (supportsLiquidShader) null else {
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
                            radius = lerp(2f, 11f, prog).dp,
                            offset = DpOffset(0.dp, lerp(0.5f, 3.0f, prog).dp),
                            color = Color.Black.copy(alpha = lerp(0.02f, if (isLightTheme) 0.14f else 0.42f, prog))
                        )
                    },
                    layerBlock = loupeLayerBlock,
                    onDrawSurface = null,
                )
            )

            // Layer 3: Isolated blue active icons refracted with smooth finite-slope pow(t, 2.2)
            // meniscus curve — wraps Schedule/Courses cleanly without claw tearing or harsh white leak.
            Box(
                loupePlacementModifier.drawPlainLiquidGlass(
                    backdrop = activeIconsLayer,
                    shape = { LiquidCapsule() },
                    effects = {
                        val rawProg = dampedDragAnimation.pressProgress.coerceAtLeast(0f)
                        liquidIconLens(
                            refractionHeight = with(density) { (16.0f * rawProg).dp.toPx().coerceAtLeast(0f) },
                            refractionAmount = with(density) { (9.0f * rawProg).dp.toPx().coerceAtLeast(0f) },
                            isLightTheme = isLightTheme,
                        )
                    },
                    layerBlock = loupeLayerBlock,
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
