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
 * Remembers a backdrop that draws procedurally via [onDraw] each time it is sampled.
 *
 * Useful for solid fills, gradients, or custom canvas content without a layer capture.
 */
@Composable
fun rememberLiquidCanvasSource(
    onDraw: DrawScope.() -> Unit
): LiquidGlassBackdrop {
    return remember(onDraw) {
        LiquidCanvasSource(onDraw)
    }
}

@Immutable
private class LiquidCanvasSource(
    val onDraw: DrawScope.() -> Unit
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        onDraw()
    }
}
