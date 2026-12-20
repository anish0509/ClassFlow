package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.graphics.RenderEffect.createChainEffect
import android.graphics.RenderEffect.createColorFilterEffect
import android.graphics.RenderEffect.createRuntimeShaderEffect
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.asPlatformShaderOrNull

@RequiresApi(Build.VERSION_CODES.S)
internal fun RenderEffect?.chain(other: RenderEffect): RenderEffect {
    return if (this != null) {
        createChainEffect(
            other.asAndroidRenderEffect(),
            this.asAndroidRenderEffect()
        ).asComposeRenderEffect()
    } else {
        other
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun LiquidShaderEffect(
    runtimeShader: LiquidShader,
    uniformShaderName: String
): RenderEffect? {
    val platform = runtimeShader.asPlatformShaderOrNull() ?: return null
    return createRuntimeShaderEffect(
        platform,
        uniformShaderName
    ).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.S)
internal fun ColorFilterEffect(
    renderEffect: RenderEffect?,
    colorFilter: ColorFilter
): RenderEffect {
    return if (renderEffect != null) {
        createColorFilterEffect(
            colorFilter.asAndroidColorFilter(),
            renderEffect.asAndroidRenderEffect()
        ).asComposeRenderEffect()
    } else {
        createColorFilterEffect(
            colorFilter.asAndroidColorFilter(),
        ).asComposeRenderEffect()
    }
}
