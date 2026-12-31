package com.anish18.classflow.core.designsystem.components

import android.graphics.RectF
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassJelly
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpring
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpringSpec
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassMenuConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassRenderer
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassSurfaceState
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.max
import kotlin.math.min

enum class LiquidAlertActionRole {
    Default,
    Primary,
    Destructive,
    Cancel
}

data class LiquidAlertAction(
    val label: String,
    val role: LiquidAlertActionRole = LiquidAlertActionRole.Default,
    val accentColor: Color? = null,
    val dismissOnClick: Boolean = true,
    val onClick: () -> Unit
)

private const val AlertCornerRadiusDp = 34f
private const val AlertCaptureMarginDp = 56f
private const val AlertFieldStepDp = 4f
private const val AlertPlateInsetDp = 8f
private const val AlertScrubSlackDp = 24f
private const val AlertLightRadiusDp = 80f
private const val AlertLift = 0.018f
private const val AlertPool = 0.03f
private const val AlertRimLift = 0.12f
private const val DefaultRefreshRate = 60f
private const val MinimumRefreshRate = 30f
private const val MaxSkippedFrames = 2.5f
private val AlertPlateSlideSpec = GlassSpringSpec(0.85f, 0.13f)
private val AlertPlateFadeSpec = GlassSpringSpec(1f, 0.14f)
private val AlertOpenSpringSpec = GlassSpringSpec(0.76f, 0.24f)

/**
 * Centered glass / glass Liquid Glass alert dialog powered by the exact same
 * `GlassRenderer`, `GlassJelly`, `GlassRecipe.MenuDark/MenuLight`, and sliding highlight plate
 * engine as `LiquidGlassMenu`:
 * - Identical optical refraction, blur, saturation, specular rim contour, and ambient shadow
 * - Identical recessed hairline row layout (no bulky double-bordered nested pills)
 * - Continuous elastic jelly stretch/squash/shift when dragging anywhere on the alert
 * - Touch-and-drag scrubbing across actions with floating radial-lit highlight plate & haptics
 */
