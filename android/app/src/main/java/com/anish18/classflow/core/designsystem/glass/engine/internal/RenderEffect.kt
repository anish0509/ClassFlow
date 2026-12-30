package com.anish18.classflow.core.designsystem.glass.engine.internal

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.shared.chainGlassEffect
import com.anish18.classflow.core.designsystem.glass.shared.createGlassColorFilterEffect
import com.anish18.classflow.core.designsystem.glass.shared.createGlassRuntimeShaderEffect

/**
 * Chains [other] *after* the receiver, so the receiver is evaluated first and its result becomes
 * the input of [other].
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun RenderEffect?.chain(other: RenderEffect): RenderEffect = chainGlassEffect(other)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun RuntimeShaderEffect(
    runtimeShader: RuntimeShader,
    uniformShaderName: String
): RenderEffect? = createGlassRuntimeShaderEffect(
    runtimeShader.platformShader,
    uniformShaderName
)

/**
 * Composites two effects that each read the *same* input, rather than feeding one into the other.
 *
 * This is the only way to build an effect whose strength varies across the element: nothing can
 * recover detail once it has been blurred, so a partial blur has to be a blurred copy and a sharp
 * copy blended together. Both branches re-evaluate whatever came before them, which is why the
 * cheap colour work belongs in front of it and the expensive work does not.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun BlendEffect(
    destination: RenderEffect,
    source: RenderEffect,
    blendMode: android.graphics.BlendMode
): RenderEffect =
    android.graphics.RenderEffect.createBlendModeEffect(
        destination.asAndroidRenderEffect(),
        source.asAndroidRenderEffect(),
        blendMode
    ).asComposeRenderEffect()

@RequiresApi(Build.VERSION_CODES.S)
internal fun ColorFilterEffect(
    renderEffect: RenderEffect?,
    colorFilter: ColorFilter
): RenderEffect = createGlassColorFilterEffect(renderEffect, colorFilter)
