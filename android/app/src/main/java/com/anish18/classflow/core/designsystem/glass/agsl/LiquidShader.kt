package com.anish18.classflow.core.designsystem.glass.agsl

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * Wrapper around [android.graphics.RuntimeShader] with Compose-friendly uniform setters.
 *
 * Create instances with [LiquidShader] on API 33+. Convert to a Compose [Shader]
 * via [asComposeShader] for custom drawing.
 */
interface LiquidShader {
    fun setFloatUniform(name: String, value: Float)
    fun setFloatUniform(name: String, value1: Float, value2: Float)
    fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float)
    fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float, value4: Float)
    fun setFloatUniform(name: String, values: FloatArray)

    fun setIntUniform(name: String, value: Int)
    fun setIntUniform(name: String, value1: Int, value2: Int)
    fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int)
    fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int, value4: Int)
    fun setIntUniform(name: String, values: IntArray)

    fun setColorUniform(name: String, color: Color)
}

/** Compiles an AGSL shader string into a [LiquidShader]. Requires API 33+. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun LiquidShader(@Language("AGSL") shaderString: String): LiquidShader {
    if (shaderString.isBlank()) return NoOpLiquidShader
    return try {
        val shader = RuntimeShader(shaderString)
        LiquidShaderHost(shader)
    } catch (e: IllegalArgumentException) {
        Log.w("LiquidShader", "AGSL shader compilation failed", e)
        NoOpLiquidShader
    } catch (e: RuntimeException) {
        Log.w("LiquidShader", "RuntimeShader creation failed", e)
        NoOpLiquidShader
    }
}

internal val LiquidShader.isUsable: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && this is LiquidShaderHost

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun LiquidShader.asPlatformShaderOrNull(): RuntimeShader? {
    return (this as? LiquidShaderHost)?.shader
}

/** Converts this shader to a Compose [Shader] for use in [androidx.compose.ui.graphics.Paint]. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun LiquidShader.asComposeShader(): Shader {
    return this.asLiquidShaderHost()
}

/** Returns the underlying platform [android.graphics.RuntimeShader]. Requires API 33+. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun LiquidShader.asLiquidShaderHost(): RuntimeShader {
    return (this as LiquidShaderHost).shader
}

internal object NoOpLiquidShader : LiquidShader {
    override fun setFloatUniform(name: String, value: Float) {}
    override fun setFloatUniform(name: String, value1: Float, value2: Float) {}
    override fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float) {}
    override fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float, value4: Float) {}
    override fun setFloatUniform(name: String, values: FloatArray) {}
    override fun setIntUniform(name: String, value: Int) {}
    override fun setIntUniform(name: String, value1: Int, value2: Int) {}
    override fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int) {}
    override fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int, value4: Int) {}
    override fun setIntUniform(name: String, values: IntArray) {}
    override fun setColorUniform(name: String, color: Color) {}
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class LiquidShaderHost(val shader: RuntimeShader) : LiquidShader {
    override fun setFloatUniform(name: String, value: Float) {
        shader.setFloatUniform(name, value)
    }

    override fun setFloatUniform(name: String, value1: Float, value2: Float) {
        shader.setFloatUniform(name, value1, value2)
    }

    override fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float) {
        shader.setFloatUniform(name, value1, value2, value3)
    }

    override fun setFloatUniform(name: String, value1: Float, value2: Float, value3: Float, value4: Float) {
        shader.setFloatUniform(name, value1, value2, value3, value4)
    }

    override fun setFloatUniform(name: String, values: FloatArray) {
        shader.setFloatUniform(name, values)
    }

    override fun setIntUniform(name: String, value: Int) {
        shader.setIntUniform(name, value)
    }

    override fun setIntUniform(name: String, value1: Int, value2: Int) {
        shader.setIntUniform(name, value1, value2)
    }

    override fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int) {
        shader.setIntUniform(name, value1, value2, value3)
    }

    override fun setIntUniform(name: String, value1: Int, value2: Int, value3: Int, value4: Int) {
        shader.setIntUniform(name, value1, value2, value3, value4)
    }

    override fun setIntUniform(name: String, values: IntArray) {
        shader.setIntUniform(name, values)
    }

    override fun setColorUniform(name: String, color: Color) {
        shader.setColorUniform(name, color.toArgb())
    }
}
