package com.anish18.classflow.core.designsystem.glass.agsl.shapes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceIn

/**
 * Rounded rectangle shape with a uniform [cornerRadius].
 *
 * @param cornerRadius Corner radius applied to all four corners.
 * @param style Corner interpolation style ([LiquidRoundedCornerStyle.Continuous] by default).
 */
@Immutable
class LiquidRoundedRectangle(
    val cornerRadius: Dp,
    override val style: LiquidRoundedCornerStyle = LiquidRoundedCornerStyle.Continuous
) : LiquidRoundedRectangularShape {

    override fun corners(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): LiquidRoundedRectangularShape.Corners {
        val radius = with(density) { cornerRadius.toPx() }.fastCoerceIn(0f, size.minDimension * 0.5f)
        return LiquidRoundedRectangularShape.Corners(
            topLeft = radius,
            topRight = radius,
            bottomRight = radius,
            bottomLeft = radius
        )
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { cornerRadius.toPx() }.fastCoerceIn(0f, size.minDimension * 0.5f)
        return liquidRoundedRectangleOutline(
            size = size,
            radius = radius,
            style = style
        )
    }

    override fun copy(style: LiquidRoundedCornerStyle) =
        LiquidRoundedRectangle(
            cornerRadius = cornerRadius,
            style = style
        )

    fun copy(
        cornerRadius: Dp = this.cornerRadius,
        style: LiquidRoundedCornerStyle = this.style
    ) =
        LiquidRoundedRectangle(
            cornerRadius = cornerRadius,
            style = style
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidRoundedRectangle) return false

        if (cornerRadius != other.cornerRadius) return false
        if (style != other.style) return false

        return true
    }

    override fun hashCode(): Int {
        var result = cornerRadius.hashCode()
        result = 31 * result + style.hashCode()
        return result
    }

    override fun toString(): String {
        return "LiquidRoundedRectangle(cornerRadius=$cornerRadius, style=$style)"
    }
}
