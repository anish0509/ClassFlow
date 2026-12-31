package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.internal.BarOrbUnionShader
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidGlassLayer
import kotlin.math.min

/**
 * Renders the floating 4-tab capsule and adjacent `+`/`🔍` action orb as a single
 * continuous AGSL polynomial smooth-union (`smin`) glass silhouette during hold/drag —
 * eliminating any inner seam between bar and orb while leaving rest/menu states untouched.
 *
 * Records directly into [unionLayer.graphicsLayer] inside a single draw pass that reads
 * [pressProgress], guaranteeing fresh output both on screen and for the loupe sampler.
 */
@Composable
fun BarOrbUnionChrome(
    backdrop: LiquidGlassBackdrop,
    unionLayer: LiquidGlassLayer,
    pressProgress: () -> Float,
    orbSize: Dp,
    gap: Dp,
    isLightTheme: Boolean,
    activeTabFraction: () -> Float = { 0.5f },
    modifier: Modifier = Modifier,
) {
    if (!isAGSLShaderSupported() || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val shader = remember { RuntimeShader(BarOrbUnionShader) }
    val density = LocalDensity.current
    val blurPx = with(density) { 2.6.dp.toPx() }
    val orbPx = with(density) { orbSize.toPx() }
    val gapPx = with(density) { gap.toPx() }
    val swellLeftPx = with(density) { 4.5.dp.toPx() }
    val swellRightPx = with(density) { 2.0.dp.toPx() }
    val rimPx = with(density) { 0.90.dp.toPx() }
    val padLeftPx = with(density) { 14.dp.toPx() }
    val padRightPx = with(density) { 8.dp.toPx() }
    val barBaseH = with(density) { 62.dp.toPx() }
    val barSwellH = with(density) { 64.7.dp.toPx() }
    val maxSmoothK = with(density) { 6.2.dp.toPx() }

    val blurEffect = remember(blurPx) {
        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.MIRROR)
    }

    var coordsState by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                coordsState = coords
                if (coords.isAttached) unionLayer.layerCoordinates = coords
            }
            .drawWithContent {
                val p = pressProgress().coerceIn(0f, 1f)
                val t = ((p - 0.02f) / 0.14f).coerceIn(0f, 1f)
                val unionAlpha = t * t * (3f - 2f * t)
                val layerSize = size.toIntSize()
                if (unionAlpha > 0.005f && layerSize.width > 1 && layerSize.height > 1) {
                    val w = size.width
                    val h = size.height
                    val cy = h * 0.5f
                    val barH = lerp(barBaseH, barSwellH, p)
                    val halfBarH = barH * 0.5f
                    val orbR = min(orbPx * 0.5f, h * 0.5f - 1f)
                    val orbCx = w - padRightPx - orbR
                    val barRightRest = w - padRightPx - orbPx - gapPx
                    val barLeft = (padLeftPx - swellLeftPx * p).coerceAtLeast(1f)
                    val barRight = (barRightRest + swellRightPx * p).coerceAtMost(orbCx - orbR - 2f)
                    val smoothK = maxSmoothK * unionAlpha
                    shader.setFloatUniform("size", w, h)
                    shader.setFloatUniform("barRect", barLeft, cy - halfBarH, barRight, cy + halfBarH)
                    shader.setFloatUniform("orbCircle", orbCx, cy, orbR)
                    shader.setFloatUniform("smoothK", smoothK)
                    shader.setFloatUniform("isLight", if (isLightTheme) 1f else 0f)
                    shader.setFloatUniform("holdLift", p)
                    shader.setFloatUniform("rimPx", rimPx)
                    shader.setFloatUniform("densityPx", density.density)
                    unionLayer.graphicsLayer.apply {
                        alpha = unionAlpha
                        clip = false
                        compositingStrategy = LayerCompositingStrategy.Offscreen
                        renderEffect = RenderEffect.createChainEffect(
                            RenderEffect.createRuntimeShaderEffect(shader, "content"),
                            blurEffect
                        ).asComposeRenderEffect()
                        record(layerSize) {
                            val prevDensity = drawContext.density
                            drawContext.density = density
                            try {
                                with(backdrop) {
                                    drawLiquidGlass(
                                        density = density,
                                        coordinates = coordsState,
                                        layerBlock = null
                                    )
                                }
                            } finally {
                                drawContext.density = prevDensity
                            }
                        }
                    }
                    unionLayer.notifyContentRecorded()
                    drawLayer(unionLayer.graphicsLayer)
                } else {
                    unionLayer.graphicsLayer.apply {
                        alpha = 0f
                        renderEffect = null
                        if (layerSize.width > 0 && layerSize.height > 0) {
                            record(layerSize) {}
                        }
                    }
                    unionLayer.notifyContentRecorded()
                }
            }
    )
}
