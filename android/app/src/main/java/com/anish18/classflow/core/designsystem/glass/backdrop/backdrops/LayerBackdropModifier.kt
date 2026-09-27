package com.anish18.classflow.core.designsystem.glass.backdrop.backdrops

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.toIntSize

fun Modifier.layerBackdrop(
    backdrop: LayerBackdrop,
    captureEnabled: Boolean = true
): Modifier =
    this then LayerBackdropElement(backdrop, captureEnabled)

private class LayerBackdropElement(
    val backdrop: LayerBackdrop,
    val captureEnabled: Boolean = true
) : ModifierNodeElement<LayerBackdropNode>() {

    override fun create(): LayerBackdropNode {
        return LayerBackdropNode(backdrop, captureEnabled)
    }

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

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LayerBackdropElement) return false

        if (backdrop != other.backdrop) return false
        if (captureEnabled != other.captureEnabled) return false

        return true
    }

    override fun hashCode(): Int {
        var result = backdrop.hashCode()
        result = 31 * result + captureEnabled.hashCode()
        return result
    }
}

private class LayerBackdropNode(
    var backdrop: LayerBackdrop,
    var captureEnabled: Boolean = true
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    override fun ContentDrawScope.draw() {
        if ((backdrop.layerCoordinates == null || backdrop.layerCoordinates?.isAttached == false) && isAttached) {
            try {
                backdrop.layerCoordinates = requireLayoutCoordinates()
            } catch (_: Exception) {}
        }
        if (captureEnabled) {
            val targetSize = this.size.toIntSize()
            if (targetSize.width > 0 && targetSize.height > 0) {
                backdrop.graphicsLayer.record(targetSize) {
                    val prevDensity = drawContext.density
                    drawContext.density = requireDensity()
                    try {
                        this@draw.drawContent()
                    } finally {
                        drawContext.density = prevDensity
                    }
                }
                drawLayer(backdrop.graphicsLayer)
            } else {
                drawContent()
            }
        } else {
            drawContent()
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            backdrop.layerCoordinates = coordinates
        }
    }

    override fun onDetach() {
        // Retain coordinates so attached sampling surfaces maintain valid geometry across detach/reattach
    }
}
