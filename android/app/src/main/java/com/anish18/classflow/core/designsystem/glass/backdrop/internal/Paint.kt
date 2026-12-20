package com.anish18.classflow.core.designsystem.glass.backdrop.internal

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.backdrop.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.backdrop.asAndroidRuntimeShaderOrNull

internal fun Paint.blur(radius: Float) {
    this.asFrameworkPaint().maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        else null
}

internal fun Paint.setRuntimeShader(runtimeShader: RuntimeShader?) {
    this.asFrameworkPaint().shader =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runtimeShader?.asAndroidRuntimeShaderOrNull()
        else null
}
