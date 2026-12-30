package com.anish18.classflow.core.designsystem.glass.shared

import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Softens whatever the paint draws, including strokes and shader fills.
 *
 * A mask filter blurs the *coverage* of the geometry, which is why it works for a rim stroke where
 * a layer-wide render effect would also blur what the shader put inside it.
 */
internal fun Paint.applyGlassBlurMask(radius: Float) {
    asFrameworkPaint().maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null
}

internal fun Paint.applyGlassShader(shader: Shader?) {
    asFrameworkPaint().shader =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) shader else null
}

/**
 * Chains [other] *after* the receiver, so the receiver is evaluated first and its result becomes
 * the input of [other].
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun RenderEffect?.chainGlassEffect(other: RenderEffect): RenderEffect =
    if (this != null) {
        android.graphics.RenderEffect.createChainEffect(
            other.asAndroidRenderEffect(),
            asAndroidRenderEffect()
        ).asComposeRenderEffect()
    } else {
        other
    }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createGlassRuntimeShaderEffect(
    runtimeShader: RuntimeShader?,
    uniformShaderName: String
): RenderEffect? {
    val platform = runtimeShader ?: return null
    return android.graphics.RenderEffect.createRuntimeShaderEffect(
        platform,
        uniformShaderName
    ).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.S)
internal fun createGlassColorFilterEffect(
    renderEffect: RenderEffect?,
    colorFilter: ColorFilter
): RenderEffect =
    if (renderEffect != null) {
        android.graphics.RenderEffect.createColorFilterEffect(
            colorFilter.asAndroidColorFilter(),
            renderEffect.asAndroidRenderEffect()
        ).asComposeRenderEffect()
    } else {
        android.graphics.RenderEffect.createColorFilterEffect(
            colorFilter.asAndroidColorFilter()
        ).asComposeRenderEffect()
    }
