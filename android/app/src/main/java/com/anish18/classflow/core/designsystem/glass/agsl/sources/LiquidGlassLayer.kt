package com.anish18.classflow.core.designsystem.glass.agsl.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidLayerTransformScope
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported

private val DefaultOnDraw: ContentDrawScope.() -> Unit = { drawContent() }

/**
 * Remembers a layer-backed [LiquidGlassBackdrop] that records composable content via
 * [liquidGlassLayer].
 *
 * Attach the returned layer to background content, then pass it as the [backdrop] argument
 * to glass surfaces that should sample that content.
 *
 * @param graphicsLayer Layer used to capture content; defaults to a remembered layer.
 * @param onDraw Optional draw hook; defaults to [androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawContent].
 */
@Composable
fun rememberLiquidGlassLayer(
    graphicsLayer: GraphicsLayer = rememberGraphicsLayer(),
    onDraw: ContentDrawScope.() -> Unit = DefaultOnDraw
): LiquidGlassLayer {
    return remember(graphicsLayer, onDraw) {
        LiquidGlassLayer(graphicsLayer, onDraw)
    }
}

/**
 * Layer-backed [LiquidGlassBackdrop] created by [rememberLiquidGlassLayer].
 *
 * Content is recorded into [graphicsLayer] by [liquidGlassLayer]. Glass surfaces sample
 * this layer with coordinate-aware offset correction.
 */
@Stable
class LiquidGlassLayer internal constructor(
    val graphicsLayer: GraphicsLayer,
    internal val onDraw: ContentDrawScope.() -> Unit
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean = true

    internal var layerCoordinates: LayoutCoordinates? by mutableStateOf(null)

    private var contentVersion by mutableIntStateOf(0)

    private var inverseLayerScope: LiquidLayerTransformScope? = null

    /**
     * Signals glass surfaces sampling this layer that its content was re-recorded.
     *
     * Below API 33 the renderer can keep showing a stale copy of this layer inside a glass
     * surface's cached layer, so samplers re-record themselves when this changes.
     */
    internal fun notifyContentRecorded() {
        if (isAGSLShaderSupported()) return
        Snapshot.withoutReadObservation { contentVersion++ }
    }

    override fun readSamplingState() {
        layerCoordinates
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        if (!isAGSLShaderSupported()) contentVersion
        val coordinates = coordinates ?: return
        if (!coordinates.isAttached) return
        val layerCoordinates = layerCoordinates
        if (layerCoordinates != null && !layerCoordinates.isAttached) return
        withTransform({
            if (layerBlock != null) {
                with(obtainLiquidLayerTransformScope()) { inverseTransform(density, layerBlock) }
            }
            if (layerCoordinates != null) {
                val offset =
                    try {
                        layerCoordinates.localPositionOf(coordinates)
                    } catch (_: Exception) {
                        if (!coordinates.isAttached || !layerCoordinates.isAttached) {
                            androidx.compose.ui.geometry.Offset.Zero
                        } else {
                            // Fallback when coordinates span disconnected roots; window deltas omit outer transforms.
                            coordinates.positionInWindow() - layerCoordinates.positionInWindow()
                        }
                    }
                translate(-offset.x, -offset.y)
            }
        }) {
            drawLayer(graphicsLayer)
        }
    }

    private fun obtainLiquidLayerTransformScope(): LiquidLayerTransformScope {
        return inverseLayerScope?.apply { reset() }
            ?: LiquidLayerTransformScope().also { inverseLayerScope = it }
    }
}
