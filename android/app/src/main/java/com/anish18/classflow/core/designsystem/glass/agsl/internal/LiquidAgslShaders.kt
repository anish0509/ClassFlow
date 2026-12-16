package com.anish18.classflow.core.designsystem.glass.agsl.internal

import org.intellij.lang.annotations.Language

private const val ROUNDED_RECT_SDF = "rounded_rect_sdf.agsl"

@get:Language("AGSL")
internal val LiquidRectRefractionShader: String
    get() = GlassAgslAssets.load("rect_refraction.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidRectRefractionDispersionShader: String
    get() = GlassAgslAssets.load("rect_refraction_dispersion.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidDefaultSpecularShader: String
    get() = GlassAgslAssets.load("default_specular.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidAmbientSpecularShader: String
    get() = GlassAgslAssets.load("ambient_specular.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidGradientGlassShader: String
    get() = GlassAgslAssets.load("gradient_glass.agsl")

@get:Language("AGSL")
internal val LiquidPressRippleShader: String
    get() = GlassAgslAssets.load("press_ripple.agsl")

@get:Language("AGSL")
internal val LiquidIos27MaterialShader: String
    get() = GlassAgslAssets.load("ios27_material.agsl", ROUNDED_RECT_SDF)
