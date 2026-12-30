package com.anish18.classflow.core.designsystem.glass.engine

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import com.anish18.classflow.core.designsystem.glass.shared.isRenderEffectApiSupported
import com.anish18.classflow.core.designsystem.glass.shared.isRuntimeShaderApiSupported

/**
 * Whether `android.graphics.RenderEffect` is available on this device (Android 12, API 31).
 *
 * When this returns `false`, [blur][com.anish18.classflow.core.designsystem.glass.engine.effects.blur] and every colour effect are
 * silently skipped and glass elements render as a plain translucent surface.
 */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
public fun isRenderEffectSupported(): Boolean = isRenderEffectApiSupported()

/**
 * Whether `android.graphics.RuntimeShader` (AGSL) is available on this device (Android 13, API 33).
 *
 * Refraction ([lens][com.anish18.classflow.core.designsystem.glass.engine.effects.lens]), the merge/gooey pass and the shader based
 * highlight styles all require this. Everything degrades gracefully when it returns `false`.
 */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
public fun isRuntimeShaderSupported(): Boolean = isRuntimeShaderApiSupported()
