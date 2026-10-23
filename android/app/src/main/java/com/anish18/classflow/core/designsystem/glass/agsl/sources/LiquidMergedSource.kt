package com.anish18.classflow.core.designsystem.glass.agsl.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop

/** Combines two backdrop sources into one draw call. */
@Composable
fun rememberLiquidMergedSource(
    backdrop1: LiquidGlassBackdrop,
    backdrop2: LiquidGlassBackdrop
): LiquidGlassBackdrop {
    return remember(backdrop1, backdrop2) {
        Combined2Backdrops(backdrop1, backdrop2)
    }
}

/** Combines three backdrop sources into one draw call. */
@Composable
fun rememberLiquidMergedSource(
    backdrop1: LiquidGlassBackdrop,
    backdrop2: LiquidGlassBackdrop,
    backdrop3: LiquidGlassBackdrop
): LiquidGlassBackdrop {
    return remember(backdrop1, backdrop2, backdrop3) {
        Combined3Backdrops(backdrop1, backdrop2, backdrop3)
    }
}

/** Combines any number of backdrop sources into one draw call. */
@Composable
fun rememberLiquidMergedSource(vararg sources: LiquidGlassBackdrop): LiquidGlassBackdrop {
    return remember(*sources) {
        LiquidMergedSources(*sources)
    }
}

@Immutable
private class Combined2Backdrops(
    val backdrop1: LiquidGlassBackdrop,
    val backdrop2: LiquidGlassBackdrop
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean =
        backdrop1.isCoordinatesDependent || backdrop2.isCoordinatesDependent

    override fun readSamplingState() {
        backdrop1.readSamplingState()
        backdrop2.readSamplingState()
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        with(backdrop1) { drawLiquidGlass(density, coordinates, layerBlock) }
        with(backdrop2) { drawLiquidGlass(density, coordinates, layerBlock) }
    }
}

@Immutable
private class Combined3Backdrops(
    val backdrop1: LiquidGlassBackdrop,
    val backdrop2: LiquidGlassBackdrop,
    val backdrop3: LiquidGlassBackdrop
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean =
        backdrop1.isCoordinatesDependent ||
                backdrop2.isCoordinatesDependent ||
                backdrop3.isCoordinatesDependent

    override fun readSamplingState() {
        backdrop1.readSamplingState()
        backdrop2.readSamplingState()
        backdrop3.readSamplingState()
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        with(backdrop1) { drawLiquidGlass(density, coordinates, layerBlock) }
        with(backdrop2) { drawLiquidGlass(density, coordinates, layerBlock) }
        with(backdrop3) { drawLiquidGlass(density, coordinates, layerBlock) }
    }
}

@Immutable
private class LiquidMergedSources(
    vararg val sources: LiquidGlassBackdrop
) : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean =
        sources.any { it.isCoordinatesDependent }

    override fun readSamplingState() {
        sources.forEach { it.readSamplingState() }
    }

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        sources.forEach { source ->
            with(source) { drawLiquidGlass(density, coordinates, layerBlock) }
        }
    }
}
