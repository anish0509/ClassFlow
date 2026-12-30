package com.anish18.classflow.core.designsystem.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Apple iOS/iPadOS 27 Motion System.
 *
 * Provides centralized, physics-based motion specifications matching Apple's fluid spatial UI:
 * - Tactile spring-based press & release compression
 * - Dynamic selection & indicator tracking
 * - Spatial overlay presentation (Sheets, Menus, Alerts)
 * - Liquid Glass morphing & surface transitions
 * - Screen & navigation spatial flow
 * - Full system Accessibility & Reduced Motion adaptation
 */
@Immutable
data class GlassMotionSpecs(
    // Interactive Springs (Touch feedback)
    val pressScaleSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.75f,
        stiffness = 600f
    ),
    val releaseScaleSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.65f,
        stiffness = 450f
    ),

    // Selection & Indicator Springs
    val selectionSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 420f
    ),
    val selectionDpSpring: AnimationSpec<Dp> = spring(
        dampingRatio = 0.78f,
        stiffness = 420f
    ),

    // Overlays & Sheets (Calibrated for Apple glass Fluid Spatial Physics)
    val sheetEnterSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 240f
    ),
    val sheetExitSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.92f,
        stiffness = 380f
    ),
    val menuExpandSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 400f
    ),
    val menuCollapseSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 550f
    ),

    // Liquid Glass Morphing & Containers
    val glassMorphSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.70f,
        stiffness = 320f
    ),
    val glassMorphDpSpring: AnimationSpec<Dp> = spring(
        dampingRatio = 0.70f,
        stiffness = 320f
    ),

    // Spatial Navigation
    val navigationPushSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 360f
    ),
    val navigationPopSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.95f,
        stiffness = 450f
    ),

    // Material Color & Alpha Transitions
    val colorFadeSpec: AnimationSpec<Color> = tween(
        durationMillis = 200,
        easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    ),
    val alphaFadeSpec: AnimationSpec<Float> = tween(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    ),

    // Reduced Motion Fallback
    val reducedMotionSpec: AnimationSpec<Float> = tween(
        durationMillis = 150,
        easing = LinearEasing
    )
) {
    companion object {
        const val ButtonPressScale = 0.96f
        const val CardPressScale = 0.98f
        const val PillPressScale = 0.95f
        const val IconPressScale = 0.90f
    }
}

val defaultIOS27Motion = GlassMotionSpecs()
val LocalIOS27Motion = staticCompositionLocalOf { defaultIOS27Motion }
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Reusable iOS Tactile Press Modifier.
 *
 * Implements Apple's subtle physical feedback:
 * 1. Idle -> scale 1.0f
 * 2. Pressed -> compresses smoothly to [targetScale] with slight alpha reduction
 * 3. Released -> springs back with physical elasticity
 *
 * Automatically respects [LocalReducedMotion] by suppressing scale bounce.
 */
fun Modifier.iosPressEffect(
    targetScale: Float = GlassMotionSpecs.ButtonPressScale,
    targetAlpha: Float = 0.88f,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    if (!enabled) return@composed this

    val reducedMotion = LocalReducedMotion.current
    val internalSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by internalSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) targetScale else 1f,
        animationSpec = if (isPressed) {
            ClassFlowGlassTheme.motion.pressScaleSpring
        } else {
            ClassFlowGlassTheme.motion.releaseScaleSpring
        },
        label = "iosPressScale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isPressed) targetAlpha else 1f,
        animationSpec = if (reducedMotion) {
            ClassFlowGlassTheme.motion.reducedMotionSpec
        } else {
            ClassFlowGlassTheme.motion.alphaFadeSpec
        },
        label = "iosPressAlpha"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}
