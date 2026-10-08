package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidDefaultTintAlpha
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlassTint
import com.anish18.classflow.core.designsystem.glass.agsl.effects.LiquidAdaptiveTuning
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidPressRipple
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

private val DefaultButtonShape: () -> Shape = { LiquidCapsule() }
private val DefaultButtonSpecular: (() -> LiquidSpecular?) = { LiquidSpecular.Default }
private val DefaultButtonDepthShadow: (() -> LiquidDepthShadow?) = { LiquidDepthShadow.Default }
private val DefaultButtonContentPadding = PaddingValues(horizontal = 16.dp)
private val DefaultButtonArrangement =
    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)

/**
 * Capsule-shaped glass button with press ripple, scale feedback, and optional tint.
 *
 * @param onClick Click handler.
 * @param backdrop Source sampled through the glass.
 * @param isInteractive When false, disables press animations.
 * @param adaptiveLuminance When true, blur/brightness follow [luminance].
 * @param blurRadius Backdrop blur radius. With adaptive luminance, this is the base
 *   radius scaled by [adaptiveTuning] — it is not ignored.
 * @param height Fixed row height, or `null` to let [modifier] / content drive size.
 * @param tint Optional color overlay blended onto the glass surface.
 * @param tintAlpha Overlay alpha for [tint] (default keeps colored glass see-through).
 * @param surfaceColor Optional solid fill drawn on the glass surface.
 * @param adaptiveTuning Caps / scales when [adaptiveLuminance] is true.
 * @param shape Glass outline, capsule by default.
 * @param refractionHeight Thickness of the refracting edge band.
 * @param refractionAmount How far the edge band bends the backdrop.
 * @param effects Replaces the built-in effect stack entirely when non-null.
 * @param specular / @param depthShadow / @param depthInset Pass `null` to disable a layer.
 * @param nestedGlassSource Layer this button contributes to for nested glass.
 * @param pressLift Extra scale-up applied while pressed.
 * @param contentPadding Padding around [content].
 * @param onDrawSurface Extra surface drawing, applied after tint and [surfaceColor].
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier = Modifier,
    isInteractive: Boolean = true,
    adaptiveLuminance: Boolean = false,
    luminance: () -> Float = { 0.5f },
    blurRadius: Dp = 8.dp,
    height: Dp? = 48.dp,
    tint: Color = Color.Unspecified,
    tintAlpha: Float = LiquidDefaultTintAlpha,
    surfaceColor: Color = Color.Unspecified,
    adaptiveTuning: LiquidAdaptiveTuning = LiquidAdaptiveTuning.Standard,
    shape: () -> Shape = DefaultButtonShape,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 24.dp,
    brightness: Float = 0f,
    saturation: Float = 1.5f,
    chromaticAberration: Float = 0f,
    depthEffect: Boolean = false,
    useVibrancy: Boolean = true,
    effects: (LiquidGlassEffectProvider.(luminance: Float) -> Unit)? = null,
    specular: (() -> LiquidSpecular?)? = DefaultButtonSpecular,
    depthShadow: (() -> LiquidDepthShadow?)? = DefaultButtonDepthShadow,
    depthInset: (() -> LiquidDepthInset?)? = null,
    nestedGlassSource: LiquidGlassLayer? = null,
    pressLift: Dp = 4.dp,
    contentPadding: PaddingValues = DefaultButtonContentPadding,
    horizontalArrangement: Arrangement.Horizontal = DefaultButtonArrangement,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    onDrawSurface: (DrawScope.() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val density = LocalDensity.current
    val pressLiftPx = with(density) { pressLift.toPx() }
    val animationScope = rememberCoroutineScope()
    val interactiveLiquidSpecular = remember(animationScope, isInteractive) {
        if (isInteractive) LiquidPressRipple(animationScope = animationScope) else null
    }

    Row(
        modifier
            .drawLiquidGlass(
                backdrop = backdrop,
                shape = shape,
                effects = {
                    val currentLuminance = luminance()
                    if (effects != null) {
                        effects(currentLuminance)
                    } else {
                        applyLiquidGlassEffects(
                            density = density,
                            adaptiveLuminance = adaptiveLuminance,
                            luminance = currentLuminance,
                            blurRadiusPx = with(density) { blurRadius.toPx() },
                            refractionHeightPx = with(density) { refractionHeight.toPx() },
                            refractionAmountPx = with(density) { refractionAmount.toPx() },
                            brightness = brightness,
                            saturation = saturation,
                            depthEffect = depthEffect,
                            chromaticAberration = chromaticAberration,
                            useVibrancy = useVibrancy,
                            adaptiveTuning = adaptiveTuning,
                        )
                    }
                },
                specular = specular,
                depthShadow = depthShadow,
                depthInset = depthInset,
                nestedGlassSource = nestedGlassSource,
                layerBlock = if (interactiveLiquidSpecular != null) {
                    {
                        val width = size.width
                        val heightPx = size.height
                        val progress = interactiveLiquidSpecular.pressProgress
                        val scale = lerp(1f, 1f + pressLiftPx / size.height, progress)

                        val maxOffset = size.minDimension
                        val initialDerivative = 0.05f
                        val offset = interactiveLiquidSpecular.offset
                        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                        val maxDragScale = pressLiftPx / size.height
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX =
                            scale +
                                maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                                (width / heightPx).fastCoerceAtMost(1f)
                        scaleY =
                            scale +
                                maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                                (heightPx / width).fastCoerceAtMost(1f)
                    }
                } else {
                    null
                },
                onDrawSurface = {
                    drawLiquidGlassTint(tint, tintAlpha)
                    if (surfaceColor.isSpecified) {
                        drawRect(surfaceColor)
                    }
                    onDrawSurface?.invoke(this)
                }
            )
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .then(
                if (interactiveLiquidSpecular != null) {
                    Modifier
                        .then(interactiveLiquidSpecular.modifier)
                        .then(interactiveLiquidSpecular.gestureModifier)
                } else {
                    Modifier
                }
            )
            .then(if (height != null) Modifier.height(height) else Modifier)
            .padding(contentPadding),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = verticalAlignment,
        content = content
    )
}
