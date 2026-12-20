package com.anish18.classflow.core.designsystem.glass.agsl.effects

import androidx.compose.ui.graphics.RenderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidShaderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.internal.chain
import com.anish18.classflow.core.designsystem.glass.agsl.isRenderEffectSupported
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported
import org.intellij.lang.annotations.Language
import kotlin.contracts.ExperimentalContracts

/** Chains a pre-built [RenderEffect] onto the current backdrop pipeline. */
fun LiquidGlassEffectProvider.effect(effect: RenderEffect) {
    if (!isRenderEffectSupported()) return

    renderEffect = renderEffect.chain(effect)
}

/**
 * Applies a custom AGSL [shaderString] as a runtime render effect.
 *
 * @param key Cache key for the compiled shader.
 * @param shaderString AGSL source.
 * @param uniformShaderName Name of the `uniform shader` input in the AGSL (usually `"content"`).
 * @param block Uniform setup applied after the shader is obtained from cache.
 */
@OptIn(ExperimentalContracts::class)
fun LiquidGlassEffectProvider.liquidAGSLShaderEffect(
    key: String,
    @Language("AGSL") shaderString: String,
    uniformShaderName: String,
    block: LiquidShader.() -> Unit
) {
    if (!isAGSLShaderSupported()) return

    val effect =
        LiquidShaderEffect(
            runtimeShader = obtainAGSLShader(key, shaderString).apply(block),
            uniformShaderName = uniformShaderName
        ) ?: return
    renderEffect = renderEffect.chain(effect)
}
