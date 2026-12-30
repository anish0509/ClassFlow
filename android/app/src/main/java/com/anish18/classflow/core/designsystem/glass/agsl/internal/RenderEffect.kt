package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RenderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.asPlatformShaderOrNull
import com.anish18.classflow.core.designsystem.glass.shared.chainGlassEffect
import com.anish18.classflow.core.designsystem.glass.shared.createGlassColorFilterEffect
import com.anish18.classflow.core.designsystem.glass.shared.createGlassRuntimeShaderEffect

@RequiresApi(Build.VERSION_CODES.S)
internal fun RenderEffect?.chain(other: RenderEffect): RenderEffect = chainGlassEffect(other)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun LiquidShaderEffect(
    runtimeShader: LiquidShader,
    uniformShaderName: String
): RenderEffect? = createGlassRuntimeShaderEffect(
    runtimeShader.asPlatformShaderOrNull(),
    uniformShaderName
)

@RequiresApi(Build.VERSION_CODES.S)
internal fun ColorFilterEffect(
    renderEffect: RenderEffect?,
    colorFilter: ColorFilter
): RenderEffect = createGlassColorFilterEffect(renderEffect, colorFilter)
