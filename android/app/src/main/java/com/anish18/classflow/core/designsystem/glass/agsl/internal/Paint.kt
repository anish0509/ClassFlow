package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidShader
import com.anish18.classflow.core.designsystem.glass.agsl.asLiquidShaderHost

internal fun Paint.blur(radius: Float) {
    this.asFrameworkPaint().maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        else null
}

internal fun Paint.setAGSLShader(runtimeShader: LiquidShader?) {
    this.asFrameworkPaint().shader = runtimeShader?.asLiquidShaderHost()
}
