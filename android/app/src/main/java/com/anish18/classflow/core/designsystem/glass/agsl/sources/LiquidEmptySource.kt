package com.anish18.classflow.core.designsystem.glass.agsl.sources

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop

/** Returns a backdrop that draws nothing — a transparent sample. */
@Stable
fun emptyLiquidGlassSource(): LiquidGlassBackdrop = LiquidEmptySource

@Immutable
internal object LiquidEmptySource : LiquidGlassBackdrop {

    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawLiquidGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
    }
}
