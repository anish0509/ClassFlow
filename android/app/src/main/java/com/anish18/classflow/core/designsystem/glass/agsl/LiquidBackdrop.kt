package com.anish18.classflow.core.designsystem.glass.agsl

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density

/**
 * A pixel source sampled by glass surfaces through [drawLiquidGlass].
 *
 * Implementations capture content behind or around a glass panel — for example a
 * [com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidGlassLayer] that records a composable subtree,
 * or a [com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidCanvasSource] that draws procedurally.
 *
 * @see com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
 */
interface LiquidGlassBackdrop {

    /**
     * Whether drawing this source requires live [androidx.compose.ui.layout.LayoutCoordinates].
     *
     * Layer-backed sources return `true`; canvas and empty sources return `false`.
     */
    val isCoordinatesDependent: Boolean

    /**
     * Reads mutable state that affects sampling output.
     *
     * Glass draw nodes call this during observation so surfaces redraw once layer-backed
     * sources become positioned.
     */
    fun readSamplingState() {}

    /**
     * Draws the source content that will be refracted through a glass surface.
     *
     * @param density Current draw density.
     * @param coordinates Target glass coordinates, or `null` when not yet positioned.
     * @param layerBlock Optional inverse transform applied before sampling (e.g. press scale).
     */
    fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)? = null
    )
}
