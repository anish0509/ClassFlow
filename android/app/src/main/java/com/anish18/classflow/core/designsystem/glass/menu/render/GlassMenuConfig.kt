package com.anish18.classflow.core.designsystem.glass.menu.render

import android.graphics.Color

data class GlassShrinkConfig(
    val duration: Float? = null,
    val damping: Float? = null,
    val scale: Float? = null,
)

data class GlassAbsorbConfig(
    val duration: Float? = null,
    val damping: Float? = null,
)

data class GlassMenuConfig(
    val blur: Float = 11f,
    val morphBlur: Float = 1f,
    val tintColor: Color? = null,
    val tintOpacity: Float? = null,
    val saturation: Float = 1f,
    val refraction: Float = 1f,
    val rim: Float = 1f,
    val shine: Float = 1f,
    val highlightOpacity: Float = 1f,
    val jelly: Float = 1f,
    val speed: Float = 1f,
)

data class GlassTriggerConfig(
    val blur: Float = 1f,
    val tintColor: Color? = null,
    val tintOpacity: Float? = null,
    val saturation: Float = 1f,
    val refraction: Float = 1f,
    val rim: Float = 1f,
    val shine: Float = 1f,
    val jelly: Float = 1f,
    val morphOrigin: String = "trigger",
    val shrink: GlassShrinkConfig? = null,
    val absorb: GlassAbsorbConfig? = null,
)
