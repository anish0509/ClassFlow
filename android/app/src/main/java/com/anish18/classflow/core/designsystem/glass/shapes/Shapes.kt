package com.anish18.classflow.core.designsystem.glass.shapes

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

data class CornerRadii(
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float
)

abstract class RoundedRectangularShape : Shape {
    abstract fun corners(size: Size, layoutDirection: LayoutDirection, density: Density): CornerRadii

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val (tl, tr, br, bl) = corners(size, layoutDirection, density)
        val roundRect = RoundRect(
            left = 0f,
            top = 0f,
            right = size.width,
            bottom = size.height,
            topLeftCornerRadius = CornerRadius(tl, tl),
            topRightCornerRadius = CornerRadius(tr, tr),
            bottomRightCornerRadius = CornerRadius(br, br),
            bottomLeftCornerRadius = CornerRadius(bl, bl)
        )
        return Outline.Rounded(roundRect)
    }
}

class Capsule : RoundedRectangularShape() {
    override fun corners(size: Size, layoutDirection: LayoutDirection, density: Density): CornerRadii {
        val radius = minOf(size.width, size.height) / 2f
        return CornerRadii(radius, radius, radius, radius)
    }
}

class RoundedRectangle(val cornerRadius: Dp) : RoundedRectangularShape() {
    override fun corners(size: Size, layoutDirection: LayoutDirection, density: Density): CornerRadii {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        return CornerRadii(r, r, r, r)
    }
}

class Rectangle : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        return Outline.Rectangle(size.toRect())
    }
}
