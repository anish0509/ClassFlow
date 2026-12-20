package com.anish18.classflow.core.designsystem.glass.engine.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.internal.InverseLayerScope
import com.anish18.classflow.core.designsystem.glass.engine.internal.recordLayer

private val DefaultOnDraw: ContentDrawScope.() -> Unit = { drawContent() }

@Composable
public fun rememberLayerBackdrop(
    graphicsLayer: GraphicsLayer = rememberGraphicsLayer(),
    onDraw: ContentDrawScope.() -> Unit = DefaultOnDraw
): LayerBackdrop = remember(graphicsLayer, onDraw) { LayerBackdrop(graphicsLayer, onDraw) }

@Stable
public class LayerBackdrop internal constructor(
    public val graphicsLayer: GraphicsLayer,
    internal val onDraw: ContentDrawScope.() -> Unit
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    internal var layerCoordinates: LayoutCoordinates? by mutableStateOf(null)

    private var inverseLayerScope: InverseLayerScope? = null

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val coordinates = coordinates ?: return
        val layerCoordinates = layerCoordinates ?: return
        if (!coordinates.isAttached || !layerCoordinates.isAttached) return
        withTransform({
            if (layerBlock != null) {
                with(obtainInverseLayerScope()) { inverseTransform(density, layerBlock) }
            }
            val offset = try {
                layerCoordinates.localPositionOf(coordinates)
            } catch (_: RuntimeException) {
                if (!coordinates.isAttached || !layerCoordinates.isAttached) {
                    androidx.compose.ui.geometry.Offset.Zero
                } else {
                    // Thrown when the two nodes are not in the same layout tree yet. Falling back to
                    // window coordinates keeps the frame usable; it is only wrong under an outer
                    // transform, which resolves on the next layout pass anyway.
                    coordinates.positionInWindow() - layerCoordinates.positionInWindow()
                }
            }
            translate(-offset.x, -offset.y)
        }) {
            drawLayer(graphicsLayer)
        }
    }

    private fun obtainInverseLayerScope(): InverseLayerScope =
        inverseLayerScope?.apply { reset() } ?: InverseLayerScope().also { inverseLayerScope = it }
}

/** Marks this composable's drawing as the content of [backdrop]. */
public fun Modifier.layerBackdrop(
    backdrop: LayerBackdrop,
    captureEnabled: Boolean = true
): Modifier =
    this then LayerBackdropElement(backdrop, captureEnabled)

private class LayerBackdropElement(
    val backdrop: LayerBackdrop,
    val captureEnabled: Boolean = true
) : ModifierNodeElement<LayerBackdropNode>() {

    override fun create(): LayerBackdropNode = LayerBackdropNode(backdrop, captureEnabled)

    override fun update(node: LayerBackdropNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop = backdrop
        }
        node.captureEnabled = captureEnabled
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "layerBackdrop"
        properties["backdrop"] = backdrop
        properties["captureEnabled"] = captureEnabled
    }

    override fun equals(other: Any?): Boolean =
        this === other || (
            other is LayerBackdropElement &&
                backdrop == other.backdrop &&
                captureEnabled == other.captureEnabled
            )

    override fun hashCode(): Int = 31 * backdrop.hashCode() + captureEnabled.hashCode()
}

private class LayerBackdropNode(
    var backdrop: LayerBackdrop,
    var captureEnabled: Boolean = true
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    override fun ContentDrawScope.draw() {
        drawContent()
        if (captureEnabled) {
            recordLayer(backdrop.graphicsLayer, requireDensity()) { backdrop.onDraw(this@draw) }
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            backdrop.layerCoordinates = coordinates
        }
    }

    override fun onDetach() {
        backdrop.layerCoordinates = null
    }
}
