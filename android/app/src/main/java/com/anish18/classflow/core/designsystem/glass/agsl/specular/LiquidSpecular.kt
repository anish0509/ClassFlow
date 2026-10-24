package com.anish18.classflow.core.designsystem.glass.agsl.specular

import androidx.annotation.FloatRange
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Specular edge highlight applied around a glass shape.
 *
 * @param width Stroke width of the highlight band.
 * @param blurRadius Gaussian blur applied to the highlight stroke.
 * @param alpha Opacity multiplier for the highlight layer.
 * @param style Shader or paint style used to render the highlight.
 */
@Immutable
data class LiquidSpecular(
    val width: Dp = 0.5f.dp,
    val blurRadius: Dp = width / 2f,
    @param:FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val style: LiquidSpecularStyle = LiquidSpecularStyle.Default
) {

    companion object {

        /** Directional AGSL specular with a 45° light angle. */
        @Stable
        val Default: LiquidSpecular = LiquidSpecular()

        /** Soft ambient rim derived from surface normals. */
        @Stable
        val Ambient: LiquidSpecular = LiquidSpecular(style = LiquidSpecularStyle.Ambient)

        /** Simple white stroke without a runtime shader. */
        @Stable
        val Plain: LiquidSpecular = LiquidSpecular(style = LiquidSpecularStyle.Plain)
    }
}
