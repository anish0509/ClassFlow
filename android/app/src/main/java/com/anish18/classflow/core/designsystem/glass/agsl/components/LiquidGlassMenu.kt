package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.RectF
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.Shader as AndroidShader
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassJelly
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassMorphTuning
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassMotion
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpring
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpringSpec
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassMenuConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassRenderer
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassSurfaceState
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassTriggerConfig
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val MenuMinWidth = 220.dp
private val MenuMaxWidth = 280.dp
private val MenuOutsideAnchorGap = 6.dp
private val MenuScreenMargin = 16.dp
private val MenuItemMinHeight = 48.dp
private val MenuItemHorizontalPadding = 16.dp
private val DefaultMenuCornerRadius = 34.dp
private val DefaultMenuItemTextStyle = TextStyle(fontSize = 16.sp)

private const val CaptureMarginDp = 48f
private const val FieldStepDp = 4f
private const val NeckSigmaDp = 20f
private const val FieldCellsPerSigma = 4f
private const val FieldCells = 64f
private const val MinimumRowsScale = 0.25f
private const val PlateInsetDp = 8f
private const val ScrubSlackDp = 24f
private const val ScrollSlopDp = 10f
private const val MenuLightRadiusDp = 80f
private const val MenuLift = 0.018f
private const val MenuPool = 0.03f
private const val MenuRimLift = 0.12f
private const val TriggerLightRadiusDp = 38f
private const val TriggerLightLift = 0.055f
private const val TriggerLightPool = 0.07f
private const val TriggerLightRimLift = 0.3f
private const val DefaultRefreshRate = 60f
private const val MinimumRefreshRate = 30f
private const val MaxSkippedFrames = 2.5f
private val PlateSlideSpec = GlassSpringSpec(0.85f, 0.13f)
private val PlateFadeSpec = GlassSpringSpec(1f, 0.14f)

private val LocalLiquidMenuPortalManaged = compositionLocalOf { false }

private class MenuRowEntry(
    val key: Any,
    val rect: RectF = RectF(),
    var selectable: Boolean = true,
    var onClick: () -> Unit = {},
)

@Stable
private class LiquidMenuScrubRegistry {
    private val map = linkedMapOf<Any, MenuRowEntry>()

    var columnCoords: LayoutCoordinates? = null

    fun register(key: Any, rect: RectF, selectable: Boolean, onClick: () -> Unit) {
        val existing = map[key]
        if (existing != null) {
            existing.rect.set(rect)
            existing.selectable = selectable
            existing.onClick = onClick
        } else {
            map[key] = MenuRowEntry(key, RectF(rect), selectable, onClick)
        }
    }

    fun unregister(key: Any) {
        map.remove(key)
    }

    fun rowAt(x: Float, y: Float, contentWidth: Float): MenuRowEntry? {
        if (x < 0f || x > contentWidth) return null
        return map.values.firstOrNull { it.selectable && y >= it.rect.top && y < it.rect.bottom }
    }

    fun nearestRow(x: Float, y: Float, contentWidth: Float, contentHeight: Float, slack: Float): MenuRowEntry? {
        if (x < -slack || x > contentWidth + slack || y < -slack || y > contentHeight + slack) return null
        var best: MenuRowEntry? = null
        var distance = Float.MAX_VALUE
        for (row in map.values) {
            if (!row.selectable) continue
            val gap = when {
                y < row.rect.top -> row.rect.top - y
                y > row.rect.bottom -> y - row.rect.bottom
                else -> 0f
            }
            if (gap < distance) {
                distance = gap
                best = row
            }
        }
        return best
    }
}

private val LocalLiquidMenuScrubRegistry = compositionLocalOf<LiquidMenuScrubRegistry?> { null }

/**
 * Legacy stagger modifier retained for call-site compatibility. When hosted inside the
 * optical [GlassMotion] portal, row dissolve/blur/zoom is driven as a unified optical lens.
 */
fun Modifier.liquidMenuItemReveal(@Suppress("UNUSED_PARAMETER") index: Int): Modifier = this

/**
 * In-window overlay host controller so [LiquidGlassMenu] renders inside the main Activity
 * window and samples live [LiquidGlassBackdrop] layers instead of failing to blur behind
 * a separate Dialog window.
 */
@Stable
class LiquidMenuHostState(internal val ownerView: View) {
    internal val entries = mutableStateMapOf<Any, @Composable () -> Unit>()

