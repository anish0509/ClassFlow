package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.os.Build
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.asPlatformShaderOrNull
import com.anish18.classflow.core.designsystem.glass.shared.applyGlassBlurMask
import com.anish18.classflow.core.designsystem.glass.shared.applyGlassShader

internal fun Paint.blur(radius: Float) = applyGlassBlurMask(radius)

internal fun Paint.setAGSLShader(runtimeShader: LiquidShader?) {
    val shader: android.graphics.Shader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runtimeShader?.asPlatformShaderOrNull()
        } else {
            null
        }
    applyGlassShader(shader)
}
