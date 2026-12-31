package com.anish18.classflow.core.designsystem.glass.agsl.effects

import androidx.annotation.FloatRange
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.ui.util.fastCoerceAtMost
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidIconLensShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidLoupeDomeShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidRectRefractionDispersionShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidRectRefractionShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidShaderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangularShape

/**
 * Rounded-rectangle lens refraction applied to the backdrop sample.
 *
 * Requires a [com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangularShape] or
 * [androidx.compose.foundation.shape.CornerBasedShape] clip shape.
 *
 * @param refractionHeight Height of the curved refraction zone at the shape edge.
 * @param refractionAmount Horizontal displacement strength at the edge.
 * @param depthEffect When true, refraction follows surface normals for a deeper lens look.
 * @param chromaticAberration Signed RGB dispersion in `[-1, 1]`; splits RGB channels when non-zero.
 */
fun LiquidGlassEffectProvider.liquidLens(
    @FloatRange(from = 0.0) refractionHeight: Float,
    @FloatRange(from = 0.0) refractionAmount: Float,
    depthEffect: Boolean = false,
    @FloatRange(from = -1.0, to = 1.0) chromaticAberration: Float = 0f,
    fitToShape: Boolean = true,
    @FloatRange(from = 0.25, to = 1.0) backdropScale: Float = 1f,
    outwardLens: Boolean = false,
) {
    if (!isAGSLShaderSupported()) return
    if (refractionHeight <= 0f || refractionAmount <= 0f) return
    if (!size.isSpecified) return

    if (padding > 0f) {
        padding = (padding - refractionHeight).fastCoerceAtLeast(0f)
    }

    val cornerRadii = cornerRadii ?: return
    val useDispersion = kotlin.math.abs(chromaticAberration) > 0.001f
    val shader =
        if (!useDispersion) {
            obtainAGSLShader(
                "Refraction",
                LiquidRectRefractionShader
            )
        } else {
            obtainAGSLShader(
                "RefractionWithDispersion",
                LiquidRectRefractionDispersionShader
            )
        }
    shader.apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", cornerRadii)
        setFloatUniform("refractionHeight", refractionHeight)
        setFloatUniform("refractionAmount", if (outwardLens) refractionAmount else -refractionAmount)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("fitToShape", if (fitToShape) 1f else 0f)
        setFloatUniform("backdropScale", backdropScale.coerceIn(0.25f, 1f))
        if (useDispersion) {
            setFloatUniform("chromaticAberration", chromaticAberration)
        }
    }
    val effect = LiquidShaderEffect(shader, "content") ?: return
    effect(effect)
}

/**
 * Finite-slope meniscus lens (`pow(t, 2.2)`) tuned specifically for refracting isolated
 * active tab glyphs inside the floating loupe without infinite-slope edge tearing.
 */
fun LiquidGlassEffectProvider.liquidIconLens(
    @FloatRange(from = 0.0) refractionHeight: Float,
    @FloatRange(from = 0.0) refractionAmount: Float,
    isLightTheme: Boolean = false,
) {
    if (!isAGSLShaderSupported()) return
    if (refractionHeight <= 0f || refractionAmount <= 0f) return
    if (!size.isSpecified) return
    val radii = cornerRadii ?: return
    val shader = obtainAGSLShader("LiquidIconLens", LiquidIconLensShader).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", radii)
        setFloatUniform("refractionHeight", refractionHeight)
        setFloatUniform("refractionAmount", refractionAmount)
        setFloatUniform("isLight", if (isLightTheme) 1f else 0f)
    }
    LiquidShaderEffect(shader, "content")?.let { effect(it) }
}

/**
 * Single-pass thick-glass plano-convex loupe dome shader matching iOS 27.2's
 * Liquid Glass tab bar indicator: curved bow-tie overhang refraction, jet-black
 * overhang cavities, 3D corner bevel trough, razor-thin outer contact line,
 * crisp specular glass shell rim, inner bar crease caustic, and subtle real RGB
 * optical dispersion along the lens meniscus.
 */
fun LiquidGlassEffectProvider.liquidLoupeDome(
    @FloatRange(from = 0.0, to = 1.0) pressProgress: Float,
    isLightTheme: Boolean,
    densityPx: Float,
) {
    if (!isAGSLShaderSupported()) return
    if (!size.isSpecified) return
    val radii = cornerRadii ?: return
    val shader = obtainAGSLShader("LiquidLoupeDome", LiquidLoupeDomeShader).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", radii)
        setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        setFloatUniform("isLight", if (isLightTheme) 1f else 0f)
        setFloatUniform("densityPx", densityPx.coerceAtLeast(1f))
    }
    LiquidShaderEffect(shader, "content")?.let { effect(it) }
}

internal val LiquidGlassEffectProvider.cornerRadii: FloatArray?
    get() {
        if (!size.isSpecified) return null
        return when (val shape = shape) {
        is LiquidRoundedRectangularShape -> {
            val corners = shape.corners(size, layoutDirection, this)
            floatArrayOf(
                corners.topLeft,
                corners.topRight,
                corners.bottomRight,
                corners.bottomLeft
            )
        }

        is AbsoluteRoundedCornerShape -> {
            val size = size
            val maxRadius = size.minDimension / 2f
            val topLeft = shape.topStart.toPx(size, this)
            val topRight = shape.topEnd.toPx(size, this)
            val bottomRight = shape.bottomEnd.toPx(size, this)
            val bottomLeft = shape.bottomStart.toPx(size, this)
            floatArrayOf(
                topLeft.fastCoerceAtMost(maxRadius),
                topRight.fastCoerceAtMost(maxRadius),
                bottomRight.fastCoerceAtMost(maxRadius),
                bottomLeft.fastCoerceAtMost(maxRadius)
            )
        }

        is CornerBasedShape -> {
            val size = size
            val maxRadius = size.minDimension / 2f
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val topLeft =
                if (isLtr) shape.topStart.toPx(size, this)
                else shape.topEnd.toPx(size, this)
            val topRight =
                if (isLtr) shape.topEnd.toPx(size, this)
                else shape.topStart.toPx(size, this)
            val bottomRight =
                if (isLtr) shape.bottomEnd.toPx(size, this)
                else shape.bottomStart.toPx(size, this)
            val bottomLeft =
                if (isLtr) shape.bottomStart.toPx(size, this)
                else shape.bottomEnd.toPx(size, this)
            floatArrayOf(
                topLeft.fastCoerceAtMost(maxRadius),
                topRight.fastCoerceAtMost(maxRadius),
                bottomRight.fastCoerceAtMost(maxRadius),
                bottomLeft.fastCoerceAtMost(maxRadius)
            )
        }

        else -> null
        }
    }
