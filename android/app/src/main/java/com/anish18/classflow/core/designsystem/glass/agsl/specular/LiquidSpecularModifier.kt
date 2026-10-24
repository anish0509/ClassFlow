package com.anish18.classflow.core.designsystem.glass.agsl.specular

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceAtMost
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShaderCacheImpl
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidShapeLayout
import com.anish18.classflow.core.designsystem.glass.agsl.internal.blur
import com.anish18.classflow.core.designsystem.glass.agsl.internal.clipOutline
import com.anish18.classflow.core.designsystem.glass.agsl.internal.setAGSLShader
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported
import com.anish18.classflow.core.designsystem.glass.agsl.isRenderEffectSupported
import kotlin.math.ceil

internal class LiquidSpecularElement(
    val shapeProvider: LiquidShapeLayout,
    val specular: () -> LiquidSpecular?
) : ModifierNodeElement<LiquidSpecularNode>() {

    override fun create(): LiquidSpecularNode {
        return LiquidSpecularNode(shapeProvider, specular)
    }

    override fun update(node: LiquidSpecularNode) {
        node.shapeProvider = shapeProvider
        node.specular = specular
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidSpecular"
        properties["shapeProvider"] = shapeProvider
        properties["specular"] = specular
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidSpecularElement) return false

        if (shapeProvider != other.shapeProvider) return false
        if (specular != other.specular) return false

        return true
    }

    override fun hashCode(): Int {
        var result = shapeProvider.hashCode()
        result = 31 * result + specular.hashCode()
        return result
    }
}

internal class LiquidSpecularNode(
    var shapeProvider: LiquidShapeLayout,
    var specular: () -> LiquidSpecular?
) : DrawModifierNode, Modifier.Node() {

    override val shouldAutoInvalidate: Boolean = false

    private var specularLayer: GraphicsLayer? = null

    private val paint =
        Paint().apply {
            style = PaintingStyle.Stroke
        }
    private var clipPath: Path? = null

    private val agslShaderCache = LiquidShaderCacheImpl()

    private var blurRadius = Float.NaN

    private var recordedSpecular: LiquidSpecular? = null
    private var recordedOutline: Outline? = null
    private var recordedSize = Size.Unspecified
    private var recordedDensity = Float.NaN

    override fun ContentDrawScope.draw() {
        val specular = specular()
        if (specular == null || specular.width.value <= 0f) {
            return drawContent()
        }

        drawContent()

        val specularLayer = specularLayer
        if (specularLayer != null) {
            val size = size
            val density: Density = this
            val layoutDirection = layoutDirection

            val outline = shapeProvider.shape.createOutline(size, layoutDirection, density)

            specularLayer.alpha = specular.alpha
            specularLayer.blendMode = specular.style.blendMode

            val recordKey = specular.copy(alpha = 1f)
            if (
                recordKey != recordedSpecular ||
                outline !== recordedOutline ||
                size != recordedSize ||
                density.density != recordedDensity
            ) {
                recordedSpecular = recordKey
                recordedOutline = outline
                recordedSize = size
                recordedDensity = density.density

                val safeSize = IntSize(
                    ceil(size.width).toInt() + 2,
                    ceil(size.height).toInt() + 2
                )
                val clipPath = if (outline is Outline.Rounded) clipPath ?: Path().also { clipPath = it } else null

                configurePaint(specular)

                specularLayer.record(safeSize) {
                    translate(1f, 1f) {
                        val canvas = drawContext.canvas
                        canvas.save()
                        canvas.clipOutline(outline, clipPath)
                        canvas.drawOutline(outline, paint)
                        canvas.restore()
                    }
                }
            }

            translate(-1f, -1f) {
                drawLayer(specularLayer)
            }
        }
    }

    override fun onAttach() {
        val graphicsContext = requireGraphicsContext()
        specularLayer = graphicsContext.createGraphicsLayer()
    }

    override fun onDetach() {
        val graphicsContext = requireGraphicsContext()
        specularLayer?.let { layer ->
            graphicsContext.releaseGraphicsLayer(layer)
            specularLayer = null
        }
        clipPath = null
        agslShaderCache.clear()
        blurRadius = Float.NaN
        recordedSpecular = null
        recordedOutline = null
        recordedSize = Size.Unspecified
        recordedDensity = Float.NaN
    }

    private fun DrawScope.configurePaint(specular: LiquidSpecular) {
        paint.color = specular.style.color
        paint.strokeWidth = ceil(specular.width.toPx().fastCoerceAtMost(size.minDimension / 2f)) * 2f
        val radius = if (isRenderEffectSupported()) specular.blurRadius.toPx() else 0f
        if (radius != blurRadius) {
            paint.blur(radius)
            blurRadius = radius
        }
        if (isAGSLShaderSupported()) {
            val shader = with(specular.style) {
                createShader(
                    shape = shapeProvider.innerShape,
                    runtimeShaderCache = agslShaderCache
                )
            }
            paint.setAGSLShader(shader)
        }
    }
}