@Composable
fun LiquidAlertDialog(
    title: String,
    message: String? = null,
    actions: List<LiquidAlertAction>,
    onDismiss: () -> Unit
) {
    val portal = LocalLiquidSheetPortal.current
    val callerLiquidBackdrop = LocalLiquidGlassBackdrop.current ?: LocalBackdrop.current.toLiquidGlassBackdrop()

    if (portal != null) {
        val portalToken = remember { Any() }
        val latestSlot by rememberUpdatedState<@Composable () -> Unit> {
            BackHandler(enabled = true, onBack = onDismiss)
            LiquidAlertDialogContent(
                title = title,
                message = message,
                actions = actions,
                liquidBackdrop = callerLiquidBackdrop,
                useLiveGlass = true,
                onDismiss = onDismiss
            )
        }
        DisposableEffect(portal, portalToken) {
            portal.entries[portalToken] = @Composable { latestSlot() }
            onDispose {
                portal.entries.remove(portalToken)
            }
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            val dialogView = LocalView.current
            val configuredWindow = remember { arrayOfNulls<android.view.Window>(1) }
            SideEffect {
                (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                    if (configuredWindow[0] !== win) {
                        configuredWindow[0] = win
                        configureEdgeToEdgeDialogWindow(win, dialogView)
                    }
                }
            }
            LiquidAlertDialogContent(
                title = title,
                message = message,
                actions = actions,
                liquidBackdrop = callerLiquidBackdrop,
                useLiveGlass = false,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun LiquidAlertDialogContent(
    title: String,
    message: String?,
    actions: List<LiquidAlertAction>,
    liquidBackdrop: LiquidGlassBackdrop,
    useLiveGlass: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val composeDensity = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val isDark = ThemeState.isDark
    val supportsGlass = useLiveGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    liquidBackdrop.readSamplingState()

    val menuConfig = remember { GlassMenuConfig() }
    val jelly = remember { GlassJelly() }
    val openProgress = remember { GlassSpring(0.002f, 0.02f) }
    val plateTop = remember { GlassSpring(0.25f, 8f) }
    val plateHeight = remember { GlassSpring(0.25f, 8f) }
    val plateAlpha = remember { GlassSpring(0.004f, 0.05f) }

    val renderer = remember(composeDensity.density, supportsGlass) {
        if (supportsGlass) GlassRenderer(composeDensity.density, composeDensity.density * AlertFieldStepDp) else null
    }
    val nodes = remember(supportsGlass) {
        if (supportsGlass) {
            AlertRenderNodesHolder()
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

    val contentLayer = rememberGraphicsLayer()
    val backdropDrawScope = remember { CanvasDrawScope() }
    val rowsDrawScope = remember { CanvasDrawScope() }

    val rowRects = remember { mutableStateMapOf<Int, RectF>() }
    val recordState = remember { AlertDrawFlags() }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var hostOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var cardWidthPx by remember { mutableIntStateOf(0) }
    var cardHeightPx by remember { mutableIntStateOf(0) }
    var cardRect by remember { mutableStateOf(RectF()) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var activeRowIndex by remember { mutableIntStateOf(-1) }
    var plateVisible by remember { mutableStateOf(false) }
    var grabAwayX by remember { mutableFloatStateOf(1f) }
    var grabAwayY by remember { mutableFloatStateOf(1f) }
    var stackOffsetY by remember { mutableFloatStateOf(0f) }

    val latestActions by rememberUpdatedState(actions)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestCardRect by rememberUpdatedState(cardRect)
    val latestStackOffsetY by rememberUpdatedState(stackOffsetY)
    val layoutSpec = LocalClassFlowLayoutSpec.current

    LaunchedEffect(Unit) {
        openProgress.reset(0f)
        openProgress.target(1f, AlertOpenSpringSpec)
        plateAlpha.reset(0f)
        plateTop.reset(0f)
        plateHeight.reset(0f)
    }

    // Frame-locked physics loop matching LiquidGlassMenu
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var startupFrames = 4
        // Read animator scale once per menu session to avoid per-frame Binder IPC at 120/144Hz.
        val animScale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        while (true) {
            withFrameNanos { frameNanos ->
                val refreshRate = (view.display?.refreshRate ?: DefaultRefreshRate).coerceAtLeast(MinimumRefreshRate)
                val interval = 1f / refreshRate
                val elapsed = if (lastNanos == 0L) interval / 2f else (frameNanos - lastNanos) / 1_000_000_000f
                val limit = interval * (if (startupFrames > 0) 1f else MaxSkippedFrames)
                startupFrames = (startupFrames - 1).coerceAtLeast(0)
                val seconds = if (animScale == 0f) 10f else min(elapsed, limit) / animScale
                lastNanos = frameNanos

                openProgress.advance(seconds)
                plateTop.advance(seconds)
                plateHeight.advance(seconds)
                plateAlpha.advance(seconds)
                jelly.advance(seconds * menuConfig.speed)
                frameTick++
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

    val highlightRow: (Int, Boolean) -> Unit = { idx, immediate ->
        if (idx != activeRowIndex) {
            val hadRow = activeRowIndex != -1
            activeRowIndex = idx
            val rect = rowRects[idx]
            if (idx == -1 || rect == null) {
                plateVisible = false
                plateAlpha.target(0f, AlertPlateFadeSpec)
            } else {
                val top = stackOffsetY + rect.top
                val h = rect.height().coerceAtLeast(1f)
                if (!plateVisible && !hadRow) {
                    plateTop.reset(top)
                    plateHeight.reset(h)
                } else {
                    plateTop.target(top, AlertPlateSlideSpec)
                    plateHeight.target(h, AlertPlateSlideSpec)
                    hapticTick()
                }
                plateVisible = true
                if (immediate) plateAlpha.reset(1f) else plateAlpha.target(1f, AlertPlateFadeSpec)
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1200f)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    hostCoords = coords
                    hostOriginInWindow = coords.positionInWindow()
                }
            }
    ) {
        val densityPx = composeDensity.density
        val scrimAlpha = (if (isDark) 0.24f else 0.14f) * openProgress.value.coerceIn(0f, 1f)
        val screenW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val screenH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val targetRect = remember(screenW, screenH, cardWidthPx, cardHeightPx) {
            val cw = cardWidthPx.toFloat().coerceAtLeast(1f)
            val ch = cardHeightPx.toFloat().coerceAtLeast(1f)
            val left = (screenW - cw) * 0.5f
            val top = (screenH - ch) * 0.5f
            RectF(left, top, left + cw, top + ch)
        }
        SideEffect {
            cardRect = targetRect
        }

        // Hidden-on-screen Compose measure & record host (drawn inside RenderNode portal only!)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = layoutSpec.alertHorizontalMargin)
                .widthIn(max = layoutSpec.alertMaxWidth)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        cardWidthPx = coords.size.width
                        cardHeightPx = coords.size.height
                        recordState.rowsDirty = true
                    }
                }
                .drawWithContent {
                    val intW = size.width.toInt()
                    val intH = size.height.toInt()
                    if (intW >= 1 && intH >= 1) {
                        contentLayer.record(IntSize(intW, intH)) {
                            val prevDensity = drawContext.density
                            drawContext.density = composeDensity
                            try {
                                this@drawWithContent.drawContent()
                            } finally {
                                drawContext.density = prevDensity
                            }
                        }
                        recordState.rowsRecorded = true
                        recordState.rowsDirty = true
                    }
                }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        letterSpacing = (-0.25).sp,
                        textAlign = TextAlign.Center
                    )

                    if (!message.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = message,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = InterFontFamily,
                            color = if (isDark) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center,
                            lineHeight = 18.5.sp
                        )
                    }
                }

                // Menu-style recessed divider separating header from action rows
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(0.5.dp)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.12f)
                            else Color.Black.copy(alpha = 0.10f)
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                stackOffsetY = coords.positionInParent().y
                            }
                        }
                        .padding(vertical = 6.dp)
                ) {
                    actions.forEachIndexed { index, action ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(0.5.dp)
                                    .background(
                                        if (isDark) Color.White.copy(alpha = 0.08f)
                                        else Color.Black.copy(alpha = 0.06f)
                                    )
                            )
                        }
                        AlertMenuRow(
                            action = action,
                            onDismiss = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    if (coords.isAttached) {
                                        val top = coords.positionInParent().y
                                        rowRects[index] = RectF(
                                            0f,
                                            top,
                                            coords.size.width.toFloat(),
                                            top + coords.size.height.toFloat()
                                        )
                                    }
                                }
                        )
                    }
                }
            }
        }

        // Full-screen interactive touch, jelly stretch & scrub layer
        val slackPx = with(composeDensity) { AlertScrubSlackDp.dp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .pointerInput(actions.size) {
                    awaitPointerEventScope {
                        var touchInside = false
                        var dismissOnUp = false

                        fun hitRow(x: Float, y: Float): Int {
                            val cr = latestCardRect
                            if (x < cr.left - slackPx || x > cr.right + slackPx) return -1
                            val localY = y - cr.top - latestStackOffsetY
                            var bestIdx = -1
                            var bestDist = Float.MAX_VALUE
                            for ((idx, rect) in rowRects) {
                                val dist = when {
                                    localY < rect.top -> rect.top - localY
                                    localY > rect.bottom -> localY - rect.bottom
                                    else -> 0f
                                }
                                if (dist == 0f) return idx
                                if (dist < bestDist && dist <= slackPx) {
                                    bestDist = dist
                                    bestIdx = idx
                                }
                            }
                            return bestIdx
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val x = change.position.x
                            val y = change.position.y

                            when (event.type) {
                                PointerEventType.Press -> {
                                    val cr = latestCardRect
                                    touchInside = cr.contains(x, y)
                                    dismissOnUp = !touchInside
                                    if (touchInside) {
                                        grabAwayX = if (x >= cr.centerX()) 1f else -1f
                                        grabAwayY = if (y >= cr.centerY()) 1f else -1f
                                        jelly.down(x, y)
                                        val row = hitRow(x, y)
                                        if (row != -1) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            highlightRow(row, true)
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                PointerEventType.Move -> {
                                    if (!touchInside) {
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }
                                    jelly.move(x, y)
                                    val row = hitRow(x, y)
                                    highlightRow(row, false)
                                    event.changes.forEach { it.consume() }
                                }
                                PointerEventType.Release -> {
                                    jelly.release()
                                    val chosen = activeRowIndex
                                    highlightRow(-1, false)
                                    when {
                                        dismissOnUp -> latestOnDismiss()
                                        chosen in latestActions.indices -> {
                                            val action = latestActions[chosen]
                                            action.onClick()
                                            if (action.dismissOnClick) {
                                                latestOnDismiss()
                                            }
                                        }
                                    }
                                    touchInside = false
                                    dismissOnUp = false
                                    event.changes.forEach { it.consume() }
                                }
                                else -> {
                                    if (event.type == PointerEventType.Exit || !change.pressed) {
                                        jelly.release()
                                        highlightRow(-1, false)
                                    }
                                }
                            }
                        }
                    }
                }
        )

        // Authentic LiquidGlassMenu GPU Render Canvas
        val surfaceState = remember { GlassSurfaceState() }
        val shownBounds = remember { RectF() }
        val captureBounds = remember { RectF() }
        val windowLimits = remember { android.graphics.Rect() }
        val plateRect = remember { RectF() }
        val fallbackPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }

        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val currentHostCoords = hostCoords ?: return@Canvas
            if (cardWidthPx <= 0 || cardHeightPx <= 0 || !recordState.rowsRecorded) return@Canvas

            val progress = openProgress.value.coerceIn(0f, 1.06f)
            val opacity = openProgress.value.coerceIn(0f, 1f)
            val popScale = 0.88f + 0.12f * progress
            val cx = targetRect.centerX()
            val cy = targetRect.centerY()
            val halfW = targetRect.width() * 0.5f * popScale
            val halfH = targetRect.height() * 0.5f * popScale
            shownBounds.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)

            // Same elastic jelly stretch/squash/shift physics as LiquidGlassMenu
            jelly.deformMenu(shownBounds, grabAwayX, grabAwayY, densityPx, menuConfig.jelly)

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val w = size.width.toInt().coerceAtLeast(1)
            val h = size.height.toInt().coerceAtLeast(1)
            windowLimits.set(0, 0, w, h)

            val marginPx = AlertCaptureMarginDp * densityPx
            captureBounds.set(targetRect)
            captureBounds.inset(-marginPx, -marginPx)

            if (supportsGlass &&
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
                    size = Size(w.toFloat(), h.toFloat())
                ) {
                    with(liquidBackdrop) { drawLiquidGlass(composeDensity, currentHostCoords, null) }
                }
                bNode.endRecording()

                val cornerPx = min(AlertCornerRadiusDp * densityPx, shownBounds.height() * 0.27f)
                surfaceState.incoming.set(shownBounds)
                surfaceState.captureBounds.set(captureBounds)
                surfaceState.lockedFieldStep = max(20f * densityPx / 4f, max(captureBounds.width(), captureBounds.height()) / 64f)
                surfaceState.radiusX = cornerPx
                surfaceState.radiusY = cornerPx
                surfaceState.hasSource = false
                surfaceState.source.set(shownBounds)
                surfaceState.sourceRadius = cornerPx
                surfaceState.smoothing = 0f
                surfaceState.lensHeight = 0f
                surfaceState.lensAmount = 0f
                surfaceState.materialProgress = opacity
                surfaceState.surfaceOpacity = opacity
                surfaceState.dark = isDark
                surfaceState.config = menuConfig

                val glow = jelly.glowValue * menuConfig.shine * opacity
                surfaceState.pressX = jelly.lightPositionX
                surfaceState.pressY = jelly.lightPositionY
                surfaceState.pressRadius = AlertLightRadiusDp * densityPx
                surfaceState.poolGain = AlertPool * glow
                surfaceState.pressLift = AlertLift * glow
                surfaceState.rimLift = AlertRimLift * glow

                renderer.warmPipelines(nativeCanvas)
                renderer.prepare(surfaceState)
                renderer.drawGlass(nativeCanvas, bNode, surfaceState, windowLimits)

                val targetWInt = targetRect.width().toInt().coerceAtLeast(1)
                val targetHInt = targetRect.height().toInt().coerceAtLeast(1)
                val rNode = nodes.rowsNode
                if (recordState.rowsDirty || !rNode.hasDisplayList()) {
                    recordState.rowsDirty = false
                    rNode.setPosition(0, 0, targetWInt, targetHInt)
                    val rRec = rNode.beginRecording(targetWInt, targetHInt)
                    rowsDrawScope.draw(
                        density = composeDensity,
                        layoutDirection = layoutDirection,
                        canvas = androidx.compose.ui.graphics.Canvas(rRec),
                        size = Size(targetWInt.toFloat(), targetHInt.toFloat())
                    ) {
                        drawLayer(contentLayer)
                    }
                    rNode.endRecording()
                }
                val sx = shownBounds.width() / targetRect.width()
                val sy = shownBounds.height() / targetRect.height()
                rNode.setPivotX(0f)
                rNode.setPivotY(0f)
                rNode.setScaleX(sx)
                rNode.setScaleY(sy)
                rNode.setTranslationX(shownBounds.left)
                rNode.setTranslationY(shownBounds.top)
                rNode.setAlpha(opacity)

                val drawPlate = plateAlpha.value > 0.001f && plateHeight.value > 0f
                val pNode = nodes.plateNode
                if (drawPlate) {
                    pNode.setPosition(0, 0, targetWInt, targetHInt)
                    val pRec = pNode.beginRecording(targetWInt, targetHInt)
                    val pTop = plateTop.value
                    plateRect.set(
                        AlertPlateInsetDp * densityPx,
                        pTop,
                        targetRect.width() - AlertPlateInsetDp * densityPx,
                        pTop + plateHeight.value
                    )
                    renderer.drawHighlightPlate(
                        canvas = pRec,
                        plate = plateRect,
                        alpha = plateAlpha.value,
                        lightX = jelly.lightPositionX - targetRect.left,
                        dark = isDark,
                        strength = menuConfig.highlightOpacity,
                        shine = menuConfig.shine
                    )
                    pNode.endRecording()
                    pNode.setPivotX(0f)
                    pNode.setPivotY(0f)
                    pNode.setScaleX(sx)
                    pNode.setScaleY(sy)
                    pNode.setTranslationX(shownBounds.left)
                    pNode.setTranslationY(shownBounds.top)
                    pNode.setAlpha(opacity)
                }

                renderer.drawForeground(
                    canvas = nativeCanvas,
                    state = surfaceState,
                    warp = false,
                    portalBlur = 0f
                ) { recording ->
                    if (drawPlate) recording.drawRenderNode(pNode)
                    recording.drawRenderNode(rNode)
                }
            } else {
                fallbackPaint.color = if (isDark) android.graphics.Color.rgb(30, 30, 32) else android.graphics.Color.rgb(245, 245, 247)
                fallbackPaint.alpha = (245 * opacity).toInt()
                val r = min(AlertCornerRadiusDp * densityPx, shownBounds.height() * 0.27f)
                nativeCanvas.drawRoundRect(shownBounds, r, r, fallbackPaint)
                drawIntoCanvas { canvas ->
                    canvas.save()
                    canvas.translate(shownBounds.left, shownBounds.top)
                    canvas.scale(shownBounds.width() / targetRect.width(), shownBounds.height() / targetRect.height())
                    drawLayer(contentLayer)
                    canvas.restore()
                }
            }
        }
    }
}

