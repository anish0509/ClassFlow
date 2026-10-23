package com.anish18.classflow.core.designsystem.glass.agsl.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop

/**
 * Wraps [backdrop] and intercepts sampling via [onDraw].
 *
 * The lambda receives a `drawLiquidGlass` callback to invoke the inner source — useful
 * for masking, clipping, or compositing multiple glass layers (e.g. slider track + thumb).
 */
@Composable
fun rememberLiquidWrappedSource(
    backdrop: LiquidGlassBackdrop,
    onDraw: DrawScope.(drawLiquidGlass: DrawScope.() -> Unit) -> Unit
): LiquidGlassBackdrop {
    return remember(backdrop, onDraw) {
        LiquidWrappedSource(backdrop, onDraw)
    }
}

@Immutable
private class LiquidWrappedSource(
    val backdrop: LiquidGlassBackdrop,
    val onDraw: DrawScope.(drawLiquidGlass: DrawScope.() -> Unit) -> Unit
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean = backdrop.isCoordinatesDependent

    override fun readSamplingState() {
        backdrop.readSamplingState()
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        onDraw { with(backdrop) { drawLiquidGlass(density, coordinates, layerBlock) } }
    }
}
