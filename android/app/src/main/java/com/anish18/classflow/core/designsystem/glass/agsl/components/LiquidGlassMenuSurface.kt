package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.RectF
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassJelly
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassMorphTuning
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassMotion
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpring
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpringSpec
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassMenuConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassRenderer
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassTriggerConfig
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.min

private const val FieldStepDp = 4f
private const val DefaultRefreshRate = 60f
private const val MinimumRefreshRate = 30f
private const val MaxSkippedFrames = 2.5f
private val PlateSlideSpec = GlassSpringSpec(0.85f, 0.13f)
private val PlateFadeSpec = GlassSpringSpec(1f, 0.14f)

private val LocalLiquidMenuPortalManaged = compositionLocalOf { false }

@Composable
internal fun LiquidGlassMenuOverlaySurface(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onSessionSettled: () -> Unit,
    anchorBounds: Rect,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier,
    width: Dp?,
    cornerRadius: Dp,
    openOutsideAnchor: Boolean,
    outsideAnchorGap: Dp,
    popoverMode: Boolean,
    anchorCornerRadius: Dp?,
    anchorSurfaceColor: Color,
    anchorBorderColor: Color,
    anchorContent: (@Composable (morph: Float) -> Unit)?,
    onOriginVisibilityChanged: ((hidden: Boolean) -> Unit)?,
    surfaceColor: Color,
    scrimColor: Color,
    menuConfig: GlassMenuConfig,
    triggerConfig: GlassTriggerConfig,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val composeDensity = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isDark = ThemeState.isDark
    val supportsGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    backdrop.readSamplingState()

    val effectiveConfig = remember(menuConfig, surfaceColor) {
        if (surfaceColor.isSpecified) {
            menuConfig.copy(
                tintColor = android.graphics.Color.valueOf(surfaceColor.red, surfaceColor.green, surfaceColor.blue, 1f),
                tintOpacity = surfaceColor.alpha.coerceIn(0f, 1f),
            )
        } else {
            menuConfig
        }
    }

    val motion = remember { GlassMotion() }
    val jelly = remember { GlassJelly() }
    val plateTop = remember { GlassSpring(0.25f, 8f) }
    val plateHeight = remember { GlassSpring(0.25f, 8f) }
    val plateAlpha = remember { GlassSpring(0.004f, 0.05f) }
    val scrubRegistry = remember { LiquidMenuScrubRegistry() }

    val renderer = remember(composeDensity.density, supportsGlass) {
        if (supportsGlass) GlassRenderer(composeDensity.density, composeDensity.density * FieldStepDp) else null
    }
    val nodes = remember(supportsGlass) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RenderNodesHolder()
        } else {
            null
        }
    }
    DisposableEffect(renderer, nodes) {
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                renderer?.release()
                nodes?.release()
            }
        }
    }

    val rowsLayer = rememberGraphicsLayer()
    val triggerLayer = rememberGraphicsLayer()
    val backdropDrawScope = remember { CanvasDrawScope() }
    val rowsDrawScope = remember { CanvasDrawScope() }
    val triggerDrawScope = remember { CanvasDrawScope() }

    val recordFlags = remember { DrawRecordFlags() }
    var contentWidthPx by remember { mutableIntStateOf(0) }
    var contentHeightPx by remember { mutableIntStateOf(0) }
    var latchedWidthPx by remember { mutableFloatStateOf(0f) }
    var latchedHeightPx by remember { mutableFloatStateOf(0f) }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var hostOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var animating by remember { mutableStateOf(true) }

    var activeRow by remember { mutableStateOf<MenuRowEntry?>(null) }
    var plateVisible by remember { mutableStateOf(false) }
    var scrollPx by remember { mutableFloatStateOf(0f) }
    val syncState = remember { MotionSyncState() }
    var lastDrawnScroll by remember { mutableFloatStateOf(-1f) }

    SideEffect {
        if (expanded && contentHeightPx > 0) {
            latchedHeightPx = contentHeightPx.toFloat()
        }
        if (expanded && contentWidthPx > 0) {
            latchedWidthPx = contentWidthPx.toFloat()
        }
    }

    val systemBars = WindowInsets.systemBars
    val topInsetPx = systemBars.getTop(composeDensity).toFloat()
    val bottomInsetPx = systemBars.getBottom(composeDensity).toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    hostCoords = coords
                    hostOriginInWindow = coords.positionInWindow()
                }
            },
    ) {
        val screenW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val screenH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val placement = rememberLiquidMenuPlacement(
            screenW = screenW,
            screenH = screenH,
            composeDensity = composeDensity,
            layoutDirection = layoutDirection,
            topInsetPx = topInsetPx,
            bottomInsetPx = bottomInsetPx,
            anchorBounds = anchorBounds,
            hostOriginInWindow = hostOriginInWindow,
            width = width,
            cornerRadius = cornerRadius,
            openOutsideAnchor = openOutsideAnchor,
            outsideAnchorGap = outsideAnchorGap,
            expanded = expanded,
            contentHeightPx = contentHeightPx,
            latchedHeightPx = latchedHeightPx,
        )
        val localSource = placement.localSource
        val resolvedMenuWidthPx = placement.resolvedMenuWidthPx
        val fullContentH = placement.fullContentH
        val maxScroll = placement.maxScroll
        val targetRect = placement.targetRect
        val cornerPx = placement.cornerPx

        val clampedScroll = scrollPx.coerceIn(0f, maxScroll)
        SideEffect {
            if (clampedScroll != scrollPx) {
                scrollPx = clampedScroll
            }
        }

        val hasContent = contentHeightPx > 0 && contentWidthPx > 0
        SideEffect {
            if (hasContent) {
                if (!motion.initialized) {
                    motion.initialize(
                        sourceRect = localSource,
                        target = targetRect,
                        targetRadius = cornerPx,
                        pixelDensity = composeDensity.density,
                        throughRect = localSource,
                        fromPress = triggerConfig.morphOrigin == "press",
                        morphTuning = GlassMorphTuning(triggerConfig.shrink, triggerConfig.absorb),
                        popoverPivot = popoverMode,
                    )
                    syncState.lastTargetRect = RectF(targetRect)
                    syncState.lastSourceRect = RectF(localSource)
                    plateAlpha.reset(0f)
                    plateTop.reset(0f)
                    plateHeight.reset(0f)
                } else {
                    if (syncState.lastTargetRect != targetRect) {
                        syncState.lastTargetRect = RectF(targetRect)
                        motion.updateTarget(targetRect, cornerPx)
                        animating = true
                    }
                    if (syncState.lastSourceRect != localSource) {
                        syncState.lastSourceRect = RectF(localSource)
                        if (!expanded) {
                            motion.updateSource(localSource, localSource)
                            animating = true
                        }
                    }
                }
                if (syncState.prevExpanded != expanded) {
                    syncState.prevExpanded = expanded
                    if (expanded) {
                        animating = true
                        motion.retarget(true)
                    } else {
                        animating = true
                        plateVisible = false
                        plateAlpha.target(0f, PlateFadeSpec)
                        jelly.release()
                        syncState.lastSourceRect = RectF(localSource)
                        motion.updateSource(localSource, localSource)
                        motion.retarget(false)
                    }
                }
            }
        }

        // Hide original card pill while the single morphing surface is active
        val latestVisibilityCallback by rememberUpdatedState(onOriginVisibilityChanged)
        val shouldHideOrigin = anchorContent != null && hasContent && (expanded || motion.initialized)
        LaunchedEffect(shouldHideOrigin) {
            latestVisibilityCallback?.invoke(shouldHideOrigin)
        }
        DisposableEffect(Unit) {
            onDispose { latestVisibilityCallback?.invoke(false) }
        }

        // Frame-locked physics advance loop
        val latestSettledCallback by rememberUpdatedState(onSessionSettled)
        LaunchedEffect(hasContent, expanded) {
            if (!hasContent) return@LaunchedEffect
            var lastNanos = 0L
            var startupFrames = 4
            // Read animator scale once per session to avoid per-frame Binder IPC at 120/144Hz.
            val animScale = runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            while (true) {
                val finished = withFrameNanos { frameNanos ->
                    val refreshRate = (view.display?.refreshRate ?: DefaultRefreshRate).coerceAtLeast(MinimumRefreshRate)
                    val interval = 1f / refreshRate
                    val elapsed = if (lastNanos == 0L) interval / 2f else (frameNanos - lastNanos) / 1_000_000_000f
                    val limit = interval * (if (startupFrames > 0) 1f else MaxSkippedFrames)
                    startupFrames = (startupFrames - 1).coerceAtLeast(0)
                    val seconds = if (animScale == 0f) 10f else min(elapsed, limit) / animScale
                    lastNanos = frameNanos

                    val speed = effectiveConfig.speed
                    val motionDone = if (animating) motion.advanceBy(seconds * speed) else true
                    if (motionDone) animating = false
                    plateTop.advance(seconds)
                    plateHeight.advance(seconds)
                    plateAlpha.advance(seconds)
                    jelly.advance(seconds * speed)

                    val isFinished = !expanded && motionDone && plateAlpha.isSettled && plateTop.isSettled && plateHeight.isSettled && jelly.isSettled
                    if (!isFinished) {
                        frameTick++
                    }
                    isFinished
                }
                if (finished) {
                    latestSettledCallback()
                    break
                }
            }
        }

        val hapticTick: () -> Unit = {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(constant)
        }

        val highlightRow: (MenuRowEntry?, Boolean) -> Unit = { row, immediate ->
            if (row !== activeRow) {
                val hadRow = activeRow != null
                activeRow = row
                if (row == null) {
                    plateVisible = false
                    plateAlpha.target(0f, PlateFadeSpec)
                } else {
                    if (!plateVisible && !hadRow) {
                        plateTop.reset(row.rect.top)
                        plateHeight.reset(row.rect.height())
                    } else {
                        plateTop.target(row.rect.top, PlateSlideSpec)
                        plateHeight.target(row.rect.height(), PlateSlideSpec)
                        hapticTick()
                    }
                    plateVisible = true
                    if (immediate) plateAlpha.reset(1f) else plateAlpha.target(1f, PlateFadeSpec)
                }
            }
        }

        // Hidden-on-screen Compose measure & record hosts (drawn inside RenderNode portal only!)
        if (anchorContent != null && localSource.width() > 0f && localSource.height() > 0f) {
            val currentMorph = if (motion.initialized) motion.frame.contentProgress else 0f
            Box(
                modifier = Modifier
                    .size(
                        width = with(composeDensity) { localSource.width().toDp() },
                        height = with(composeDensity) { localSource.height().toDp() },
                    )
                    .drawWithContent {
                        val intW = size.width.toInt()
                        val intH = size.height.toInt()
                        if (intW >= 1 && intH >= 1) {
                            val strokePx = with(composeDensity) { 0.75.dp.toPx() }
                            val anchorRadiusPx = anchorCornerRadius?.let {
                                min(with(composeDensity) { it.toPx() }, size.height / 2f)
                            } ?: (size.height / 2f)
                            triggerLayer.record(IntSize(intW, intH)) {
                                // Explicitly restore Density inside DrawScope.record to prevent Compose 1.7
                                // LayoutNodeDrawScope -> CanvasDrawScope.getDensity() StackOverflow recursion.
                                val prevDensity = drawContext.density
                                drawContext.density = composeDensity
                                try {
                                    if (anchorSurfaceColor.isSpecified) {
                                        drawRoundRect(
                                            color = anchorSurfaceColor,
                                            cornerRadius = CornerRadius(anchorRadiusPx, anchorRadiusPx),
                                        )
                                    }
                                    if (anchorBorderColor.isSpecified) {
                                        val halfStroke = strokePx / 2f
                                        val borderRadius = (anchorRadiusPx - halfStroke).coerceAtLeast(0f)
                                        drawRoundRect(
                                            color = anchorBorderColor,
                                            topLeft = Offset(halfStroke, halfStroke),
                                            size = Size(
                                                (size.width - strokePx).coerceAtLeast(0f),
                                                (size.height - strokePx).coerceAtLeast(0f),
                                            ),
                                            cornerRadius = CornerRadius(borderRadius, borderRadius),
                                            style = Stroke(width = strokePx),
                                        )
                                    }
                                    this@drawWithContent.drawContent()
                                } finally {
                                    drawContext.density = prevDensity
                                }
                            }
                            recordFlags.triggerRecorded = true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                anchorContent(currentMorph)
            }
        }

        CompositionLocalProvider(
            LocalLiquidMenuPortalManaged provides true,
            LocalLiquidMenuScrubRegistry provides scrubRegistry,
        ) {
            Column(
                modifier = Modifier
                    .requiredWidth(with(composeDensity) { resolvedMenuWidthPx.toDp() })
                    .wrapContentHeight(unbounded = true, align = Alignment.Top)
                    .onGloballyPositioned { coords ->
                        scrubRegistry.columnCoords = coords
                    }
                    .onSizeChanged { size ->
                        if (size.width != contentWidthPx || size.height != contentHeightPx) {
                            contentWidthPx = size.width
                            contentHeightPx = size.height
                            recordFlags.rowsDirty = true
                        }
                    }
                    .drawWithContent {
                        val intW = size.width.toInt()
                        val intH = size.height.toInt()
                        if (intW >= 1 && intH >= 1) {
                            rowsLayer.record(IntSize(intW, intH)) {
                                val prevDensity = drawContext.density
                                drawContext.density = composeDensity
                                try {
                                    this@drawWithContent.drawContent()
                                } finally {
                                    drawContext.density = prevDensity
                                }
                            }
                            recordFlags.rowsRecorded = true
                            recordFlags.rowsDirty = true
                        }
                    }
                    .padding(vertical = 10.dp),
                content = content,
            )
        }

        // Interactive touch & scrub overlay + optional dim scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    scrimColor.copy(
                        alpha = scrimColor.alpha * (if (motion.initialized) motion.frame.contentProgress else 0f),
                    ),
                )
                .liquidMenuScrubInput(
                    expanded = expanded,
                    targetRect = targetRect,
                    maxScroll = maxScroll,
                    fullContentH = fullContentH,
                    composeDensity = composeDensity,
                    jelly = jelly,
                    scrubRegistry = scrubRegistry,
                    getScrollPx = { scrollPx },
                    onScrollChanged = { updated ->
                        scrollPx = updated
                        recordFlags.rowsDirty = true
                    },
                    getActiveRow = { activeRow },
                    onHighlightRow = highlightRow,
                    onDismiss = onDismissRequest,
                ),
        )

        // Portal & Liquid Glass GPU Render Canvas
        val renderBuffers = remember { MenuRenderBuffers() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subscribe solely to frameTick so 60-120Hz draws bypass full recomposition
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val currentHostCoords = hostCoords ?: return@Canvas
            if (!hasContent || !motion.initialized || !recordFlags.rowsRecorded) return@Canvas

            drawLiquidGlassMenuFrame(
                buffers = renderBuffers,
                currentHostCoords = currentHostCoords,
                placement = placement,
                motion = motion,
                jelly = jelly,
                plateTop = plateTop,
                plateHeight = plateHeight,
                plateAlpha = plateAlpha,
                popoverMode = popoverMode,
                animating = animating,
                isDark = isDark,
                composeDensity = composeDensity,
                layoutDirection = layoutDirection,
                backdrop = backdrop,
                effectiveConfig = effectiveConfig,
                triggerConfig = triggerConfig,
                hasAnchorContent = anchorContent != null,
                recordFlags = recordFlags,
                scrollPx = scrollPx,
                lastDrawnScroll = lastDrawnScroll,
                onRowsDrawn = { drawnScroll ->
                    recordFlags.rowsDirty = false
                    lastDrawnScroll = drawnScroll
                },
                rowsLayer = rowsLayer,
                triggerLayer = triggerLayer,
                backdropDrawScope = backdropDrawScope,
                rowsDrawScope = rowsDrawScope,
                triggerDrawScope = triggerDrawScope,
                renderer = renderer,
                nodes = nodes,
            )
        }
    }
}
