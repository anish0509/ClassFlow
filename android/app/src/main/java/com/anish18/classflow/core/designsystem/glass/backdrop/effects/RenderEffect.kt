package com.anish18.classflow.core.designsystem.glass.backdrop.effects

import androidx.compose.ui.graphics.RenderEffect
import com.anish18.classflow.core.designsystem.glass.backdrop.BackdropEffectScope
import com.anish18.classflow.core.designsystem.glass.backdrop.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.backdrop.internal.RuntimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.backdrop.internal.chain
import com.anish18.classflow.core.designsystem.glass.backdrop.isRenderEffectSupported
import com.anish18.classflow.core.designsystem.glass.backdrop.isRuntimeShaderSupported
import org.intellij.lang.annotations.Language
import kotlin.contracts.ExperimentalContracts

fun BackdropEffectScope.effect(effect: RenderEffect) {
    if (!isRenderEffectSupported()) return

    renderEffect = renderEffect.chain(effect)
}

@OptIn(ExperimentalContracts::class)
fun BackdropEffectScope.runtimeShaderEffect(
    key: String,
    @Language("AGSL") shaderString: String,
    uniformShaderName: String,
    block: RuntimeShader.() -> Unit
) {
    if (!isRuntimeShaderSupported()) return

    val effect =
        RuntimeShaderEffect(
            runtimeShader = obtainRuntimeShader(key, shaderString).apply(block),
            uniformShaderName = uniformShaderName
        ) ?: return
    renderEffect = renderEffect.chain(effect)
}
