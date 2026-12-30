package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassMenuConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassTriggerConfig

private val MenuOutsideAnchorGap = 6.dp
private val DefaultMenuCornerRadius = 34.dp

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
 * Apple glass Liquid Glass popup menu powered by a dual-lobe Gaussian SDF morph engine,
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
