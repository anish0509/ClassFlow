package com.anish18.classflow.core.designsystem.components

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop

internal fun com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop.asGlassEngineBackdrop(): com.anish18.classflow.core.designsystem.glass.engine.Backdrop =
    object : com.anish18.classflow.core.designsystem.glass.engine.Backdrop {
        override val isCoordinatesDependent: Boolean = this@asGlassEngineBackdrop.isCoordinatesDependent
        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?
        ) {
            with(this@asGlassEngineBackdrop) {
                drawBackdrop(density, coordinates, layerBlock)
            }
        }
    }

@androidx.compose.runtime.Composable
fun fluidGlassEffects(
    material: com.anish18.classflow.core.designsystem.glass.engine.material.GlassMaterial = com.anish18.classflow.core.designsystem.glass.engine.material.LocalGlassMaterial.current,
    isDark: Boolean = com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
): com.anish18.classflow.core.designsystem.glass.engine.BackdropEffectScope.() -> Unit {
    val glassTint = if (isDark) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f)
    return com.anish18.classflow.core.designsystem.glass.engine.material.rememberGlassEffects(
        material.copy(
            tint = glassTint,
            blurRadius = 14.dp,
            refractionHeight = 18.dp,
            refractionAmount = 30.dp,
            depthEffect = true
        )
    )
}
