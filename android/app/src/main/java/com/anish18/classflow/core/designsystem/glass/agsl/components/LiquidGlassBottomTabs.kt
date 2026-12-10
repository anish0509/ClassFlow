package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidPressRipple
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidSpringMotion
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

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
    val effectiveDropletTint = dropletContentTint ?: if (isLightTheme) Color(0xFF007AFF) else Color(0xFF0A84FF)
    val containerColor = if (isLightTheme) Color(0xFFFAFAFC).copy(0.42f)
    else Color(0xFF17171C).copy(0.24f)
    val barSpecular = remember(isLightTheme, specular) {
        if (specular == null) null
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

    val blurVeilBackdrop = rememberLiquidGlassLayer()
    val blueIconsBackdrop = rememberLiquidGlassLayer()
    val dropletGlassBackdrop = rememberLiquidMergedSource(backdrop, blurVeilBackdrop)

    blurVeilBackdrop.readSamplingState()
    blueIconsBackdrop.readSamplingState()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val barPaddingPx = with(density) { 4.dp.toPx() }
        val tabWidth = ((constraints.maxWidth.toFloat() - barPaddingPx * 2f) / tabsCount).coerceAtLeast(1f)

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth.coerceAtLeast(1)).fastCoerceIn(-1f, 1f)
                with(density) {
                    4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember(selectedTabIndex) {
            mutableIntStateOf(selectedTabIndex())
        }
        var dragHighlightIndex by remember { mutableStateOf<Int?>(null) }
        val highlightedTabIndex = dragHighlightIndex ?: selectedTabIndex()
        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth, isLtr) {
            LiquidSpringMotion(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.21f,
                pressedScaleY = 74f / 54f,
                onDragStarted = {
                    dragHighlightIndex = value.fastRoundToInt().coerceIn(0, tabsCount - 1)
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    dragHighlightIndex = null
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(0.75f, 320f, 0.5f)
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    val nextValue =
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f).fastCoerceIn(
                            0f,
                            (tabsCount - 1).toFloat()
                        )
                    snapDragValue(nextValue)
                    dragHighlightIndex = nextValue.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }
        LaunchedEffect(selectedTabIndex) {
            snapshotFlow { selectedTabIndex() }
                .collectLatest { index ->
                    if (index != currentIndex) {
                        currentIndex = index
                        dampedDragAnimation.animateToValue(index.toFloat())
                    }
                    dragHighlightIndex = null
                }
        }

        val interactiveSpecular = remember(animationScope, tabWidth, isLtr) {
            LiquidPressRipple(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        fun xToContinuousIndex(x: Float): Float {
            val localX = if (isLtr) x - barPaddingPx else (constraints.maxWidth.toFloat() - barPaddingPx - x)
            return ((localX / tabWidth) - 0.5f).fastCoerceIn(0f, (tabsCount - 1).toFloat())
        }

        fun xToDiscreteIndex(x: Float): Int {
            val localX = if (isLtr) x - barPaddingPx else (constraints.maxWidth.toFloat() - barPaddingPx - x)
            return (localX / tabWidth).toInt().coerceIn(0, tabsCount - 1)
        }

        // Unified bar-wide hold, 1:1 scrub-drag, velocity flick, and tap controller
        val barGestureModifier = Modifier.pointerInput(tabsCount, tabWidth, isLtr) {
            val velocityTracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                velocityTracker.resetTracking()
                velocityTracker.addPosition(down.uptimeMillis, Offset(down.position.x, 0f))

                val startX = down.position.x
                val startTab = xToDiscreteIndex(startX)
                var totalDx = 0f
                var totalDy = 0f
                var lastX = startX
                var isDragging = false
                var isHolding = startTab == currentIndex
                var lastHapticTab = currentIndex
                var holdJob: Job? = null

                if (isHolding) {
                    dragHighlightIndex = currentIndex
                    dampedDragAnimation.press()
                } else {
                    holdJob = animationScope.launch {
                        delay(100L)
                        isHolding = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val targetContinuous = xToContinuousIndex(lastX)
                        dampedDragAnimation.snapDragValue(targetContinuous)
                        dampedDragAnimation.press()
                        lastHapticTab = targetContinuous.fastRoundToInt().coerceIn(0, tabsCount - 1)
                        dragHighlightIndex = lastHapticTab
                    }
                }

                val touchSlop = viewConfiguration.touchSlop
                var releaseX = startX
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    velocityTracker.addPosition(change.uptimeMillis, Offset(change.position.x, 0f))
                    if (change.changedToUpIgnoreConsumed()) {
                        releaseX = change.position.x
                        change.consume()
                        break
                    }
                    val delta = change.positionChange()
                    lastX = change.position.x
                    totalDx += delta.x
                    totalDy += delta.y

                    if (!isDragging && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop * 1.5f)) {
                        if (abs(totalDx) >= abs(totalDy)) {
                            holdJob?.cancel()
                            isDragging = true
                            if (!isHolding) {
                                isHolding = true
                                dampedDragAnimation.press()
                            }
                        }
                    }

                    if (isDragging || isHolding) {
                        val continuousVal = xToContinuousIndex(change.position.x)
                        val dirMult = if (isLtr) 1f else -1f
                        val instantVel = (velocityTracker.calculateVelocity().x * dirMult / tabWidth) /
                            (tabsCount - 1).coerceAtLeast(1).toFloat()
                        if (isDragging || startTab != currentIndex) {
                            dampedDragAnimation.snapDragValue(continuousVal, instantVel)
                        }
                        val nextHover = continuousVal.fastRoundToInt().coerceIn(0, tabsCount - 1)
                        dragHighlightIndex = nextHover
                        if (nextHover != lastHapticTab) {
                            lastHapticTab = nextHover
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (isDragging) {
                            val clampedOffset = (change.position.x - startX)
                            animationScope.launch {
                                offsetAnimation.snapTo(clampedOffset * 0.28f)
                            }
                        }
                        change.consume()
                    }
                }

                holdJob?.cancel()

                if (isDragging) {
                    val dirMultiplier = if (isLtr) 1f else -1f
                    val velX = velocityTracker.calculateVelocity().x * dirMultiplier
                    val baseContinuous = xToContinuousIndex(releaseX)
                    val projected = (baseContinuous + (velX / tabWidth) * 0.14f)
                        .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    val finalTab = projected.fastRoundToInt().coerceIn(0, tabsCount - 1)
                    val changed = finalTab != currentIndex
                    currentIndex = finalTab
                    dragHighlightIndex = null
                    dampedDragAnimation.animateToValue(finalTab.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(0.72f, 320f, 0.5f))
                    }
                    if (changed) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    latestOnTabSelected(finalTab)
                } else if (isHolding && startTab != currentIndex) {
                    val finalTab = dragHighlightIndex ?: startTab
                    currentIndex = finalTab
                    dragHighlightIndex = null
                    dampedDragAnimation.animateToValue(finalTab.toFloat())
                    latestOnTabSelected(finalTab)
                } else if (isHolding) {
                    dragHighlightIndex = null
                    dampedDragAnimation.release()
                } else {
                    val tappedTab = xToDiscreteIndex(releaseX)
                    dragHighlightIndex = null
                    if (tappedTab != currentIndex) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentIndex = tappedTab
                        dampedDragAnimation.animateToValue(tappedTab.toFloat())
                        latestOnTabSelected(tappedTab)
                    } else {
                        dampedDragAnimation.animateToValue(tappedTab.toFloat())
                    }
                }
            }
        }

        // Layer 1: Static Frosted Base Bar with White/Black Inactive Icons
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides { 1f },
            LocalLiquidBottomTabHighlightedIndex provides { highlightedTabIndex }
        ) {
            Row(
                Modifier
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawLiquidGlass(
                        backdrop = backdrop,
                        shape = { LiquidCapsule() },
                        specular = barSpecular,
                        effects = {
                            applyLiquidGlassEffects(
                                density = density,
                                adaptiveLuminance = adaptiveLuminance,
                                luminance = luminance(),
                                blurRadiusPx = with(density) { 2.0.dp.toPx() },
                                refractionHeightPx = with(density) { 10.5.dp.toPx() },
                                refractionAmountPx = with(density) { 22.dp.toPx() },
                                depthEffect = true,
                                useVibrancy = true
                            )
                        },
                        depthShadow = {
                            LiquidDepthShadow(
                                radius = 16.dp,
                                offset = DpOffset(0.dp, 6.dp),
                                color = Color.Black.copy(alpha = if (isLightTheme) 0.10f else 0.40f)
                            )
                        },
                        layerBlock = {
                            val progress = dampedDragAnimation.pressProgress
                            val scaleXExpand = lerp(1f, 1f + 4.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                            val scaleYExpand = lerp(1f, 1.024f, progress)
                            scaleX = scaleXExpand
                            scaleY = scaleYExpand
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .height(62.dp)
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // Layer 2: Hidden Sampling Container splitting background blur veil (Sibling A) from
        // crisp blue active icons/labels (Sibling B) so heavy lens refraction never shreds icons.
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.12f, dampedDragAnimation.pressProgress)
            },
            LocalLiquidBottomTabHighlightedIndex provides { highlightedTabIndex }
        ) {
            Box(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .height(62.dp)
                    .fillMaxWidth()
            ) {
                // Sibling A: Static 2.0.dp optical glass veil fading smoothly from 1.0 -> 0.42 on hold
                // so the droplet refracts surrounding content cleanly without harsh text clashing.
                Box(
                    Modifier
                        .fillMaxSize()
                        .liquidGlassLayer(blurVeilBackdrop)
                        .graphicsLayer {
                            alpha = (1f - dampedDragAnimation.pressProgress * 0.58f).coerceIn(0f, 1f)
                        }
                        .drawLiquidGlass(
                            backdrop = backdrop,
                            shape = { LiquidCapsule() },
                            specular = null,
                            depthShadow = null,
                            effects = {
                                applyLiquidGlassEffects(
                                    density = density,
                                    adaptiveLuminance = false,
                                    luminance = if (isLightTheme) 0.72f else 0.28f,
                                    blurRadiusPx = with(density) { 2.0.dp.toPx() },
                                    refractionHeightPx = 0f,
                                    refractionAmountPx = 0f,
                                    useVibrancy = true
                                )
                            },
                            onDrawSurface = { drawRect(containerColor) }
                        )
                )

                // Sibling B: Pure transparent-background blue active icons & labels
                Row(
                    Modifier
                        .fillMaxSize()
                        .liquidGlassLayer(blueIconsBackdrop)
                        .padding(4.dp)
                        .then(
                            if (tintDropletContent) {
                                Modifier.drawWithContent {
                                    val paint = Paint().apply {
                                        colorFilter = ColorFilter.tint(effectiveDropletTint)
                                    }
                                    drawContext.canvas.saveLayer(
                                        Rect(0f, 0f, size.width, size.height),
                                        paint
                                    )
                                    drawContent()
                                    drawContext.canvas.restore()
                                }
                            } else {
                                Modifier
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }

        val dropletPositionModifier = Modifier
            .padding(horizontal = 4.dp)
            .graphicsLayer {
                clip = false
                translationX =
                    if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                    else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
            }
        val dropletLayerBlock: GraphicsLayerScope.() -> Unit = {
            val speed = abs(dampedDragAnimation.velocity) / 10f
            scaleX = dampedDragAnimation.scaleX * (1f + (speed * 0.70f).fastCoerceIn(0f, 0.24f))
            scaleY = dampedDragAnimation.scaleY * (1f - (speed * 0.24f).fastCoerceIn(0f, 0.12f))
        }

        // Layer 3a: Crystal Lens Glass Body — refracts world behind the bar + chromatic rim on hold
        Box(
            dropletPositionModifier
                .drawLiquidGlass(
                    backdrop = dropletGlassBackdrop,
                    shape = { LiquidCapsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        liquidLens(
                            refractionHeight = with(density) { lerp(1f, 8.0f, progress).coerceAtLeast(1f).dp.toPx() },
                            refractionAmount = with(density) { lerp(0f, 15.0f, progress).dp.toPx() },
                            depthEffect = true,
                            chromaticAberration = progress * 0.68f
                        )
                    },
                    specular = {
                        val progress = dampedDragAnimation.pressProgress
                        LiquidSpecular.Default.copy(
                            width = lerp(0.35f, 1.0f, progress).dp,
                            blurRadius = lerp(0.35f, 0.25f, progress).dp,
                            alpha = lerp(if (isLightTheme) 0.08f else 0.05f, 0.90f, progress)
                        )
                    },
                    depthShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        LiquidDepthShadow(
                            radius = lerp(3f, 16f, progress).dp,
                            offset = DpOffset(0.dp, lerp(1f, 5f, progress).dp),
                            color = Color.Black.copy(alpha = lerp(0.03f, if (isLightTheme) 0.16f else 0.36f, progress))
                        )
                    },
                    depthInset = {
                        val progress = dampedDragAnimation.pressProgress
                        LiquidDepthInset(
                            radius = (7f * progress).dp,
                            alpha = (if (isLightTheme) 0.16f else 0.40f) * progress
                        )
                    },
                    layerBlock = dropletLayerBlock,
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        val restFill = if (isLightTheme) {
                            Color(0xFF767680).copy(alpha = 0.12f)
                        } else {
                            Color.White.copy(alpha = 0.115f)
                        }
                        val holdTop = Color.White.copy(alpha = if (isLightTheme) 0.30f else 0.16f)
                        val holdMid = if (isLightTheme) {
                            Color(0xFFF6F6FA).copy(alpha = 0.22f)
                        } else {
                            Color(0xFF1A1B20).copy(alpha = 0.20f)
                        }

                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to lerpColor(restFill, holdTop, progress),
                                0.32f to lerpColor(restFill, holdMid, progress),
                                1.0f to lerpColor(restFill, holdMid, progress)
                            )
                        )
                    }
                )
                .height(54.dp)
                .fillMaxWidth(1f / tabsCount)
        )

        // Layer 3b: Crisp Foreground Blue Icon Window — subtle outer perimeter meniscus only,
        // keeping active & transitioning icons unshredded while neighbor letters gently hug the edge.
        Box(
            dropletPositionModifier
                .drawLiquidGlass(
                    backdrop = blueIconsBackdrop,
                    shape = { LiquidCapsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        liquidLens(
                            refractionHeight = with(density) { lerp(1f, 4.0f, progress).coerceAtLeast(1f).dp.toPx() },
                            refractionAmount = with(density) { lerp(0f, 4.5f, progress).dp.toPx() },
                            depthEffect = false,
                            chromaticAberration = progress * 0.18f
                        )
                    },
                    specular = null,
                    depthShadow = null,
                    depthInset = null,
                    layerBlock = dropletLayerBlock,
                    onDrawSurface = null
                )
                .height(54.dp)
                .fillMaxWidth(1f / tabsCount)
        )

        // Full-width hit target overlay
        Box(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .then(interactiveSpecular.gestureModifier)
                .then(barGestureModifier)
        )
    }
}
