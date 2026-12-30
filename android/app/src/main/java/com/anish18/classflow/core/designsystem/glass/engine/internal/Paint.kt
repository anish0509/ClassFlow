package com.anish18.classflow.core.designsystem.glass.engine.internal

import android.os.Build
import androidx.compose.ui.graphics.Paint
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.shared.applyGlassBlurMask
import com.anish18.classflow.core.designsystem.glass.shared.applyGlassShader

/**
 * Softens whatever the paint draws, including strokes and shader fills.
 *
 * A mask filter blurs the *coverage* of the geometry, which is why it works for a rim stroke where
 * a layer-wide render effect would also blur what the shader put inside it.
 */
internal fun Paint.blur(radius: Float) = applyGlassBlurMask(radius)

internal fun Paint.setRuntimeShader(runtimeShader: RuntimeShader?) {
    val shader: android.graphics.Shader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runtimeShader?.platformShader
        } else {
            null
        }
    applyGlassShader(shader)
}
