package com.anish18.classflow.core.designsystem.glass.engine.effects

import androidx.compose.ui.graphics.RenderEffect
import com.anish18.classflow.core.designsystem.glass.engine.BackdropEffectScope
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.engine.internal.RuntimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.engine.internal.chain
import com.anish18.classflow.core.designsystem.glass.engine.isRenderEffectSupported
import com.anish18.classflow.core.designsystem.glass.engine.isRuntimeShaderSupported
import org.intellij.lang.annotations.Language

/** Appends a raw [RenderEffect] to the chain. No-op below API 31. */
public fun BackdropEffectScope.effect(effect: RenderEffect) {
    if (!isRenderEffectSupported()) return
    renderEffect = renderEffect.chain(effect)
}

/**
 * Appends a custom AGSL program to the chain — the escape hatch for effects this library does not
 * ship.
 *
 * The program is compiled once per [key] and then only re-uniformed, so [key] must be unique per
 * program text. Declare `uniform shader <uniformShaderName>;` in the program to sample whatever
 * the previous effects produced.
 *
 * ```
 * effects = {
 *     blur(12f)
 *     runtimeShaderEffect(
 *         key = "frost",
 *         shaderString = """
 *             uniform shader content;
 *             uniform float2 size;
 *             half4 main(float2 coord) {
 *                 float2 jitter = float2(sin(coord.y * 0.3), cos(coord.x * 0.3)) * 2.0;
 *                 return content.eval(coord + jitter);
 *             }
 *         """,
 *         uniformShaderName = "content"
 *     ) {
 *         setFloatUniform("size", size.width, size.height)
 *     }
 * }
 * ```
 *
 * No-op below API 33.
 */
public fun BackdropEffectScope.runtimeShaderEffect(
    key: String,
    @Language("AGSL") shaderString: String,
    uniformShaderName: String = "content",
    block: RuntimeShader.() -> Unit
) {
    if (!isRuntimeShaderSupported()) return

    val shader = obtainRuntimeShader(key, shaderString).apply(block)
    val shaderEffect = RuntimeShaderEffect(shader, uniformShaderName) ?: return
    renderEffect = renderEffect.chain(shaderEffect)
}