@Composable
private fun AlertMenuRow(
    action: LiquidAlertAction,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val textColor = when (action.role) {
        LiquidAlertActionRole.Destructive -> action.accentColor ?: if (isDark) Color(0xFFFF4F44) else Color(0xFFFF3B30)
        LiquidAlertActionRole.Primary,
        LiquidAlertActionRole.Cancel -> action.accentColor ?: if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
        LiquidAlertActionRole.Default -> action.accentColor ?: TextPrimary
    }

    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .semantics {
                role = Role.Button
                onClick {
                    action.onClick()
                    if (action.dismissOnClick) {
                        onDismiss()
                    }
                    true
                }
            }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = action.label,
            style = TextStyle(
                fontSize = 16.5.sp,
                fontWeight = if (action.role == LiquidAlertActionRole.Default) FontWeight.Normal else FontWeight.SemiBold,
                fontFamily = InterFontFamily,
                color = textColor,
                letterSpacing = (-0.2).sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AlertRenderNodesHolder {
    val backdropNode = android.graphics.RenderNode("ClassFlowGlassAlert.backdrop")
    val rowsNode = android.graphics.RenderNode("ClassFlowGlassAlert.rows")
    val plateNode = android.graphics.RenderNode("ClassFlowGlassAlert.plate")

    fun release() {
        backdropNode.discardDisplayList()
        rowsNode.discardDisplayList()
        plateNode.discardDisplayList()
    }
}

private class AlertDrawFlags(
    var rowsRecorded: Boolean = false,
    var rowsDirty: Boolean = true
)

/**
 * Centered glass / glass Liquid Glass destructive / confirmation alert shown before delete operations.
 */
@Composable
fun LiquidDeleteConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    cancelLabel: String = "Cancel",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    LiquidAlertDialog(
        title = title,
        message = message,
        actions = listOf(
            LiquidAlertAction(
                label = confirmLabel,
                role = if (isDestructive) LiquidAlertActionRole.Destructive else LiquidAlertActionRole.Primary,
                dismissOnClick = true,
                onClick = onConfirm
            ),
            LiquidAlertAction(
                label = cancelLabel,
                role = LiquidAlertActionRole.Cancel,
                dismissOnClick = true,
                onClick = {}
            )
        ),
        onDismiss = onDismiss
    )
}
