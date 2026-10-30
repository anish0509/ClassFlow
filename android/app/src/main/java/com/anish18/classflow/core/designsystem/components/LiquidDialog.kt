package com.anish18.classflow.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import dev.chrisbanes.haze.hazeChild
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.material3.Text
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.components.LocalParentGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlinx.coroutines.launch

val LocalLiquidDialogDismiss = staticCompositionLocalOf<() -> Unit> { {} }

private val BottomSheetShape: Shape = AbsoluteRoundedCornerShape(
    topLeft = 34.dp,
    topRight = 34.dp,
    bottomRight = 0.dp,
    bottomLeft = 0.dp
)

private const val ModalScrimDim = 0.42f
private val ModalBlurRadius = 24.dp

private val ModalSquishEnterSpring = spring<Float>(
    dampingRatio = 0.54f,
    stiffness = 420f,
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
    applyLiquidGlassEffects(
        density = density,
        adaptiveLuminance = false,
        luminance = 0.3f,
        blurRadiusPx = with(density) { ModalBlurRadius.toPx() },
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 32.dp.toPx() },
        useVibrancy = true,
    )
}

fun Backdrop.toLiquidGlassBackdrop(): LiquidGlassBackdrop = object : LiquidGlassBackdrop {
    override val isCoordinatesDependent: Boolean
        get() = this@toLiquidGlassBackdrop.isCoordinatesDependent

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        with(this@toLiquidGlassBackdrop) {
            drawBackdrop(density, coordinates, layerBlock)
        }
    }
}

/**
 * Authentic Liquid Glass Bottom Sheet directly ported from Liquid GlassAGSL-master.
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
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop? = null,
    showDragHandle: Boolean = true,
    @Suppress("UNUSED_PARAMETER") anchorBounds: Rect? = null,
    overlay: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var isDismissing by remember { mutableStateOf(false) }
    var dismissTrigger by remember { mutableStateOf(0) }
    val swipeOffset = remember { Animatable(0f) }

    val targetVisible = visible && !isDismissing
    val transition = updateTransition(targetState = targetVisible, label = "bottomSheet")

    val scrimAlpha by transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) tween(220) else tween(180)
        },
        label = "scrimAlpha",
    ) { shown -> if (shown) ModalScrimDim else 0f }

    val slideOffset by transition.animateFloat(
        transitionSpec = {
            when {
                false isTransitioningTo true -> spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
                true isTransitioningTo false -> spring(
                    dampingRatio = 0.9f,
                    stiffness = Spring.StiffnessMedium
                )
                else -> snap()
            }
        },
        label = "slideOffset",
    ) { shown -> if (shown) 0f else 1f }

    val sheetScaleY by transition.animateFloat(
        transitionSpec = {
            when {
                false isTransitioningTo true -> ModalSquishEnterSpring
                true isTransitioningTo false -> tween(160)
                else -> snap()
            }
        },
        label = "scaleY",
    ) { shown -> if (shown) 1f else 0.88f }

    val contentAlpha by transition.animateFloat(
        transitionSpec = { tween(180) },
        label = "contentAlpha",
    ) { shown -> if (shown) 1f else 0f }

    // When dismiss transition finishes, notify caller and reset state
    LaunchedEffect(transition.currentState, transition.isRunning, isDismissing) {
        if (isDismissing && !transition.currentState && !transition.isRunning) {
            isDismissing = false
            swipeOffset.snapTo(0f)
            onDismissRequest()
        }
    }

    // Dismiss trigger listener
    LaunchedEffect(dismissTrigger) {
        if (dismissTrigger == 0) return@LaunchedEffect
        if (!isDismissing) {
            isDismissing = true
        }
    }

    val animateDismiss: () -> Unit = remember {
        {
            dismissTrigger++
        }
    }

    val shouldRender = visible || transition.currentState || transition.isRunning || isDismissing || scrimAlpha > 0f
    if (!shouldRender) return

    DisposableEffect(shouldRender) {
        ThemeState.registerDialog()
        onDispose {
            ThemeState.unregisterDialog()
        }
    }

    BackHandler(enabled = true, onBack = animateDismiss)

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

    val currentLocalBackdrop = LocalBackdrop.current
    val liquidFromLocal = LocalLiquidGlassBackdrop.current
    val effectiveLiquidGlassBackdrop = liquidBackdrop
        ?: if (backdrop !== currentLocalBackdrop) {
            remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
        } else {
            liquidFromLocal ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
        }
    val resolvedSurfaceTint = containerColor ?: modalSurfaceTint()

    CompositionLocalProvider(LocalLiquidDialogDismiss provides animateDismiss) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(999f)
                .imePadding()
        ) {
            val screenHeight = maxHeight
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val safeTop = statusBarTop + topGap
            val availableHeight = (screenHeight - safeTop).coerceAtLeast(280.dp)

            // 1. Outside dimming backdrop scrim with tap-to-dismiss
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = animateDismiss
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

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sheetHeightModifier)
                        .graphicsLayer {
                            val offsetY = slideOffset * size.height
                            translationY = offsetY + swipeOffset.value
                            scaleX = 1f
                            scaleY = sheetScaleY
                            alpha = contentAlpha
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { /* consume click inside sheet */ }
                        )
                ) {
                    // Glass Shader Background Layer
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawLiquidGlass(
                                backdrop = effectiveLiquidGlassBackdrop,
                                shape = { sheetShape },
                                effects = modalGlassEffects(density),
                                specular = { LiquidSpecular.Default },
                                depthShadow = {
                                    LiquidDepthShadow(
                                        radius = 28.dp,
                                        offset = DpOffset(0.dp, (-6).dp),
                                        color = Color.Black.copy(alpha = if (isDark) 0.50f else 0.20f)
                                    )
                                },
                                nestedGlassSource = null,
                                onDrawSurface = {
                                    drawRect(resolvedSurfaceTint)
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
                        // Top drag-handle capsule pill area with swipe gesture tracking
                        if (showDragHandle) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(animateDismiss) {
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
                                    .padding(horizontal = 24.dp)
                                    .padding(top = if (showDragHandle) 2.dp else 12.dp, bottom = 12.dp),
                                textAlign = TextAlign.Center
                            )
                        }

                        CompositionLocalProvider(
                            LocalBackdrop provides backdrop,
                            LocalLiquidGlassBackdrop provides effectiveLiquidGlassBackdrop,
                            LocalParentGlassLayer provides null
                        ) {
                            val contentModifier = if (dialogHeight != null) {
                                Modifier.fillMaxWidth().weight(1f)
                            } else {
                                Modifier.fillMaxWidth().wrapContentHeight()
                            }
                            Box(modifier = contentModifier) {
                                content()
                            }
                        }
                    }
                }
            }

            // Overlay rendered at root container for dropdowns, popups, pickers
            CompositionLocalProvider(
                LocalBackdrop provides backdrop,
                LocalLiquidGlassBackdrop provides effectiveLiquidGlassBackdrop,
                LocalParentGlassLayer provides null
            ) {
                overlay()
            }
        }
    }
}
