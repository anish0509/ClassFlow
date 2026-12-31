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
internal val LiquidPressRippleShader: String
    get() = GlassAgslAssets.load("press_ripple.agsl")

@get:Language("AGSL")
internal val GlassMaterialShader: String
    get() = GlassAgslAssets.load("glass_material.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidIconLensShader: String
    get() = GlassAgslAssets.load("liquid_icon_lens.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val LiquidLoupeDomeShader: String
    get() = GlassAgslAssets.load("liquid_loupe_dome.agsl", ROUNDED_RECT_SDF)

@get:Language("AGSL")
internal val BarOrbUnionShader: String
    get() = GlassAgslAssets.load("bar_orb_union.agsl")
