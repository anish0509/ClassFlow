package com.anish18.classflow.core.designsystem.glass.engine.internal

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader

/**
 * Softens whatever the paint draws, including strokes and shader fills.
 *
 * A mask filter blurs the *coverage* of the geometry, which is why it works for a rim stroke where
 * a layer-wide render effect would also blur what the shader put inside it.
 */
internal fun Paint.blur(radius: Float) {
    asFrameworkPaint().maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null
}

internal fun Paint.setRuntimeShader(runtimeShader: RuntimeShader?) {
    asFrameworkPaint().shader =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runtimeShader?.platformShader
        else null
}
