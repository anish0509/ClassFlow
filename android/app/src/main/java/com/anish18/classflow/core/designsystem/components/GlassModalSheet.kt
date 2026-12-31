package com.anish18.classflow.core.designsystem.components

import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidMenuHostState
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidMenuOverlayHost
import com.anish18.classflow.core.designsystem.glass.agsl.components.LocalLiquidMenuHost
import com.anish18.classflow.core.designsystem.glass.agsl.components.LocalParentGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyRegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

val LocalLiquidDialogDismiss = staticCompositionLocalOf<() -> Unit> { {} }
val LocalLiquidSheetDepth = compositionLocalOf { 0 }

class LiquidSheetPortalState {
    val entries = mutableStateMapOf<Any, @Composable () -> Unit>()
}

val LocalLiquidSheetPortal = compositionLocalOf<LiquidSheetPortalState?> { null }

@Composable
fun LiquidSheetPortalHost(
    state: LiquidSheetPortalState,
    modifier: Modifier = Modifier
) {
    if (state.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        state.entries.entries.forEach { (token, slot) ->
            androidx.compose.runtime.key(token) {
                slot()
            }
        }
    }
}

private val BottomSheetShape: Shape = AbsoluteRoundedCornerShape(
    topLeft = 34.dp,
    topRight = 34.dp,
    bottomRight = 0.dp,
    bottomLeft = 0.dp
)

private const val ModalScrimDim = 0f
private val ModalBlurRadius = 24.dp

private val SheetOpenSpring = spring<Float>(
    dampingRatio = 0.88f,
    stiffness = 360f,
)

private val SheetCloseSpring = spring<Float>(
    dampingRatio = 0.96f,
    stiffness = 440f,
)

@Composable
fun modalSurfaceTint(): Color {
    val isLightTheme = !ThemeState.isDark
    return if (isLightTheme) {
        Color.White.copy(alpha = 0.58f)
    } else {
        Color(0xFF1C1C1E).copy(alpha = 0.82f)
    }
}

fun modalGlassEffects(density: Density): LiquidGlassEffectProvider.() -> Unit = {
    val isLightTheme = !ThemeState.isDark
    applyRegularGlass(
        density = density,
        isLightTheme = isLightTheme,
        tint = if (isLightTheme) Color.White else Color(0xFF1C1C1E),
        tintAmount = if (isLightTheme) 0.52f else 0.72f,
        frostDp = ModalBlurRadius,
        refractionHeightDp = 18.dp,
        refractionAmountDp = 36.dp,
        lightIntensity = 0.50f,
    )
}

private class SolidColorSheetBackdrop(
    private val color: Color
) : Backdrop, LiquidGlassBackdrop {
    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        drawRect(color)
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        drawRect(color)
    }
}

fun Backdrop.toLiquidGlassBackdrop(): LiquidGlassBackdrop {
    val source = this
    return object : LiquidGlassBackdrop {
        override val isCoordinatesDependent: Boolean
            get() = source.isCoordinatesDependent

        override fun readSamplingState() {
            if (source is com.anish18.classflow.core.designsystem.glass.engine.backdrops.LayerBackdrop) {
                source.layerCoordinates
            }
        }

        override fun DrawScope.drawLiquidGlass(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?
        ) {
            with(source) {
                drawBackdrop(density, coordinates, layerBlock)
            }
        }
    }
}

/**
 * Authentic Liquid Glass Bottom Sheet directly ported from AGSL glass shaders.
 *
 * Implements genuine IosGlassBottomSheet architecture:
 * - Edge-to-edge docking at screen bottom with 34dp top rounded corners
 * - Top drag handle capsule pill with physical vertical velocity swipe-to-dismiss
 * - Real AGSL Liquid Glass refraction (refractionHeight = 16dp, refractionAmount = 32dp),
 *   vibrancy, 12dp blur, and specular highlight rim
 * - iOS-spec modal surface tint (0xFF1C1C1E @ 0.82f dark, 0xFFFFFFFF @ 0.58f light)
 * - Upward ambient depth shadow casting softly above the sheet
 * - Squish & stretch spring entry physics (ModalSquishEnterSpring damping 0.54f, stiffness 420f)
 * - Navigation bars edge-to-edge padding and IME keyboard offset handling
 */
