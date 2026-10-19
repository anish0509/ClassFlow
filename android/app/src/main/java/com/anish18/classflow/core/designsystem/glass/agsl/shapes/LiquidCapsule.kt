package com.anish18.classflow.core.designsystem.glass.agsl.shapes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Stadium / capsule shape — a rounded rectangle whose corner radius equals half the
 * shorter side.
 */
@Immutable
class LiquidCapsule(
    override val style: LiquidRoundedCornerStyle = LiquidRoundedCornerStyle.Continuous
) : LiquidRoundedRectangularShape {

    override fun corners(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): LiquidRoundedRectangularShape.Corners {
        val radius = size.minDimension * 0.5f
        return LiquidRoundedRectangularShape.Corners(
            topLeft = radius,
            topRight = radius,
            bottomRight = radius,
            bottomLeft = radius
        )
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = size.minDimension * 0.5f
        return liquidRoundedRectangleOutline(
            size = size,
            radius = radius,
            style = style
        )
    }

    override fun copy(style: LiquidRoundedCornerStyle) =
        LiquidCapsule(style = style)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidCapsule) return false

        if (style != other.style) return false

        return true
    }

    override fun hashCode(): Int {
        return style.hashCode()
    }

    override fun toString(): String {
        return "LiquidCapsule(style=$style)"
    }
}
