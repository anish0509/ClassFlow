package com.anish18.classflow.core.designsystem.glass.engine

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.LayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.engine.highlight.HighlightElement
import com.anish18.classflow.core.designsystem.glass.engine.internal.GlassNodeState
import com.anish18.classflow.core.designsystem.glass.engine.internal.ShapeProvider
import com.anish18.classflow.core.designsystem.glass.engine.shadow.InnerShadow
import com.anish18.classflow.core.designsystem.glass.engine.shadow.InnerShadowElement
import com.anish18.classflow.core.designsystem.glass.engine.shadow.Shadow
import com.anish18.classflow.core.designsystem.glass.engine.shadow.ShadowElement

private val CompatDefaultHighlight: () -> Highlight? = { Highlight.Default }
private val CompatDefaultShadow: () -> Shadow? = { Shadow.Default }
private val CompatDefaultOnDrawBackdrop: DrawScope.(DrawScope.() -> Unit) -> Unit = { it() }

/**
 * Non-composable backdrop-only draw modifier backed directly by [GlassSurfaceElement].
 */
public fun Modifier.drawPlainBackdrop(
    backdrop: Backdrop,
    shape: () -> Shape,
    effects: BackdropEffectScope.() -> Unit,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    onDrawBehind: (DrawScope.() -> Unit)? = null,
    onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit = CompatDefaultOnDrawBackdrop,
    onDrawSurface: (DrawScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null
): Modifier {
    val shapeProvider = ShapeProvider(shape)
    val nodeState = GlassNodeState()
    return this
        .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
        .then(
            GlassSurfaceElement(
                backdrop = backdrop,
                shapeProvider = shapeProvider,
                effects = effects,
                nodeState = nodeState,
                layerBlock = layerBlock,
                exportedBackdrop = exportedBackdrop,
                onDrawBehind = onDrawBehind,
                onDrawBackdrop = onDrawBackdrop,
                onDrawSurface = onDrawSurface,
                onDrawFront = onDrawFront,
                interaction = null
            )
        )
}

/**
 * Non-composable full glass modifier backed directly by [GlassSurfaceElement].
 */
public fun Modifier.drawBackdrop(
    backdrop: Backdrop,
    shape: () -> Shape,
    effects: BackdropEffectScope.() -> Unit,
    highlight: (() -> Highlight?)? = CompatDefaultHighlight,
    shadow: (() -> Shadow?)? = CompatDefaultShadow,
    innerShadow: (() -> InnerShadow?)? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    onDrawBehind: (DrawScope.() -> Unit)? = null,
    onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit = CompatDefaultOnDrawBackdrop,
    onDrawSurface: (DrawScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null
): Modifier {
    val shapeProvider = ShapeProvider(shape)
    val nodeState = GlassNodeState()
    return this
        .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
        .then(if (innerShadow != null) InnerShadowElement(shapeProvider, innerShadow, nodeState) else Modifier)
        .then(if (shadow != null) ShadowElement(shapeProvider, shadow, nodeState) else Modifier)
        .then(if (highlight != null) HighlightElement(shapeProvider, highlight, nodeState) else Modifier)
        .then(
            GlassSurfaceElement(
                backdrop = backdrop,
                shapeProvider = shapeProvider,
                effects = effects,
                nodeState = nodeState,
                layerBlock = layerBlock,
                exportedBackdrop = exportedBackdrop,
                onDrawBehind = onDrawBehind,
                onDrawBackdrop = onDrawBackdrop,
                onDrawSurface = onDrawSurface,
                onDrawFront = onDrawFront,
                interaction = null
            )
        )
}