@Composable
fun LiquidDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    cornerRadius: Dp = 34.dp,
    dialogHeight: Dp? = null,
    topGap: Dp = 16.dp,
    avoidNavBar: Boolean = true,
    @Suppress("UNUSED_PARAMETER") captureEnabled: Boolean = true,
    containerColor: Color? = null,
    solidContainer: Boolean = false,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop? = null,
    showDragHandle: Boolean = true,
    @Suppress("UNUSED_PARAMETER") anchorBounds: Rect? = null,
    overlay: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val sheetDepth = LocalLiquidSheetDepth.current
    val callerLocalBackdrop = LocalBackdrop.current
    val callerLocalLiquidBackdrop = LocalLiquidGlassBackdrop.current

    LiquidDialogImpl(
        visible = visible,
        onDismissRequest = onDismissRequest,
        sheetDepth = sheetDepth,
        callerLocalBackdrop = callerLocalBackdrop,
        callerLocalLiquidBackdrop = callerLocalLiquidBackdrop,
        modifier = modifier,
        title = title,
        cornerRadius = cornerRadius,
        dialogHeight = dialogHeight,
        topGap = topGap,
        avoidNavBar = avoidNavBar,
        containerColor = containerColor,
        solidContainer = solidContainer,
        backdrop = backdrop,
        liquidBackdrop = liquidBackdrop,
        showDragHandle = showDragHandle,
        overlay = overlay,
        content = content
    )
}

