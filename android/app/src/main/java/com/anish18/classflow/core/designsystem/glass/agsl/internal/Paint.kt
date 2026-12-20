package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.asPlatformShaderOrNull

internal fun Paint.blur(radius: Float) {
    this.asFrameworkPaint().maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        else null
}

internal fun Paint.setAGSLShader(runtimeShader: LiquidShader?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader: android.graphics.Shader? = runtimeShader?.asPlatformShaderOrNull()
        this.asFrameworkPaint().shader = shader
    } else {
        this.asFrameworkPaint().shader = null
    }
}
