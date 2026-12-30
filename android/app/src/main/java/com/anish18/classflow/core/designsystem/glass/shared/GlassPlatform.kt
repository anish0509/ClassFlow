package com.anish18.classflow.core.designsystem.glass.shared

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast

/**
 * Whether `android.graphics.RenderEffect` is available on this device (Android 12, API 31).
 */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
internal fun isRenderEffectApiSupported(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Whether `android.graphics.RuntimeShader` (AGSL) is available on this device (Android 13, API 33).
 */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun isRuntimeShaderApiSupported(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
