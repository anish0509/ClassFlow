package com.anish18.classflow.core.designsystem.glass.agsl

import android.annotation.SuppressLint
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.agsl.effects.LiquidAdaptiveTuning
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects

/**
 * Calibrated liquid glass material preset and platform capability provider.
 */
object LiquidGlass {
    /** Minimum supported SDK for the library (Android 7.0). */
    const val MIN_SDK = 25

    /**
     * Returns the pipeline tier in use on this device.
     */
    val pipeline: LiquidGlassPipeline
        get() = when {
            isAGSLShaderSupported() -> LiquidGlassPipeline.Liquid
            isRenderEffectSupported() -> LiquidGlassPipeline.Standard
            else -> LiquidGlassPipeline.Legacy
        }

    /** Glass rendering is available on API [MIN_SDK]+ with automatic tier degradation. */
    @ChecksSdkIntAtLeast(api = MIN_SDK)
    @SuppressLint("ObsoleteSdkInt")
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= MIN_SDK

    /** Backdrop blur via RenderEffect (API 31+). */
    val supportsBackdropBlur: Boolean
        get() = pipeline != LiquidGlassPipeline.Legacy

    /** Edge lens refraction and dispersion shaders (API 33+). */
    val supportsRefraction: Boolean
        get() = pipeline == LiquidGlassPipeline.Liquid

    /** Custom AGSL shader effects such as gradient glass (API 33+). */
    val supportsAgslEffects: Boolean
        get() = pipeline == LiquidGlassPipeline.Liquid

    /**
     * Applies the standard blur, vibrancy, and refraction recipe.
     */
    fun LiquidGlassEffectProvider.applyBase(
        density: Density,
        adaptiveLuminance: Boolean = false,
        luminance: Float = 0.5f,
        adaptiveTuning: LiquidAdaptiveTuning = LiquidAdaptiveTuning.Standard,
    ) {
        applyLiquidGlassEffects(
            density = density,
            adaptiveLuminance = adaptiveLuminance,
            luminance = luminance,
            blurRadiusPx = with(density) { 8.dp.toPx() },
            refractionHeightPx = with(density) { 16.dp.toPx() },
            refractionAmountPx = with(density) { 32.dp.toPx() },
            useVibrancy = true,
            adaptiveTuning = adaptiveTuning,
        )
    }
}

/**
 * Builds a [LiquidGlassEffectProvider] block that starts from [LiquidGlass.applyBase]
 * and applies optional custom effect configuration.
 */
fun liquidGlassEffects(
    density: Density,
    adaptiveLuminance: Boolean = false,
    luminance: Float = 0.5f,
    adaptiveTuning: LiquidAdaptiveTuning = LiquidAdaptiveTuning.Standard,
    configure: LiquidGlassEffectProvider.() -> Unit = {},
): LiquidGlassEffectProvider.() -> Unit = {
    with(LiquidGlass) {
        applyBase(
            density = density,
            adaptiveLuminance = adaptiveLuminance,
            luminance = luminance,
            adaptiveTuning = adaptiveTuning,
        )
    }
    configure()
}
