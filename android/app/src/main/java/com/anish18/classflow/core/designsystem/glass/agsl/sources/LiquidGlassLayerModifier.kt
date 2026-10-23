package com.anish18.classflow.core.designsystem.glass.agsl.sources

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import com.anish18.classflow.core.designsystem.glass.agsl.internal.captureLiquidLayer

/**
 * Records this composable's drawn content into [backdrop] so glass surfaces can sample it.
 *
 * Apply to background layers (images, scroll content, etc.) before drawing glass on top.
 */
fun Modifier.liquidGlassLayer(backdrop: LiquidGlassLayer): Modifier = this then LiquidGlassLayerElement(backdrop)

private class LiquidGlassLayerElement(
    val backdrop: LiquidGlassLayer
) : ModifierNodeElement<LiquidGlassLayerNode>() {

    override fun create(): LiquidGlassLayerNode {
        return LiquidGlassLayerNode(backdrop)
    }

    override fun update(node: LiquidGlassLayerNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop = backdrop
        }
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassLayer"
        properties["backdrop"] = backdrop
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidGlassLayerElement) return false

        if (backdrop != other.backdrop) return false

        return true
    }

    override fun hashCode(): Int {
        return backdrop.hashCode()
    }
}

private class LiquidGlassLayerNode(
    var backdrop: LiquidGlassLayer
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    override fun ContentDrawScope.draw() {
        drawContent()
        captureLiquidLayer(this@LiquidGlassLayerNode, backdrop.graphicsLayer) { backdrop.onDraw(this@draw) }
        backdrop.notifyContentRecorded()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            val wasUnset = backdrop.layerCoordinates == null
            backdrop.layerCoordinates = coordinates
            if (wasUnset) {
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        backdrop.layerCoordinates = null
    }
}
