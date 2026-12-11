package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedCornerStyle
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val MenuOpenSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 310f)
private val MenuCloseSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 460f)
private val MenuMinWidth = 190.dp
private val MenuMaxWidth = 280.dp
private val MenuAnchorOverlap = 4.dp
private val MenuOutsideAnchorGap = 6.dp
private val MenuScreenMargin = 16.dp
private val MenuItemMinHeight = 46.dp
private val MenuItemHorizontalPadding = 18.dp
private val DefaultMenuItemTextStyle = TextStyle(fontSize = 16.sp)

private data class LiquidMenuRevealState(
    val morph: Float,
    val closing: Boolean
)

private val LocalLiquidMenuRevealState = compositionLocalOf<LiquidMenuRevealState?> { null }

/**
 * Staggers a menu row's reveal with smooth fade, scale, and slight upward settle synced to the
 * single morphing Liquid Glass container.
 */
fun Modifier.liquidMenuItemReveal(index: Int): Modifier = composed {
    val revealState = LocalLiquidMenuRevealState.current ?: return@composed this
    val m = revealState.morph.coerceIn(0f, 1f)
    val progress = if (revealState.closing) {
        val stagger = (index.coerceAtMost(6)) * 0.03f
        ((m - 0.30f - stagger) / 0.42f).coerceIn(0f, 1f)
    } else {
        val start = 0.14f + (index.coerceAtMost(6)) * 0.045f
        ((m - start) / 0.44f).coerceIn(0f, 1f)
    }
    val density = LocalDensity.current
    this.graphicsLayer {
        alpha = progress
        val s = lerp(0.90f, 1f, progress)
        scaleX = s
        scaleY = s
        translationY = with(density) { lerp(-8f, 0f, progress).dp.toPx() }
    }
}

/**
 * In-window overlay host controller so [LiquidGlassMenu] renders inside the main Activity
 * window and samples live [LiquidGlassBackdrop] layers (cards, timelines, wallpaper) instead
 * of failing to blur behind a separate Dialog window.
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
    modifier: Modifier = Modifier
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
    this.onGloballyPositioned { coordinates -> onBoundsChanged(coordinates.boundsInWindow()) }

/**
 * iOS Liquid Glass popup menu that springs smoothly from [anchorBounds] with GPU-accelerated
 * transform scaling and live frosted refraction.
 */
