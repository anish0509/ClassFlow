package com.anish18.classflow.core.designsystem.glass.engine.highlight

import androidx.annotation.FloatRange
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShaderCache
import com.anish18.classflow.core.designsystem.glass.engine.internal.HIGHLIGHT_AMBIENT_SHADER
import com.anish18.classflow.core.designsystem.glass.engine.internal.HIGHLIGHT_DEFAULT_SHADER
import com.anish18.classflow.core.designsystem.glass.engine.internal.HIGHLIGHT_DYNAMIC_SHADER
import com.anish18.classflow.core.designsystem.glass.engine.internal.resolveCornerRadii
import com.anish18.classflow.core.designsystem.glass.engine.isRuntimeShaderSupported
import kotlin.math.PI

/**
 * Controls how a highlight intensity varies around the border.
 */
@Immutable
public interface HighlightStyle {

    public val color: Color

    public val blendMode: BlendMode

    public fun DrawScope.createShader(
        shape: Shape,
        runtimeShaderCache: RuntimeShaderCache
    ): RuntimeShader?

    /** Flat border of a single color. */
    @Immutable
    public data class Plain(
        override val color: Color = Color.White.copy(alpha = 0.38f),
        override val blendMode: BlendMode = BlendMode.Plus
    ) : HighlightStyle {

        override fun DrawScope.createShader(
            shape: Shape,
            runtimeShaderCache: RuntimeShaderCache
        ): RuntimeShader? = null
    }

    /**
     * Brightest where the border normal points at [angle], fading towards the perpendicular.
     */
    @Immutable
    public data class Default(
        override val color: Color = Color.White.copy(alpha = 0.5f),
        override val blendMode: BlendMode = BlendMode.Plus,
        val angle: Float = 45f,
        @param:FloatRange(from = 0.0) val falloff: Float = 1f
    ) : HighlightStyle {

        override fun DrawScope.createShader(
            shape: Shape,
            runtimeShaderCache: RuntimeShaderCache
        ): RuntimeShader? {
            if (!isRuntimeShaderSupported()) return null
            val cornerRadii = shape.resolveCornerRadii(size, layoutDirection, this) ?: return null
            return runtimeShaderCache
                .obtainRuntimeShader("glass.highlight.default", HIGHLIGHT_DEFAULT_SHADER)
                .apply {
                    setFloatUniform("size", size.width, size.height)
                    setFloatUniform("cornerRadii", cornerRadii)
                    setColorUniform("color", color.copy(alpha = 1f))
                    setFloatUniform("angle", angle.toRadians())
                    setFloatUniform("falloff", falloff)
                }
        }
    }

    /**
     * White on the lit side and black on the opposite side.
     */
    @Immutable
    public data class Ambient(
        @param:FloatRange(from = 0.0, to = 1.0) val intensity: Float = 0.38f,
        val angle: Float = 45f,
        @param:FloatRange(from = 0.0) val falloff: Float = 1f
    ) : HighlightStyle {

        override val color: Color = Color.White.copy(alpha = intensity)

        override val blendMode: BlendMode = DrawScope.DefaultBlendMode

        override fun DrawScope.createShader(
            shape: Shape,
            runtimeShaderCache: RuntimeShaderCache
        ): RuntimeShader? {
            if (!isRuntimeShaderSupported()) return null
            val cornerRadii = shape.resolveCornerRadii(size, layoutDirection, this) ?: return null
            return runtimeShaderCache
                .obtainRuntimeShader("glass.highlight.ambient", HIGHLIGHT_AMBIENT_SHADER)
                .apply {
                    setFloatUniform("size", size.width, size.height)
                    setFloatUniform("cornerRadii", cornerRadii)
                    setFloatUniform("angle", angle.toRadians())
                    setFloatUniform("falloff", falloff)
                }
        }
    }

    /**
     * Rim that lights up on the side facing [pointer].
     */
    @Immutable
    public data class Dynamic(
        override val color: Color = Color.White.copy(alpha = 0.75f),
        override val blendMode: BlendMode = BlendMode.Plus,
        val pointer: Offset = Offset.Zero,
        @param:FloatRange(from = 0.0, to = 1.0) val focus: Float = 1f,
        @param:FloatRange(from = 0.0) val falloff: Float = 1.5f
    ) : HighlightStyle {

        override fun DrawScope.createShader(
            shape: Shape,
            runtimeShaderCache: RuntimeShaderCache
        ): RuntimeShader? {
            if (!isRuntimeShaderSupported()) return null
            val cornerRadii = shape.resolveCornerRadii(size, layoutDirection, this) ?: return null
            return runtimeShaderCache
                .obtainRuntimeShader("glass.highlight.dynamic", HIGHLIGHT_DYNAMIC_SHADER)
                .apply {
                    setFloatUniform("size", size.width, size.height)
                    setFloatUniform("cornerRadii", cornerRadii)
                    setColorUniform("color", color.copy(alpha = 1f))
                    setFloatUniform("falloff", falloff)
                    setFloatUniform("pointer", pointer.x, pointer.y)
                    setFloatUniform("pointerFocus", focus)
                }
        }
    }

    public companion object {
        @Stable
        public val Default: Default = Default()

        @Stable
        public val Ambient: Ambient = Ambient()

        @Stable
        public val Plain: Plain = Plain()
    }
}

private fun Float.toRadians(): Float = (this * (PI / 180.0)).toFloat()