internal fun configureEdgeToEdgeDialogWindow(
    win: android.view.Window,
    dialogView: android.view.View,
    adjustResize: Boolean = false,
    isDark: Boolean? = null
) {
    win.setDimAmount(0f)
    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    win.addFlags(
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
    )
    win.setBackgroundDrawable(android.graphics.Color.TRANSPARENT.toDrawable())
    if (adjustResize) {
        @Suppress("DEPRECATION")
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    win.setLayout(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )
    win.attributes = win.attributes.apply {
        windowAnimations = 0
        gravity = android.view.Gravity.FILL
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    WindowCompat.setDecorFitsSystemWindows(win, false)
    com.anish18.classflow.core.designsystem.display.HighRefreshRate.apply(dialogView.context, win)
    if (isDark != null) {
        updateDialogSystemBarAppearance(win, dialogView, isDark)
    }
}

internal fun updateDialogSystemBarAppearance(
    win: android.view.Window,
    dialogView: android.view.View,
    isDark: Boolean
) {
    val insetsController = WindowInsetsControllerCompat(win, dialogView)
    insetsController.isAppearanceLightStatusBars = !isDark
    insetsController.isAppearanceLightNavigationBars = !isDark
}

@Composable
private fun LiquidDialogImpl(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    sheetDepth: Int,
    callerLocalBackdrop: Backdrop,
    callerLocalLiquidBackdrop: LiquidGlassBackdrop?,
    modifier: Modifier,
    title: String?,
    cornerRadius: Dp,
    dialogHeight: Dp?,
    topGap: Dp,
    avoidNavBar: Boolean,
    containerColor: Color?,
    solidContainer: Boolean,
    backdrop: Backdrop,
    liquidBackdrop: LiquidGlassBackdrop?,
    showDragHandle: Boolean,
    overlay: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val sheetToken = remember { Any() }
    var isClosing by remember { mutableStateOf(false) }
    var dismissJob by remember { mutableStateOf<Job?>(null) }
    val swipeOffset = remember { Animatable(0f) }
    val presentation = remember { Animatable(0f) }

    val latestVisible by rememberUpdatedState(visible)
    val latestOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val targetVisible = visible && !isClosing

    val animateDismiss: () -> Unit = remember {
        {
            if (!isClosing && latestVisible) {
                isClosing = true
                dismissJob?.cancel()
                dismissJob = coroutineScope.launch {
                    if (presentation.value > 0.001f) {
                        presentation.animateTo(0f, animationSpec = SheetCloseSpring)
                    }
                    presentation.snapTo(0f)
                    swipeOffset.snapTo(0f)
                    if (latestVisible) {
                        latestOnDismissRequest()
                    }
                    withFrameNanos { }
                    withFrameNanos { }
                    if (latestVisible) {
                        isClosing = false
                        presentation.animateTo(1f, animationSpec = SheetOpenSpring)
                    } else {
                        isClosing = false
                    }
                }
            }
        }
    }

    LaunchedEffect(visible) {
        dismissJob?.cancel()
        dismissJob = null
        isClosing = false
        if (visible) {
            swipeOffset.snapTo(0f)
            presentation.animateTo(1f, animationSpec = SheetOpenSpring)
        } else {
            if (presentation.value > 0.001f) {
                presentation.animateTo(0f, animationSpec = SheetCloseSpring)
            }
            presentation.snapTo(0f)
            swipeOffset.snapTo(0f)
        }
    }

    val shouldRender = visible || isClosing || presentation.value > 0.002f || presentation.isRunning
    if (!shouldRender) {
        SideEffect {
            ThemeState.updateSheetProgress(sheetToken, sheetDepth, 0f)
        }
        return
    }

    DisposableEffect(sheetToken) {
        ThemeState.registerDialog()
        onDispose {
            ThemeState.updateSheetProgress(sheetToken, sheetDepth, 0f)
            ThemeState.unregisterDialog()
        }
    }

    val density = LocalDensity.current
    val isDark = ThemeState.isDark

    val sheetShape = remember(cornerRadius) {
        if (cornerRadius == 34.dp) {
            BottomSheetShape
        } else {
            AbsoluteRoundedCornerShape(
                topLeft = cornerRadius,
                topRight = cornerRadius,
                bottomRight = 0.dp,
                bottomLeft = 0.dp
            )
        }
    }

    val effectiveLiquidGlassBackdrop = liquidBackdrop
        ?: if (backdrop !== callerLocalBackdrop) {
            remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
        } else {
            callerLocalLiquidBackdrop ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
        }
    val resolvedSurfaceTint = containerColor ?: modalSurfaceTint()
    val solidSheetBackdrop = remember(resolvedSurfaceTint) { SolidColorSheetBackdrop(resolvedSurfaceTint) }
    val childBackdrop = remember(solidContainer, solidSheetBackdrop, backdrop) {
        if (solidContainer) solidSheetBackdrop else backdrop
    }
    val childLiquidGlassBackdrop = remember(solidContainer, solidSheetBackdrop, effectiveLiquidGlassBackdrop) {
        if (solidContainer) solidSheetBackdrop else effectiveLiquidGlassBackdrop
    }
    val overlayBaseBackdrop = remember(solidContainer, solidSheetBackdrop, backdrop) {
        if (solidContainer) solidSheetBackdrop else backdrop
    }
    val overlayBaseLiquidBackdrop = remember(solidContainer, solidSheetBackdrop, effectiveLiquidGlassBackdrop) {
        if (solidContainer) solidSheetBackdrop else effectiveLiquidGlassBackdrop
    }

    Dialog(
        onDismissRequest = animateDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val dialogView = LocalView.current
        val configuredWindow = remember { arrayOfNulls<android.view.Window>(1) }
        val lastIsDark = remember { arrayOfNulls<Boolean>(1) }
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            dialogWindow?.let { win ->
                if (configuredWindow[0] !== win) {
                    configuredWindow[0] = win
                    configureEdgeToEdgeDialogWindow(
                        win = win,
                        dialogView = dialogView,
                        adjustResize = true,
                        isDark = isDark
                    )
                    lastIsDark[0] = isDark
                } else if (lastIsDark[0] != isDark) {
                    lastIsDark[0] = isDark
                    updateDialogSystemBarAppearance(win, dialogView, isDark)
                }
            }
        }

        val sheetMenuHostState = remember(dialogView) { LiquidMenuHostState(dialogView) }
        val sheetAlertPortalState = remember(dialogView) { LiquidSheetPortalState() }
        val hasActiveSheetMenu = sheetMenuHostState.entries.isNotEmpty() || sheetAlertPortalState.entries.isNotEmpty()
        val sheetLayerBackdrop = rememberLayerBackdrop()
        val sheetLayerLiquidBackdrop = remember(sheetLayerBackdrop) { sheetLayerBackdrop.toLiquidGlassBackdrop() }
        val overlayCombinedBackdrop = rememberCombinedBackdrop(overlayBaseBackdrop, sheetLayerBackdrop)
        val sheetMergedBackdrop = rememberLiquidMergedSource(overlayBaseLiquidBackdrop, sheetLayerLiquidBackdrop)

        CompositionLocalProvider(
            LocalLiquidDialogDismiss provides animateDismiss,
            LocalLiquidSheetPortal provides sheetAlertPortalState
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(999f + sheetDepth * 10f)
                    .imePadding()
            ) {
                val layoutSpec = LocalClassFlowLayoutSpec.current
                val screenHeight = maxHeight
                val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val baseTopGap = if (layoutSpec.isCompactHeight) topGap.coerceAtMost(8.dp) else topGap
                val stackedTopGap = if (sheetDepth > 0) baseTopGap + if (layoutSpec.isCompactHeight) 8.dp else 12.dp else baseTopGap
                val safeTop = statusBarTop + stackedTopGap
                val availableHeight = (screenHeight - safeTop).coerceAtLeast(layoutSpec.minSheetAvailableHeight)
                val availableHeightPx = with(density) { availableHeight.toPx() }.coerceAtLeast(1f)
                val dragProgress = (1f - swipeOffset.value / availableHeightPx).coerceIn(0f, 1f)
                val effectiveProgress = (presentation.value * dragProgress).coerceIn(0f, 1f)
                val childRecess = ThemeState.recessProgressAbove(sheetDepth)
                val scrimAlpha = ModalScrimDim * effectiveProgress * (1f - 0.25f * childRecess)

                SideEffect {
                    ThemeState.updateSheetProgress(sheetToken, sheetDepth, effectiveProgress)
                }

                // 1. Outside dimming backdrop scrim with tap-to-dismiss (only intercepts while actively open)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                        .then(
                            if (targetVisible) {
                                Modifier.pointerInput(animateDismiss) {
                                    detectTapGestures { animateDismiss() }
                                }
                            } else {
                                Modifier
                            }
                        )
                )

                // 2. Authentic Liquid AGSL Liquid Glass Bottom Sheet
                val sheetHeightModifier = if (dialogHeight != null) {
                    val targetSheetHeight = dialogHeight.coerceAtMost(availableHeight)
                    Modifier.height(targetSheetHeight)
                } else {
                    Modifier
                        .heightIn(max = availableHeight)
                        .wrapContentHeight()
                }

                val depthScale = lerp(1f, 0.925f, childRecess)
                val recessOffsetY = with(density) { lerp(0f, (-6).dp.toPx(), childRecess) }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .responsiveMaxWidth(layoutSpec.dialogMaxWidth)
                            .then(sheetHeightModifier)
                            .graphicsLayer {
                                val offsetY = (1f - presentation.value) * availableHeightPx
                                translationY = offsetY + swipeOffset.value + recessOffsetY
                                scaleX = depthScale
                                scaleY = depthScale
                                alpha = if (presentation.value > 0.004f) 1f else 0f
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                shape = sheetShape
                                clip = true
                            }
                            .layerBackdrop(sheetLayerBackdrop, captureEnabled = hasActiveSheetMenu)
                            .then(
                                if (targetVisible) {
                                    Modifier.pointerInput(Unit) {
                                        detectTapGestures { }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        // Sheet Background Layer (solid iOS pageSheet canvas or AGSL Liquid Glass)
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .then(
                                    if (solidContainer) {
                                        Modifier
                                            .background(resolvedSurfaceTint, sheetShape)
                                            .border(
                                                width = 0.8.dp,
                                                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                                                shape = sheetShape
                                            )
                                    } else {
                                        Modifier.drawLiquidGlass(
                                            backdrop = effectiveLiquidGlassBackdrop,
                                            shape = { sheetShape },
                                            effects = modalGlassEffects(density),
                                            specular = if (LiquidGlass.supportsRefraction) null else {
                                                { LiquidSpecular.Default }
                                            },
                                            depthShadow = {
                                                LiquidDepthShadow(
                                                    radius = 28.dp,
                                                    offset = DpOffset(0.dp, (-6).dp),
                                                    color = Color.Black.copy(alpha = if (isDark) 0.50f else 0.20f)
                                                )
                                            },
                                            nestedGlassSource = null,
                                            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                                { drawRect(resolvedSurfaceTint) }
                                            }
                                        )
                                    }
                                )
                        )

                        // Sheet Body Column
                        val innerModifier = if (dialogHeight != null) {
                            modifier.fillMaxSize()
                        } else {
                            modifier.fillMaxWidth().wrapContentHeight()
                        }

                        Column(
                            modifier = innerModifier
                                .then(if (avoidNavBar) Modifier.navigationBarsPadding() else Modifier),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val sheetSwipeModifier = Modifier.pointerInput(animateDismiss) {
                                val velocityTracker = VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = { velocityTracker.resetTracking() },
                                    onVerticalDrag = { change, dragAmount ->
                                        val newOffset = (swipeOffset.value + dragAmount).coerceAtLeast(0f)
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        coroutineScope.launch { swipeOffset.snapTo(newOffset) }
                                    },
                                    onDragEnd = {
                                        val vy = velocityTracker.calculateVelocity().y
                                        coroutineScope.launch {
                                            if (swipeOffset.value > 120f || vy > 750f) {
                                                animateDismiss()
                                            } else {
                                                swipeOffset.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 350f)
                                                )
                                            }
                                        }
                                    }
                                )
                            }

                            // Top drag-handle capsule pill area with swipe gesture tracking
                            if (showDragHandle) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(sheetSwipeModifier)
                                        .padding(top = 10.dp, bottom = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(36.dp)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(
                                                if (isDark) Color.White.copy(alpha = 0.45f)
                                                else Color.Black.copy(alpha = 0.25f)
                                            )
                                    )
                                }
                            }

                            if (title != null) {
                                Text(
                                    text = title,
                                    style = TextStyle(
                                        fontSize = 17.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color.White else Color(0xFF1C1C1E),
                                        letterSpacing = (-0.3).sp,
                                        textAlign = TextAlign.Center
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (!showDragHandle) sheetSwipeModifier else Modifier)
                                        .padding(horizontal = 24.dp)
                                        .padding(top = if (showDragHandle) 2.dp else 12.dp, bottom = 12.dp),
                                    textAlign = TextAlign.Center
                                )
                            }

                            CompositionLocalProvider(
                                LocalBackdrop provides childBackdrop,
                                LocalLiquidGlassBackdrop provides childLiquidGlassBackdrop,
                                LocalParentGlassLayer provides null,
                                LocalLiquidMenuHost provides sheetMenuHostState,
                                LocalLiquidSheetDepth provides (sheetDepth + 1)
                            ) {
                                val contentModifier = if (dialogHeight != null) {
                                    Modifier.fillMaxWidth().weight(1f)
                                } else {
                                    Modifier.fillMaxWidth().wrapContentHeight()
                                }
                                Box(
                                    modifier = contentModifier
                                        .then(if (!showDragHandle && title == null) sheetSwipeModifier else Modifier)
                                ) {
                                    content()
                                }
                            }
                        }
                    }
                }

                // Overlay rendered at root container above the sheet for dropdowns, popups, pickers
                CompositionLocalProvider(
                    LocalBackdrop provides overlayCombinedBackdrop,
                    LocalLiquidGlassBackdrop provides sheetMergedBackdrop,
                    LocalParentGlassLayer provides null,
                    LocalLiquidMenuHost provides sheetMenuHostState
                ) {
                    overlay()
                    LiquidMenuOverlayHost(
                        state = sheetMenuHostState,
                        modifier = Modifier.fillMaxSize()
                    )
                    LiquidSheetPortalHost(
                        state = sheetAlertPortalState,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1200f)
                    )
                }
            }
        }
    }
}