@Composable
fun LiquidGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    cornerRadius: Dp = 28.dp,
    openOutsideAnchor: Boolean = false,
    anchorCornerRadius: Dp? = null,
    anchorSurfaceColor: Color = Color.Unspecified,
    anchorBorderColor: Color = Color.Unspecified,
    anchorContent: (@Composable (morph: Float) -> Unit)? = null,
    onOriginVisibilityChanged: ((hidden: Boolean) -> Unit)? = null,
    onCollapseFinished: (() -> Unit)? = null,
    hapticOnOpen: Boolean = true,
    surfaceColor: Color = Color.Unspecified,
    scrimColor: Color = Color.Transparent,
    effects: (LiquidGlassEffectProvider.() -> Unit)? = null,
    specular: (() -> LiquidSpecular?)? = { LiquidSpecular.Default },
    content: @Composable ColumnScope.() -> Unit
) {
    if (anchorBounds == Rect.Zero) return

    val transition = updateTransition(expanded, label = "liquidGlassMenu")
    val morph by transition.animateFloat(
        transitionSpec = {
            when {
                initialState == targetState -> snap()
                targetState -> MenuOpenSpring
                else -> MenuCloseSpring
            }
        },
        label = "morph"
    ) { open -> if (open) 1f else 0f }

    val closing = !transition.targetState
    val isAlive = expanded || morph > 0.002f

    var wasAlive by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(expanded, hapticOnOpen) {
        if (expanded && hapticOnOpen) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val menuHost = LocalLiquidMenuHost.current
    val currentView = LocalView.current
    val activeMenuHost = menuHost?.takeIf { it.ownerView === currentView }
    val menuKey = remember { Any() }

    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val latestAnchor by rememberUpdatedState(anchorBounds)
    val latestBackdrop by rememberUpdatedState(backdrop)
    val latestModifier by rememberUpdatedState(modifier)
    val latestWidth by rememberUpdatedState(width)
    val latestCornerRadius by rememberUpdatedState(cornerRadius)
    val latestOpenOutsideAnchor by rememberUpdatedState(openOutsideAnchor)
    val latestAnchorCornerRadius by rememberUpdatedState(anchorCornerRadius)
    val latestAnchorSurfaceColor by rememberUpdatedState(anchorSurfaceColor)
    val latestAnchorBorderColor by rememberUpdatedState(anchorBorderColor)
    val latestAnchorContent by rememberUpdatedState(anchorContent)
    val latestOnOriginVisibilityChanged by rememberUpdatedState(onOriginVisibilityChanged)
    val latestOnCollapseFinished by rememberUpdatedState(onCollapseFinished)
    val latestSurfaceColor by rememberUpdatedState(surfaceColor)
    val latestScrimColor by rememberUpdatedState(scrimColor)
    val latestEffects by rememberUpdatedState(effects)
    val latestSpecular by rememberUpdatedState(specular)
    val latestContent by rememberUpdatedState(content)
    val morphState = rememberUpdatedState(morph)
    val closingState = rememberUpdatedState(closing)

    LaunchedEffect(isAlive, expanded) {
        if (isAlive) {
            wasAlive = true
        } else if (wasAlive && !expanded) {
            wasAlive = false
            latestOnOriginVisibilityChanged?.invoke(false)
            latestOnCollapseFinished?.invoke()
        }
    }

    if (activeMenuHost != null) {
        BackHandler(enabled = expanded) {
            latestOnDismiss()
        }

        DisposableEffect(activeMenuHost, menuKey, isAlive) {
            if (isAlive) {
                activeMenuHost.set(menuKey) {
                    val hostBackdrop = LocalLiquidGlassBackdrop.current
                        ?.takeIf { it !is LiquidEmptySource }
                        ?: latestBackdrop
                    LiquidGlassMenuOverlaySurface(
                        onDismissRequest = latestOnDismiss,
                        anchorBounds = latestAnchor,
                        backdrop = hostBackdrop,
                        morph = morphState.value,
                        closing = closingState.value,
                        modifier = latestModifier,
                        width = latestWidth,
                        cornerRadius = latestCornerRadius,
                        openOutsideAnchor = latestOpenOutsideAnchor,
                        anchorCornerRadius = latestAnchorCornerRadius,
                        anchorSurfaceColor = latestAnchorSurfaceColor,
                        anchorBorderColor = latestAnchorBorderColor,
                        anchorContent = latestAnchorContent,
                        onOriginVisibilityChanged = latestOnOriginVisibilityChanged,
                        surfaceColor = latestSurfaceColor,
                        scrimColor = latestScrimColor,
                        effects = latestEffects,
                        specular = latestSpecular,
                        content = latestContent
                    )
                }
            } else {
                activeMenuHost.remove(menuKey)
            }
            onDispose {
                if (!isAlive) {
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

    if (!isAlive) return

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            dialogWindow?.setDimAmount(0f)
            onDispose {}
        }
        LiquidGlassMenuOverlaySurface(
            onDismissRequest = latestOnDismiss,
            anchorBounds = latestAnchor,
            backdrop = latestBackdrop,
            morph = morphState.value,
            closing = closingState.value,
            modifier = latestModifier,
            width = latestWidth,
            cornerRadius = latestCornerRadius,
            openOutsideAnchor = latestOpenOutsideAnchor,
            anchorCornerRadius = latestAnchorCornerRadius,
            anchorSurfaceColor = latestAnchorSurfaceColor,
            anchorBorderColor = latestAnchorBorderColor,
            anchorContent = latestAnchorContent,
            onOriginVisibilityChanged = latestOnOriginVisibilityChanged,
            surfaceColor = latestSurfaceColor,
            scrimColor = latestScrimColor,
            effects = latestEffects,
            specular = latestSpecular,
            content = latestContent
        )
    }
}

@Composable
private fun LiquidGlassMenuOverlaySurface(
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    backdrop: LiquidGlassBackdrop,
    morph: Float,
    closing: Boolean,
    modifier: Modifier,
    width: Dp?,
    cornerRadius: Dp,
    openOutsideAnchor: Boolean,
    anchorCornerRadius: Dp?,
    anchorSurfaceColor: Color,
    anchorBorderColor: Color,
    anchorContent: (@Composable (morph: Float) -> Unit)?,
    onOriginVisibilityChanged: ((hidden: Boolean) -> Unit)?,
    surfaceColor: Color,
    scrimColor: Color,
    effects: (LiquidGlassEffectProvider.() -> Unit)?,
    specular: (() -> LiquidSpecular?)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val resolvedSurfaceColor =
        if (surfaceColor.isSpecified) surfaceColor
        else if (isLightTheme) Color(0xFFFCFCFF).copy(alpha = 0.54f)
        else Color(0xFF222228).copy(alpha = 0.28f)

    backdrop.readSamplingState()

    var contentHeightPx by remember { mutableIntStateOf(0) }
    var latchedHeightPx by remember { mutableFloatStateOf(0f) }
    var hostOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    if (!closing && contentHeightPx > 0) {
        latchedHeightPx = contentHeightPx.toFloat()
    }

    val shouldHideOrigin = anchorContent != null && contentHeightPx > 0 && morph > 0.001f
    val latestVisibilityCallback by rememberUpdatedState(onOriginVisibilityChanged)
    LaunchedEffect(shouldHideOrigin) {
        latestVisibilityCallback?.invoke(shouldHideOrigin)
    }
    DisposableEffect(Unit) {
        onDispose { latestVisibilityCallback?.invoke(false) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                hostOriginInWindow = coords.positionInWindow()
            }
    ) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        val screenHeightPx = constraints.maxHeight.toFloat()
        val marginPx = with(density) { MenuScreenMargin.toPx() }
        val overlapPx = with(density) { MenuAnchorOverlap.toPx() }
        val gapPx = with(density) { MenuOutsideAnchorGap.toPx() }

        val localAnchor = Rect(
            left = anchorBounds.left - hostOriginInWindow.x,
            top = anchorBounds.top - hostOriginInWindow.y,
            right = anchorBounds.right - hostOriginInWindow.x,
            bottom = anchorBounds.bottom - hostOriginInWindow.y
        )

        val menuWidthPx = with(density) {
            width?.toPx()
                ?: localAnchor.width.coerceIn(MenuMinWidth.toPx(), MenuMaxWidth.toPx())
        }.coerceAtMost(screenWidthPx - marginPx * 2f)

        val measuredHeightPx = if (closing && latchedHeightPx > 0f) {
            latchedHeightPx
        } else {
            contentHeightPx.toFloat()
        }
        val menuHeightPx = measuredHeightPx.coerceAtMost(screenHeightPx - marginPx * 2f)

        val targetX =
            (if (isLtr) localAnchor.right - menuWidthPx else localAnchor.left)
                .coerceIn(marginPx, (screenWidthPx - menuWidthPx - marginPx).coerceAtLeast(marginPx))

        val targetY = if (openOutsideAnchor) {
            val belowY = localAnchor.bottom + gapPx
            val aboveY = localAnchor.top - gapPx - menuHeightPx
            when {
                belowY + menuHeightPx <= screenHeightPx - marginPx -> belowY
                aboveY >= marginPx -> aboveY
                else -> belowY.coerceIn(
                    marginPx,
                    (screenHeightPx - menuHeightPx - marginPx).coerceAtLeast(marginPx)
                )
            }
        } else {
            val canOpenDown = localAnchor.top - overlapPx + menuHeightPx <= screenHeightPx - marginPx
            if (canOpenDown) {
                (localAnchor.top - overlapPx).coerceIn(
                    marginPx,
                    (screenHeightPx - menuHeightPx - marginPx).coerceAtLeast(marginPx)
                )
            } else {
                (localAnchor.bottom + overlapPx - menuHeightPx).coerceIn(
                    marginPx,
                    (screenHeightPx - menuHeightPx - marginPx).coerceAtLeast(marginPx)
                )
            }
        }

        val m = morph.coerceAtLeast(0f)
        val mClamped = m.coerceIn(0f, 1f)
        val anchorW = localAnchor.width.coerceAtLeast(with(density) { 44.dp.toPx() })
        val anchorH = localAnchor.height.coerceAtLeast(with(density) { 24.dp.toPx() })

        // Liquid droplet expansion: height leads slightly while width swells behind,
        // matching the organic hanging-drop feel of iOS / Control Center menus.
        val widthMorph = if (closing) {
            lerp(mClamped * mClamped, mClamped, 0.55f)
        } else {
            if (m > 1f) m else lerp(m * m, m, 0.65f)
        }
        val heightMorph = if (closing) {
            m
        } else {
            if (m > 1f) m else (mClamped * (1f + 0.24f * (1f - mClamped))).coerceAtMost(1.06f)
        }

        val currentWidthPx = if (contentHeightPx == 0) {
            menuWidthPx
        } else {
            lerp(anchorW, menuWidthPx, widthMorph).coerceAtLeast(anchorW * 0.85f)
        }
        val currentHeightPx = if (contentHeightPx == 0) {
            anchorH
        } else {
            lerp(anchorH, menuHeightPx.coerceAtLeast(anchorH), heightMorph).coerceAtLeast(anchorH * 0.85f)
        }
        val currentX = lerp(localAnchor.left, targetX, widthMorph)
        val currentY = lerp(localAnchor.top, targetY, heightMorph.coerceAtMost(1.03f))

        // Keep full stadium capsule radius through early droplet swell, then relax smoothly into cornerRadius.
        val targetCornerPx = with(density) { cornerRadius.toPx() }
        val capsuleRadiusPx = minOf(currentWidthPx, currentHeightPx) / 2f
        val startRadiusPx = anchorCornerRadius?.let { with(density) { it.toPx() } } ?: (anchorH / 2f)
        val relaxT = ((mClamped - 0.34f) / 0.66f).coerceIn(0f, 1f)
        val smoothRelax = relaxT * relaxT * (3f - 2f * relaxT)
        val swellingRadiusPx = maxOf(startRadiusPx, capsuleRadiusPx)
        val currentCornerPx = lerp(swellingRadiusPx, targetCornerPx, smoothRelax)
        val currentCornerDp = with(density) { currentCornerPx.toDp() }.coerceAtLeast(4.dp)

        val glassMix = (mClamped / 0.42f).coerceIn(0f, 1f)
        val hasAnchorAppearance = anchorSurfaceColor.isSpecified || anchorContent != null
        val containerAlpha = when {
            contentHeightPx == 0 -> 0f
            hasAnchorAppearance -> 1f
            closing -> ((mClamped - 0.04f) / 0.34f).coerceIn(0f, 1f)
            else -> (mClamped / 0.14f).coerceIn(0f, 1f)
        }
        val itemsAlpha = if (contentHeightPx == 0) {
            0f
        } else if (closing) {
            ((mClamped - 0.28f) / 0.46f).coerceIn(0f, 1f)
        } else {
            ((mClamped - 0.16f) / 0.48f).coerceIn(0f, 1f)
        }
        val contentProgress = if (closing) {
            ((mClamped - 0.24f) / 0.56f).coerceIn(0f, 1f)
        } else {
            ((mClamped - 0.14f) / 0.54f).coerceIn(0f, 1f)
        }
        val contentScale = lerp(0.76f, 1f, contentProgress)
        val blurStepDp = (((1f - contentProgress) * 4.5f / 1.5f).roundToInt() * 1.5f)
            .coerceIn(0f, 4.5f)
            .dp
        val dropletSheenAlpha = (sin(mClamped * PI).toFloat().coerceAtLeast(0f)) *
            if (isLightTheme) 0.18f else 0.14f

        val dynamicSpecular = remember(isLightTheme, specular, glassMix) {
            if (specular == null) null
            else {
                {
                    specular()?.copy(
                        width = 0.85.dp,
                        blurRadius = 0.35.dp,
                        alpha = (if (isLightTheme) 0.60f else 0.42f) * glassMix
                    )
                }
            }
        }

        val popupShape: () -> Shape = {
            LiquidRoundedRectangle(currentCornerDp, LiquidRoundedCornerStyle.Continuous)
        }

        // Outside-tap dismiss barrier
        Box(
            Modifier
                .fillMaxSize()
                .background(scrimColor.copy(alpha = scrimColor.alpha * mClamped))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismissRequest() })
                }
        )

        Box(
            modifier
                .offset { IntOffset(currentX.roundToInt(), currentY.roundToInt()) }
                .size(
                    width = with(density) { currentWidthPx.toDp() },
                    height = if (contentHeightPx == 0) Dp.Unspecified else with(density) { currentHeightPx.toDp() }
                )
                .graphicsLayer { alpha = containerAlpha }
                .drawLiquidGlass(
                    backdrop = backdrop,
                    shape = popupShape,
                    effects = effects ?: {
                        val minHalfPx = minOf(currentWidthPx, currentHeightPx) * 0.42f
                        val refrHeightPx = with(density) { (14f * mClamped).dp.toPx() }
                            .coerceIn(1f, minHalfPx.coerceAtLeast(1f))
                        val refrAmountPx = with(density) { (24f * mClamped).dp.toPx() }
                            .coerceIn(0f, (minHalfPx * 1.5f).coerceAtLeast(0f))
                        applyLiquidGlassEffects(
                            density = density,
                            adaptiveLuminance = false,
                            luminance = if (isLightTheme) 0.72f else 0.30f,
                            blurRadiusPx = with(density) { 4.8.dp.toPx() },
                            refractionHeightPx = refrHeightPx,
                            refractionAmountPx = refrAmountPx,
                            depthEffect = true,
                            useVibrancy = true
                        )
                    },
                    specular = dynamicSpecular,
                    depthShadow = {
                        LiquidDepthShadow(
                            radius = lerp(0f, 22f, mClamped).dp,
                            offset = DpOffset(0.dp, lerp(0f, 10f, mClamped).dp),
                            color = Color.Black.copy(alpha = lerp(0f, if (isLightTheme) 0.14f else 0.36f, mClamped))
                        )
                    },
                    onDrawSurface = {
                        val activeTint = if (anchorSurfaceColor.isSpecified) {
                            lerpColor(anchorSurfaceColor, resolvedSurfaceColor, glassMix)
                        } else {
                            resolvedSurfaceColor
                        }
                        drawRect(activeTint)
                        if (dropletSheenAlpha > 0.005f) {
                            drawRect(
                                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = dropletSheenAlpha),
                                    0.45f to Color.White.copy(alpha = dropletSheenAlpha * 0.2f),
                                    1.0f to Color.Transparent
                                )
                            )
                        }
                    },
                    onDrawFront = {
                        if (anchorBorderColor.isSpecified && glassMix < 0.99f) {
                            val strokeW = with(density) { 0.75.dp.toPx() }
                            drawRoundRect(
                                color = anchorBorderColor.copy(alpha = anchorBorderColor.alpha * (1f - glassMix)),
                                cornerRadius = CornerRadius(currentCornerPx, currentCornerPx),
                                style = Stroke(width = strokeW)
                            )
                        }
                    }
                )
                .then(
                    if (contentHeightPx > 0) Modifier.clip(popupShape()) else Modifier
                )
                .then(
                    if (closing) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                        .changes
                                        .forEach { it.consume() }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            if (anchorContent != null && contentHeightPx > 0) {
                val anchorFade = if (closing) {
                    ((0.36f - mClamped) / 0.36f).coerceIn(0f, 1f)
                } else {
                    (1f - mClamped / 0.24f).coerceIn(0f, 1f)
                }
                if (anchorFade > 0.005f) {
                    val anchorTopDrift = (localAnchor.top - currentY).coerceAtLeast(0f)
                    Box(
                        modifier = Modifier
                            .align(if (isLtr) Alignment.TopEnd else Alignment.TopStart)
                            .padding(top = with(density) { anchorTopDrift.toDp() })
                            .size(
                                width = with(density) { anchorW.toDp() },
                                height = with(density) { anchorH.toDp() }
                            )
                            .graphicsLayer {
                                alpha = anchorFade
                                val s = lerp(0.90f, 1f, anchorFade)
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        anchorContent(mClamped)
                    }
                }
            }

            CompositionLocalProvider(
                LocalLiquidMenuRevealState provides LiquidMenuRevealState(mClamped, closing)
            ) {
                Column(
                    Modifier
                        .align(if (isLtr) Alignment.TopEnd else Alignment.TopStart)
                        .requiredWidth(with(density) { menuWidthPx.toDp() })
                        .wrapContentHeight(unbounded = true, align = Alignment.Top)
                        .onSizeChanged { contentHeightPx = it.height }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(if (isLtr) 0.85f else 0.15f, 0.12f)
                            scaleX = contentScale
                            scaleY = contentScale
                            alpha = itemsAlpha
                        }
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                blurStepDp > 0.25.dp &&
                                contentHeightPx > 0
                            ) {
                                Modifier.blur(blurStepDp, BlurredEdgeTreatment.Unbounded)
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 8.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Single row for [LiquidGlassMenu].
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
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val resolvedTextColor =
        if (textColor.isSpecified) textColor
        else if (isLightTheme) Color.Black else Color.White
    val resolvedSelectedColor =
        if (selectedColor.isSpecified) selectedColor
        else if (isLightTheme) Color(0xFF007AFF) else Color(0xFF0A84FF)
    val color = when {
        !enabled -> resolvedTextColor.copy(alpha = 0.3f)
        else -> resolvedTextColor
    }

    Row(
        modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button) {
                if (hapticFeedback) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .heightIn(min = MenuItemMinHeight)
            .padding(horizontal = MenuItemHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically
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
            modifier = Modifier.weight(1f)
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
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.10f)
        else Color.White.copy(alpha = 0.12f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(0.5.dp)
            .background(resolvedColor)
    )
}

/** Flush 0.5dp hairline separator between menu options matching iOS / Control Center menus. */
@Composable
fun LiquidGlassMenuHairline(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val resolvedColor =
        if (color.isSpecified) color
        else if (isLightTheme) Color.Black.copy(alpha = 0.06f)
        else Color.White.copy(alpha = 0.08f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(resolvedColor)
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
                join = StrokeJoin.Round
            )
        )
    }
}
