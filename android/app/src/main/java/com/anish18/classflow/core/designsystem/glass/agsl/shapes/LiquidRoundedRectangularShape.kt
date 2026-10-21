package com.anish18.classflow.core.designsystem.glass.agsl.shapes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Rounded-rectangular [androidx.compose.ui.graphics.Shape] with per-corner radius support.
 *
 * Required by [com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens] for correct edge refraction.
 */
@Immutable
sealed interface LiquidRoundedRectangularShape : Shape {

    val style: LiquidRoundedCornerStyle?
        get() = null

    fun corners(size: Size, layoutDirection: LayoutDirection, density: Density): Corners

    fun copy(style: LiquidRoundedCornerStyle): LiquidRoundedRectangularShape

    data class Corners(
        val topLeft: Float,
        val topRight: Float,
        val bottomRight: Float,
        val bottomLeft: Float
    )
}