    internal fun set(key: Any, content: @Composable () -> Unit) {
        entries[key] = content
    }

    internal fun remove(key: Any) {
        entries.remove(key)
    }
}

val LocalLiquidMenuHost = staticCompositionLocalOf<LiquidMenuHostState?> { null }

@Composable
fun LiquidMenuOverlayHost(
    state: LiquidMenuHostState,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        state.entries.entries.toList().forEach { (slotKey, slotContent) ->
            key(slotKey) {
                slotContent()
            }
        }
    }
}

/**
 * Reports this element's bounds in window coordinates, for use as [LiquidGlassMenu]'s
 * `anchorBounds`.
 */
fun Modifier.liquidMenuAnchor(onBoundsChanged: (Rect) -> Unit): Modifier =
    this.onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            onBoundsChanged(coordinates.boundsInWindow())
        }
    }

/**
 * Apple iOS 26 Liquid Glass popup menu powered by a dual-lobe Gaussian SDF morph engine,
 * chromatic AGSL refraction & portal warp (`API 33+`), finger-tracking spotlight, and
 * scrub-drag row highlighting.
 */
@Composable
fun LiquidGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    cornerRadius: Dp = DefaultMenuCornerRadius,
    openOutsideAnchor: Boolean = false,
    outsideAnchorGap: Dp = MenuOutsideAnchorGap,
    popoverMode: Boolean = false,
    anchorCornerRadius: Dp? = null,
    anchorSurfaceColor: Color = Color.Unspecified,
    anchorBorderColor: Color = Color.Unspecified,
    anchorContent: (@Composable (morph: Float) -> Unit)? = null,
    onOriginVisibilityChanged: ((hidden: Boolean) -> Unit)? = null,
    onCollapseFinished: (() -> Unit)? = null,
    hapticOnOpen: Boolean = true,
    surfaceColor: Color = Color.Unspecified,
    scrimColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") effects: (LiquidGlassEffectProvider.() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") specular: (() -> LiquidSpecular?)? = { LiquidSpecular.Default },
    menuConfig: GlassMenuConfig = GlassMenuConfig(),
    triggerConfig: GlassTriggerConfig = GlassTriggerConfig(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val menuHost = LocalLiquidMenuHost.current
    val currentView = LocalView.current
    val activeMenuHost = menuHost?.takeIf { it.ownerView === currentView }
    val menuKey = remember { Any() }

    var sessionAlive by remember { mutableStateOf(expanded && anchorBounds != Rect.Zero) }
    LaunchedEffect(expanded, anchorBounds) {
        if (expanded && anchorBounds != Rect.Zero) {
            if (!sessionAlive) {
                sessionAlive = true
                if (hapticOnOpen) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            } else if (hapticOnOpen) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val latestExpanded by rememberUpdatedState(expanded)
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val latestAnchor by rememberUpdatedState(anchorBounds)
    val latestBackdrop by rememberUpdatedState(backdrop)
    val latestModifier by rememberUpdatedState(modifier)
    val latestWidth by rememberUpdatedState(width)
    val latestCornerRadius by rememberUpdatedState(cornerRadius)
    val latestOpenOutsideAnchor by rememberUpdatedState(openOutsideAnchor)
    val latestOutsideAnchorGap by rememberUpdatedState(outsideAnchorGap)
    val latestPopoverMode by rememberUpdatedState(popoverMode)
    val latestAnchorCornerRadius by rememberUpdatedState(anchorCornerRadius)
    val latestAnchorSurfaceColor by rememberUpdatedState(anchorSurfaceColor)
    val latestAnchorBorderColor by rememberUpdatedState(anchorBorderColor)
    val latestAnchorContent by rememberUpdatedState(anchorContent)
    val latestOnOriginVisibilityChanged by rememberUpdatedState(onOriginVisibilityChanged)
    val latestOnCollapseFinished by rememberUpdatedState(onCollapseFinished)
    val latestSurfaceColor by rememberUpdatedState(surfaceColor)
    val latestScrimColor by rememberUpdatedState(scrimColor)
    val latestMenuConfig by rememberUpdatedState(menuConfig)
    val latestTriggerConfig by rememberUpdatedState(triggerConfig)
    val latestContent by rememberUpdatedState(content)

    val finishCallback: () -> Unit = {
        activeMenuHost?.remove(menuKey)
        sessionAlive = false
        latestOnOriginVisibilityChanged?.invoke(false)
        latestOnCollapseFinished?.invoke()
    }

    if (activeMenuHost != null) {
        BackHandler(enabled = expanded) {
            latestOnDismiss()
        }

        DisposableEffect(activeMenuHost, menuKey, sessionAlive, anchorBounds) {
            if (sessionAlive && anchorBounds != Rect.Zero) {
                activeMenuHost.set(menuKey) {
                    val hostBackdrop = LocalLiquidGlassBackdrop.current
                        ?.takeIf { it !is LiquidEmptySource }
                        ?: latestBackdrop
                    LiquidGlassMenuOverlaySurface(
                        expanded = latestExpanded,
                        onDismissRequest = latestOnDismiss,
                        onSessionSettled = finishCallback,
                        anchorBounds = latestAnchor,
                        backdrop = hostBackdrop,
                        modifier = latestModifier,
                        width = latestWidth,
                        cornerRadius = latestCornerRadius,
                        openOutsideAnchor = latestOpenOutsideAnchor,
                        outsideAnchorGap = latestOutsideAnchorGap,
                        popoverMode = latestPopoverMode,
                        anchorCornerRadius = latestAnchorCornerRadius,
                        anchorSurfaceColor = latestAnchorSurfaceColor,
                        anchorBorderColor = latestAnchorBorderColor,
                        anchorContent = latestAnchorContent,
                        onOriginVisibilityChanged = latestOnOriginVisibilityChanged,
                        surfaceColor = latestSurfaceColor,
                        scrimColor = latestScrimColor,
                        menuConfig = latestMenuConfig,
                        triggerConfig = latestTriggerConfig,
                        content = latestContent,
                    )
                }
            } else {
                activeMenuHost.remove(menuKey)
            }
            onDispose {
                if (!sessionAlive) {
                    activeMenuHost.remove(menuKey)
                }
            }
        }
        DisposableEffect(activeMenuHost, menuKey) {
            onDispose {
                latestOnOriginVisibilityChanged?.invoke(false)
                activeMenuHost.remove(menuKey)
            }
        }
        return
    }

    if (!sessionAlive || anchorBounds == Rect.Zero) return

    Dialog(
        onDismissRequest = latestOnDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            dialogWindow?.setDimAmount(0f)
            onDispose {}
        }
        LiquidGlassMenuOverlaySurface(
            expanded = latestExpanded,
            onDismissRequest = latestOnDismiss,
            onSessionSettled = finishCallback,
            anchorBounds = latestAnchor,
            backdrop = latestBackdrop,
            modifier = latestModifier,
            width = latestWidth,
            cornerRadius = latestCornerRadius,
            openOutsideAnchor = latestOpenOutsideAnchor,
            outsideAnchorGap = latestOutsideAnchorGap,
            popoverMode = latestPopoverMode,
            anchorCornerRadius = latestAnchorCornerRadius,
            anchorSurfaceColor = latestAnchorSurfaceColor,
            anchorBorderColor = latestAnchorBorderColor,
            anchorContent = latestAnchorContent,
            onOriginVisibilityChanged = latestOnOriginVisibilityChanged,
            surfaceColor = latestSurfaceColor,
            scrimColor = latestScrimColor,
            menuConfig = latestMenuConfig,
            triggerConfig = latestTriggerConfig,
            content = latestContent,
        )
    }
}

@Composable
private fun LiquidGlassMenuOverlaySurface(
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
        val marginPx = with(composeDensity) {
            (if (screenW / composeDensity.density < 360f) 10.dp else MenuScreenMargin).toPx()
        }
        val gapPx = with(composeDensity) { outsideAnchorGap.toPx() }
        val availW = (screenW - marginPx * 2f).coerceAtLeast(1f)
        val topLimit = topInsetPx + marginPx * 0.5f
        val bottomLimit = (screenH - bottomInsetPx - marginPx).coerceAtLeast(topLimit + 44f)
        val maxH = (bottomLimit - topLimit).coerceAtLeast(44f)

        val localSource = remember(anchorBounds, hostOriginInWindow) {
            RectF(
                anchorBounds.left - hostOriginInWindow.x,
                anchorBounds.top - hostOriginInWindow.y,
                anchorBounds.right - hostOriginInWindow.x,
                anchorBounds.bottom - hostOriginInWindow.y,
            )
        }

        val resolvedMenuWidthPx = with(composeDensity) {
            (width?.toPx() ?: localSource.width().coerceIn(MenuMinWidth.toPx(), MenuMaxWidth.toPx()))
                .coerceAtMost(availW)
        }

        val fullContentH = if (!expanded && latchedHeightPx > 0f) latchedHeightPx else contentHeightPx.toFloat()
        val menuH = min(fullContentH, maxH).coerceAtLeast(1f)
        val maxScroll = max(fullContentH - menuH, 0f)
        val clampedScroll = scrollPx.coerceIn(0f, maxScroll)
        SideEffect {
            if (clampedScroll != scrollPx) {
                scrollPx = clampedScroll
            }
        }

        val isLtr = layoutDirection == LayoutDirection.Ltr
        val opensFromRight = if (isLtr) {
            localSource.centerX() >= screenW * 0.35f || localSource.right >= screenW * 0.68f
        } else {
            localSource.centerX() >= screenW * 0.65f || localSource.left >= screenW * 0.32f
        }
        val targetLeft = (if (opensFromRight) localSource.right - resolvedMenuWidthPx else localSource.left)
            .coerceIn(marginPx, max(screenW - resolvedMenuWidthPx - marginPx, marginPx))

        val roomBelow = bottomLimit - localSource.top
        val roomAbove = localSource.bottom - topLimit
        val opensAbove = if (openOutsideAnchor) {
            (localSource.bottom + gapPx + menuH > bottomLimit) && (localSource.top - gapPx - menuH >= topLimit)
        } else {
            roomBelow < menuH && roomAbove > roomBelow
        }

        val targetTop = if (openOutsideAnchor) {
            val belowY = localSource.bottom + gapPx
            val aboveY = localSource.top - gapPx - menuH
            when {
                !opensAbove -> belowY.coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
                else -> aboveY.coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
            }
        } else {
            (if (opensAbove) localSource.bottom - menuH else localSource.top)
                .coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
        }

        val targetRect = RectF(
            targetLeft,
            targetTop,
            targetLeft + resolvedMenuWidthPx,
            targetTop + menuH,
        )
        val cornerPx = min(with(composeDensity) { cornerRadius.toPx() }, menuH * 0.27f)
        val captureBounds = remember(localSource.left, localSource.top, localSource.right, localSource.bottom, targetRect.left, targetRect.top, targetRect.right, targetRect.bottom) {
            RectF(localSource).apply {
                union(targetRect)
                inset(-CaptureMarginDp * composeDensity.density, -CaptureMarginDp * composeDensity.density)
            }
        }
        val lockedFieldStep = remember(captureBounds.width(), captureBounds.height(), composeDensity.density) {
            max(
                NeckSigmaDp * composeDensity.density / FieldCellsPerSigma,
                max(captureBounds.width(), captureBounds.height()) / FieldCells,
            )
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
            while (true) {
                val finished = withFrameNanos { frameNanos ->
                    val animScale = runCatching {
                        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                    }.getOrDefault(1f)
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
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(anchorRadiusPx, anchorRadiusPx),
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
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(borderRadius, borderRadius),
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
        val dismissLambda by rememberUpdatedState(onDismissRequest)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    scrimColor.copy(
                        alpha = scrimColor.alpha * (if (motion.initialized) motion.frame.contentProgress else 0f),
                    ),
                )
                .pointerInput(expanded, targetRect.left, targetRect.top, targetRect.right, targetRect.bottom, maxScroll) {
                    if (!expanded) return@pointerInput
                    awaitPointerEventScope {
                        var touchInside = false
                        var dismissOnUp = false
                        var startY = 0f
                        var startScroll = 0f
                        var scrolling = false
                        val slopPx = with(composeDensity) { ScrollSlopDp.dp.toPx() }
                        val slackPx = with(composeDensity) { ScrubSlackDp.dp.toPx() }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val x = change.position.x
                            val y = change.position.y

                            when (event.type) {
                                PointerEventType.Press -> {
                                    touchInside = targetRect.contains(x, y)
                                    dismissOnUp = !touchInside
                                    startY = y
                                    startScroll = scrollPx
                                    scrolling = false
                                    if (touchInside) {
                                        jelly.down(x, y)
                                        val hit = scrubRegistry.nearestRow(
                                            x - targetRect.left,
                                            y - targetRect.top + scrollPx,
                                            targetRect.width(),
                                            fullContentH,
                                            slackPx,
                                        )
                                        highlightRow(hit, true)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                PointerEventType.Move -> {
                                    if (!touchInside) {
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }
                                    val dy = y - startY
                                    if (maxScroll > 0f && (scrolling || abs(dy) > slopPx)) {
                                        if (!scrolling) {
                                            highlightRow(null, false)
                                            jelly.releaseDrag()
                                        }
                                        scrolling = true
                                        scrollPx = (startScroll - dy).coerceIn(0f, maxScroll)
                                        recordFlags.rowsDirty = true
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }
                                    jelly.move(x, y)
                                    val hit = scrubRegistry.nearestRow(
                                        x - targetRect.left,
                                        y - targetRect.top + scrollPx,
                                        targetRect.width(),
                                        fullContentH,
                                        slackPx,
                                    )
                                    highlightRow(hit, false)
                                    event.changes.forEach { it.consume() }
                                }
                                PointerEventType.Release -> {
                                    jelly.release()
                                    val directRow = scrubRegistry.rowAt(
                                        x - targetRect.left,
                                        y - targetRect.top + scrollPx,
                                        targetRect.width(),
                                    )
                                    val chosen = directRow ?: activeRow
                                    when {
                                        dismissOnUp -> dismissLambda()
                                        chosen != null && !scrolling -> {
                                            chosen.onClick()
                                        }
                                        else -> highlightRow(null, false)
                                    }
                                    touchInside = false
                                    dismissOnUp = false
                                    scrolling = false
                                    event.changes.forEach { it.consume() }
                                }
                                else -> {
                                    if (event.type == PointerEventType.Exit || !change.pressed) {
                                        jelly.release()
                                        highlightRow(null, false)
                                    }
                                }
                            }
                        }
                    }
                },
        )

        // Portal & Liquid Glass GPU Render Canvas
        val surfaceState = remember { GlassSurfaceState() }
        val shownBounds = remember { RectF() }
        val windowLimits = remember { android.graphics.Rect() }
        val plateRect = remember { RectF() }
        val orbClipPath = remember { android.graphics.Path() }
        val fallbackPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subscribe solely to frameTick so 60-120Hz draws bypass full recomposition
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val currentHostCoords = hostCoords ?: return@Canvas
            if (!hasContent || !motion.initialized || !recordFlags.rowsRecorded) return@Canvas

            val frame = motion.frame
            shownBounds.set(frame.bounds)
            val awayX = if (opensFromRight) -1f else 1f
            val awayY = if (opensAbove) -1f else 1f
            if (!popoverMode || frame.rowsOpacity > 0.45f) {
                jelly.deformMenu(shownBounds, awayX, awayY, composeDensity.density, effectiveConfig.jelly)
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val w = size.width.toInt().coerceAtLeast(1)
            val h = size.height.toInt().coerceAtLeast(1)
            windowLimits.set(0, 0, w, h)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                nativeCanvas.isHardwareAccelerated &&
                renderer != null &&
                nodes != null
            ) {
                val bNode = nodes.backdropNode
                bNode.setPosition(0, 0, w, h)
                val bRec = bNode.beginRecording(w, h)
                bRec.drawColor(if (isDark) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                backdropDrawScope.draw(
                    density = composeDensity,
                    layoutDirection = layoutDirection,
                    canvas = androidx.compose.ui.graphics.Canvas(bRec),
                    size = Size(w.toFloat(), h.toFloat()),
                ) {
                    with(backdrop) { drawLiquidGlass(composeDensity, currentHostCoords, null) }
                }
                bNode.endRecording()

                val hasTrigger = anchorContent != null && recordFlags.triggerRecorded
                surfaceState.incoming.set(shownBounds)
                surfaceState.captureBounds.set(captureBounds)
                surfaceState.lockedFieldStep = lockedFieldStep
                surfaceState.radiusX = frame.radiusX
                surfaceState.radiusY = frame.radiusY
                surfaceState.hasSource = hasTrigger || frame.smoothing > 0.01f
                surfaceState.source.set(frame.sourceLobe)
                if (!popoverMode) {
                    val swell = jelly.swell(localSource.height(), composeDensity.density, triggerConfig.jelly) - 1f
                    surfaceState.source.inset(-surfaceState.source.width() * swell / 2f, -surfaceState.source.height() * swell / 2f)
                }
                surfaceState.sourceRadius = min(surfaceState.source.width(), surfaceState.source.height()) / 2f
                surfaceState.smoothing = frame.smoothing
                surfaceState.lensHeight = frame.lensHeight
                surfaceState.lensAmount = frame.lensAmount
                val progress = frame.contentProgress
                val glassFadeT = (progress / 0.18f).coerceIn(0f, 1f)
                val glassFade = glassFadeT * glassFadeT * (3f - 2f * glassFadeT)
                surfaceState.materialProgress = progress
                surfaceState.surfaceOpacity = if (popoverMode) frame.surfaceOpacity else if (hasTrigger) glassFade else progress
                surfaceState.dark = isDark
                surfaceState.config = effectiveConfig
                surfaceState.trigger = triggerConfig

                val glow = jelly.glowValue * effectiveConfig.shine * progress
                if (glow > 0.001f) {
                    surfaceState.pressX = jelly.lightPositionX
                    surfaceState.pressY = jelly.lightPositionY
                    surfaceState.pressRadius = MenuLightRadiusDp * composeDensity.density
                    surfaceState.poolGain = MenuPool * glow
                    surfaceState.pressLift = MenuLift * glow
                    surfaceState.rimLift = MenuRimLift * glow
                } else {
                    val tGlow = if (popoverMode) (1f - frame.rowsOpacity) * 0.55f * triggerConfig.shine else (1f - progress) * glassFade * triggerConfig.shine
                    surfaceState.pressX = if (popoverMode) shownBounds.centerX() else localSource.centerX()
                    surfaceState.pressY = if (popoverMode) shownBounds.centerY() else localSource.centerY()
                    surfaceState.pressRadius = TriggerLightRadiusDp * composeDensity.density
                    surfaceState.poolGain = TriggerLightPool * tGlow
                    surfaceState.pressLift = TriggerLightLift * tGlow
                    surfaceState.rimLift = TriggerLightRimLift * tGlow
                }

                val clipBehindOrb = popoverMode && (RectF.intersects(shownBounds, localSource) || frame.smoothing > 0.01f)
                if (clipBehindOrb) {
                    orbClipPath.reset()
                    orbClipPath.addOval(localSource, android.graphics.Path.Direction.CW)
                    nativeCanvas.save()
                    nativeCanvas.clipOutPath(orbClipPath)
                }

                renderer.warmPipelines(nativeCanvas)
                renderer.prepare(surfaceState)
                renderer.drawGlass(nativeCanvas, bNode, surfaceState, windowLimits)

                val targetWInt = targetRect.width().toInt().coerceAtLeast(1)
                val targetHInt = targetRect.height().toInt().coerceAtLeast(1)
                val rNode = nodes.rowsNode
                if (recordFlags.rowsDirty || lastDrawnScroll != scrollPx || !rNode.hasDisplayList()) {
                    recordFlags.rowsDirty = false
                    lastDrawnScroll = scrollPx
                    rNode.setPosition(0, 0, targetWInt, targetHInt)
                    val rRec = rNode.beginRecording(targetWInt, targetHInt)
                    rowsDrawScope.draw(
                        density = composeDensity,
                        layoutDirection = layoutDirection,
                        canvas = androidx.compose.ui.graphics.Canvas(rRec),
                        size = Size(targetWInt.toFloat(), targetHInt.toFloat()),
                    ) {
                        translate(top = -scrollPx) {
                            drawLayer(rowsLayer)
                        }
                    }
                    rNode.endRecording()
                }

                val zoom = frame.contentZoom
                rNode.setPivotX(0f)
                rNode.setPivotY(0f)
                rNode.setScaleX(shownBounds.width() / targetRect.width() * zoom)
                rNode.setScaleY(shownBounds.height() / targetRect.height() * zoom)
                rNode.setTranslationX(shownBounds.left + shownBounds.width() * 0.5f * (1f - zoom))
                rNode.setTranslationY(shownBounds.top + shownBounds.height() * 0.5f * (1f - zoom))
                rNode.setAlpha(frame.rowsOpacity)
                val rowBlurRadius = frame.contentBlur * effectiveConfig.morphBlur /
                    max(min(rNode.scaleX, rNode.scaleY), MinimumRowsScale)
                rNode.setRenderEffect(
                    if (rowBlurRadius > 0.01f) {
                        AndroidRenderEffect.createBlurEffect(rowBlurRadius, rowBlurRadius, AndroidShader.TileMode.DECAL)
                    } else {
                        null
                    },
                )

                val tNode = nodes.triggerNode
                if (hasTrigger && frame.sourceOpacity > 0.001f) {
                    val lobe = surfaceState.source
                    val tw = max(localSource.width().toInt(), 1)
                    val th = max(localSource.height().toInt(), 1)
                    tNode.setPosition(0, 0, tw, th)
                    val tRec = tNode.beginRecording(tw, th)
                    triggerDrawScope.draw(
                        density = composeDensity,
                        layoutDirection = layoutDirection,
                        canvas = androidx.compose.ui.graphics.Canvas(tRec),
                        size = Size(tw.toFloat(), th.toFloat()),
                    ) {
                        drawLayer(triggerLayer)
                    }
                    tNode.endRecording()

                    val sourceZoom = frame.sourceZoom
                    tNode.setPivotX(tw / 2f)
                    tNode.setPivotY(th / 2f)
                    tNode.setScaleX(lobe.width() / tw * sourceZoom)
                    tNode.setScaleY(lobe.height() / th * sourceZoom)
                    tNode.setTranslationX(lobe.centerX() - tw / 2f)
                    tNode.setTranslationY(lobe.centerY() - th / 2f)
                    tNode.setAlpha(frame.sourceOpacity)
                    tNode.setRenderEffect(
                        if (frame.sourceBlur > 0.01f) {
                            AndroidRenderEffect.createBlurEffect(frame.sourceBlur, frame.sourceBlur, AndroidShader.TileMode.DECAL)
                        } else {
                            null
                        },
                    )
                }

                val drawPlate = plateAlpha.value > 0.001f && plateHeight.value > 0f
                val pNode = nodes.plateNode
                if (drawPlate) {
                    pNode.setPosition(0, 0, targetWInt, targetHInt)
                    val pRec = pNode.beginRecording(targetWInt, targetHInt)
                    val pTop = plateTop.value - scrollPx
                    plateRect.set(
                        PlateInsetDp * composeDensity.density,
                        pTop,
                        targetRect.width() - PlateInsetDp * composeDensity.density,
                        pTop + plateHeight.value,
                    )
                    renderer.drawHighlightPlate(
                        canvas = pRec,
                        plate = plateRect,
                        alpha = plateAlpha.value,
                        lightX = jelly.lightPositionX - targetRect.left,
                        dark = isDark,
                        strength = effectiveConfig.highlightOpacity,
                        shine = effectiveConfig.shine,
                    )
                    pNode.endRecording()
                    pNode.setPivotX(0f)
                    pNode.setPivotY(0f)
                    pNode.setScaleX(rNode.scaleX)
                    pNode.setScaleY(rNode.scaleY)
                    pNode.setTranslationX(rNode.translationX)
                    pNode.setTranslationY(rNode.translationY)
                    pNode.setAlpha(frame.rowsOpacity)
                }

                renderer.drawForeground(
                    canvas = nativeCanvas,
                    state = surfaceState,
                    warp = animating && (!hasTrigger || glassFade > 0.02f),
                    portalBlur = frame.portalBlur * effectiveConfig.morphBlur,
                ) { recording ->
                    if (hasTrigger && frame.sourceOpacity > 0.001f) recording.drawRenderNode(tNode)
                    if (frame.rowsOpacity > 0.001f) {
                        if (drawPlate) recording.drawRenderNode(pNode)
                        recording.drawRenderNode(rNode)
                    }
                }
                if (clipBehindOrb) {
                    nativeCanvas.restore()
                }
            } else {
                // Software / API < 33 fallback
                fallbackPaint.color = if (isDark) android.graphics.Color.rgb(30, 30, 32) else android.graphics.Color.rgb(245, 245, 247)
                fallbackPaint.alpha = (255 * frame.contentProgress).toInt()
                val r = min(frame.radiusX, frame.radiusY)
                nativeCanvas.drawRoundRect(shownBounds, r, r, fallbackPaint)
                if (frame.rowsOpacity > 0.01f) {
                    drawIntoCanvas { canvas ->
                        canvas.save()
                        val sx = shownBounds.width() / targetRect.width()
                        val sy = shownBounds.height() / targetRect.height()
                        canvas.translate(shownBounds.left, shownBounds.top)
                        canvas.scale(sx, sy)
                        drawLayer(rowsLayer)
                        canvas.restore()
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class RenderNodesHolder {
    val backdropNode = RenderNode("ClassFlowGlassMenu.backdrop")
    val rowsNode = RenderNode("ClassFlowGlassMenu.rows")
    val triggerNode = RenderNode("ClassFlowGlassMenu.trigger")
    val plateNode = RenderNode("ClassFlowGlassMenu.plate")

    fun release() {
        backdropNode.discardDisplayList()
        rowsNode.discardDisplayList()
        triggerNode.discardDisplayList()
        plateNode.discardDisplayList()
    }
}

private class MotionSyncState(
    var lastTargetRect: RectF? = null,
    var lastSourceRect: RectF? = null,
    var prevExpanded: Boolean? = null,
)

private class DrawRecordFlags(
    var rowsRecorded: Boolean = false,
    var triggerRecorded: Boolean = false,
    var rowsDirty: Boolean = true,
)

/**
 * Single row for [LiquidGlassMenu]. Supports normal tap, scrub-drag selection with live
 * floating highlight pill, and TalkBack accessibility actions.
 *
 * @param selected Draws the row in [selectedColor] with a trailing checkmark.
 * @param leadingIcon Optional icon drawn before [text].
 */
@Composable
fun LiquidGlassMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    textStyle: TextStyle = DefaultMenuItemTextStyle,
    textColor: Color = Color.Unspecified,
    selectedColor: Color = Color.Unspecified,
    hapticFeedback: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val isLightTheme = !ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val scrubRegistry = LocalLiquidMenuScrubRegistry.current
    val rowKey = remember { Any() }

    val resolvedTextColor =
        if (textColor.isSpecified) textColor
        else if (isLightTheme) Color.Black else Color.White
    val resolvedSelectedColor =
        if (selectedColor.isSpecified) selectedColor
        else if (isLightTheme) Color(0xFF007AFF) else Color(0xFF0A84FF)
    val color = if (!enabled) resolvedTextColor.copy(alpha = 0.3f) else resolvedTextColor

    val wrappedClick: () -> Unit = {
        if (enabled) {
            if (hapticFeedback) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
    }
    val latestClick by rememberUpdatedState(wrappedClick)

    if (scrubRegistry != null) {
        DisposableEffect(scrubRegistry, rowKey) {
            onDispose { scrubRegistry.unregister(rowKey) }
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (scrubRegistry != null) {
                    Modifier
                        .onGloballyPositioned { coords ->
                            val colCoords = scrubRegistry.columnCoords ?: return@onGloballyPositioned
                            if (!colCoords.isAttached || !coords.isAttached) return@onGloballyPositioned
                            val box = colCoords.localBoundingBoxOf(coords, clipBounds = false)
                            scrubRegistry.register(
                                key = rowKey,
                                rect = RectF(box.left, box.top, box.right, box.bottom),
                                selectable = enabled,
                                onClick = { latestClick() },
                            )
                        }
                        .semantics {
                            role = Role.Button
                            if (!enabled) disabled()
                            onClick {
                                if (enabled) {
                                    latestClick()
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                } else {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = wrappedClick)
                },
            )
            .heightIn(min = MenuItemMinHeight)
            .padding(horizontal = MenuItemHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(12.dp))
        }
        BasicText(
            text = text,
            style = textStyle,
            color = { color },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            MenuCheckmark(color = resolvedSelectedColor)
        }
    }
}

/** Section separator for [LiquidGlassMenu] — recessed hairline matching iOS UIMenu section breaks. */
@Composable
fun LiquidGlassMenuDivider(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val isLightTheme = !ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.10f)
        else Color.White.copy(alpha = 0.12f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(0.5.dp)
            .background(resolvedColor),
    )
}

/** Flush 0.5dp hairline separator between menu options matching iOS / Control Center menus. */
@Composable
fun LiquidGlassMenuHairline(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val isLightTheme = !ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.06f)
        else Color.White.copy(alpha = 0.08f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(resolvedColor),
    )
}

@Composable
private fun MenuCheckmark(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.52f)
            lineTo(size.width * 0.4f, size.height * 0.8f)
            lineTo(size.width * 0.88f, size.height * 0.22f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
