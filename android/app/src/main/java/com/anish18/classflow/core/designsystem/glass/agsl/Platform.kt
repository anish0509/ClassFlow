package com.anish18.classflow.core.designsystem.glass.agsl

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import com.anish18.classflow.core.designsystem.glass.shared.isRenderEffectApiSupported
import com.anish18.classflow.core.designsystem.glass.shared.isRuntimeShaderApiSupported

/** Active rendering tier selected automatically from the device API level. */
enum class LiquidGlassPipeline {
    /** API 25–30: sampled backdrop with a frosted surface treatment. */
    Legacy,
    /** API 31–32: backdrop blur and color filters via [androidx.compose.ui.graphics.RenderEffect]. */
    Standard,
    /** API 33+: full liquid glass with AGSL refraction and shader effects. */
    Liquid
}

/** Returns `true` when [androidx.compose.ui.graphics.RenderEffect] is available (API 31+). */
@ChecksSdkIntAtLeast(Build.VERSION_CODES.S)
fun isRenderEffectSupported(): Boolean = isRenderEffectApiSupported()

/** Returns `true` when AGSL runtime shaders are available (API 33+). */
@ChecksSdkIntAtLeast(Build.VERSION_CODES.TIRAMISU)
fun isAGSLShaderSupported(): Boolean = isRuntimeShaderApiSupported()
