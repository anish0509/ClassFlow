package com.anish18.classflow.core.designsystem.glass.agsl.effects

import androidx.annotation.FloatRange
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassEffectProvider
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.internal.GlassMaterialShader
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidShaderEffect
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Cubic polynomial / gamma tone ramp that maps backdrop luminance onto glass
 * tinted glass colors without flat alpha washing.
 */
data class GlassToneCurve(
    val lowOffset: Float,
    val lowScale: Float,
    val lowKnee: Float,
    val lowPower: Float,
    val highOffset: Float,
    val highScale: Float,
    val highKnee: Float,
    val highPower: Float,
    val gammaLuminanceWeight: Float,
)

/**
 * Fitted material, tint tone, contour, inner bevel shadow, and chroma-recolored
 * rim glint parameters matching Apple's glass Liquid Glass shader model.
 */
data class GlassMaterialParams(
    val emissionColor: Color,
    val emissionAlpha: Float,
    val transmittance: Float,
    val luminanceLift: Float,
    val chromaGain: Float,
    val saturation: Float = 1f,
    val vibrancy: Float = 0f,
    val tint: Color = Color.Transparent,
    val tintAmount: Float = 0f,
    val toneCurve: GlassToneCurve = GlassToneCurves.Identity,
    val lightAngleRad: Float = (PI / 4.0).toFloat(),
    val lightIntensity: Float = 0.6f,
    val highlightWidthDp: Dp = 1.2.dp,
    val glintLuminance: Float = 1.6f,
    val glintFaceGain: Float = 0f,
    val glintVibrancy: Float = 2.85f,
    val glintBleed: Float = 0.21f,
    val highlightOppositeStrength: Float = 1f,
    val rimWrap: Float = 0f,
    val edgeIridescence: Float = 0f,
    val contourStrength: Float = 0.43f,
    val contourWidthDp: Dp = 0.75.dp,
    val contourDirectionality: Float = 0.77f,
    val bevelShadowStrength: Float = 0.036f,
    val bevelShadowDepthDp: Dp = 16.dp,
)

private object GlassToneCurves {
    val Identity = GlassToneCurve(
        lowOffset = 0f,
        lowScale = 0f,
        lowKnee = 1f,
        lowPower = 1f,
        highOffset = 1f,
        highScale = 0f,
        highKnee = 1f,
        highPower = 1f,
        gammaLuminanceWeight = 0f,
    )

    val Light = GlassToneCurve(
        lowOffset = 0f,
        lowScale = 0f,
        lowKnee = 1f,
        lowPower = 1f,
        highOffset = 0.76059211f,
        highScale = 0.23940789f,
        highKnee = 1f,
        highPower = 0.90667748f,
        gammaLuminanceWeight = 0.07044432f,
    )

    val Dark = GlassToneCurve(
        lowOffset = 0f,
        lowScale = 0.08611765f,
        lowKnee = 0.62019473f,
        lowPower = 1.01150514f,
        highOffset = 1f,
        highScale = -0.01560784f,
        highKnee = 0.46837318f,
        highPower = 1.85642966f,
        gammaLuminanceWeight = 0f,
    )
}

/**
 * Measured glass `Glass.regular` and `Glass.clear` presets ported from
 * `glass color model` and `glass settings`.
 */
object GlassMaterialPresets {
    private const val MIN_FROST_DP = 2.1f
    private const val DEFAULT_REGULAR_FROST_DP = 4.5f

    /**
     * Exact adaptive blur curve paired with `tintAmount` for `Glass.regular`.
     * Clear (`0f`) starts at a crisp `4.5.dp`, ramping softly through `0.5f`
     * (`6.88.dp`) and steeper toward opaque frosted panes (`18.7.dp` at `1f`).
     */
    fun regularFrostDp(@FloatRange(from = 0.0, to = 1.0) tintAmount: Float): Dp {
        val t = tintAmount.coerceIn(0f, 1f)
        val firstHalf = min(t, 0.5f)
        val secondHalf = max(t - 0.5f, 0f)
        val dpValue = DEFAULT_REGULAR_FROST_DP * exp(0.85f * firstHalf + 2.0f * secondHalf)
        return max(dpValue, MIN_FROST_DP).dp
    }

    fun regularLight(
        tint: Color = Color.Transparent,
        @FloatRange(from = 0.0, to = 1.0) tintAmount: Float = 0f,
        lightIntensity: Float = 0.6f,
        contourStrength: Float = 0.43f,
        bevelShadowStrength: Float = 0.036f,
        rimWrap: Float = 0f,
        contourDirectionality: Float = 0.77f,
        contourWidthDp: Dp = 0.75.dp,
    ): GlassMaterialParams {
        val t = tintAmount.coerceIn(0f, 1f)
        return GlassMaterialParams(
            emissionColor = Color(253, 252, 253),
            emissionAlpha = lerp(0.4032f, 0.7262f, t),
            transmittance = lerp(0.5994f, 0.2742f, t),
            luminanceLift = lerp(0.216f, 0.270f, t),
            chromaGain = lerp(1.169f, 0.755f, t),
            tint = tint,
            tintAmount = t,
            toneCurve = GlassToneCurves.Light,
            lightIntensity = lightIntensity,
            glintLuminance = 1.6f,
            glintFaceGain = 0f,
            glintVibrancy = 2.85f,
            rimWrap = rimWrap,
            contourStrength = contourStrength,
            contourWidthDp = contourWidthDp,
            contourDirectionality = contourDirectionality,
            bevelShadowStrength = bevelShadowStrength,
        )
    }

    fun regularDark(
        tint: Color = Color.Transparent,
        @FloatRange(from = 0.0, to = 1.0) tintAmount: Float = 0f,
        lightIntensity: Float = 0.6f,
        contourStrength: Float? = null,
        bevelShadowStrength: Float = 0.036f,
        rimWrap: Float = 0f,
        highlightWidthDp: Dp = 1.2.dp,
        contourDirectionality: Float = 1f,
        contourWidthDp: Dp = 0.75.dp,
    ): GlassMaterialParams {
        val t = tintAmount.coerceIn(0f, 1f)
        val transmittance = lerp(0.52625f, 0.2533f, t)
        val contourScale = 1f + 0.95f * (0.52625f - transmittance)
        return GlassMaterialParams(
            emissionColor = Color(32, 32, 32),
            emissionAlpha = 1f,
            transmittance = transmittance,
            luminanceLift = lerp(0.583f, 0.647f, t),
            chromaGain = lerp(1.005f, 0.7855f, t),
            tint = tint,
            tintAmount = t,
            toneCurve = GlassToneCurves.Dark,
            lightIntensity = lightIntensity,
            highlightWidthDp = highlightWidthDp,
            glintLuminance = 1.6f,
            glintFaceGain = 0f,
            glintVibrancy = 2.85f,
            rimWrap = rimWrap,
            contourStrength = (contourStrength ?: (0.88f * contourScale)).coerceIn(0f, 1f),
            contourWidthDp = contourWidthDp,
            contourDirectionality = contourDirectionality,
            bevelShadowStrength = bevelShadowStrength,
        )
    }

    fun regular(
        isLightTheme: Boolean,
        tint: Color = Color.Transparent,
        @FloatRange(from = 0.0, to = 1.0) tintAmount: Float = 0f,
        lightIntensity: Float = 0.6f,
        contourStrength: Float? = null,
        bevelShadowStrength: Float = 0.036f,
        rimWrap: Float = 0f,
        highlightWidthDp: Dp = 1.2.dp,
        contourDirectionality: Float? = null,
        contourWidthDp: Dp = 0.75.dp,
    ): GlassMaterialParams =
        if (isLightTheme) {
            regularLight(
                tint = tint,
                tintAmount = tintAmount,
                lightIntensity = lightIntensity,
                contourStrength = contourStrength ?: 0.43f,
                bevelShadowStrength = bevelShadowStrength,
                rimWrap = rimWrap,
                contourDirectionality = contourDirectionality ?: 0.77f,
                contourWidthDp = contourWidthDp,
            ).copy(highlightWidthDp = highlightWidthDp)
        } else {
            regularDark(
                tint = tint,
                tintAmount = tintAmount,
                lightIntensity = lightIntensity,
                contourStrength = contourStrength,
                bevelShadowStrength = bevelShadowStrength,
                rimWrap = rimWrap,
                highlightWidthDp = highlightWidthDp,
                contourDirectionality = contourDirectionality ?: 1f,
                contourWidthDp = contourWidthDp,
            )
        }

    fun clear(
        isLightTheme: Boolean,
        tint: Color = Color.Transparent,
        @FloatRange(from = 0.0, to = 1.0) tintAmount: Float = 0f,
        lightIntensity: Float = 0.6f,
        contourStrength: Float = 0.36f,
    ): GlassMaterialParams {
        val t = tintAmount.coerceIn(0f, 1f)
        return GlassMaterialParams(
            emissionColor = Color.White,
            emissionAlpha = 0.126f,
            transmittance = 0.954f,
            luminanceLift = 0f,
            chromaGain = 1.057f,
            tint = tint,
            tintAmount = t,
            toneCurve = if (isLightTheme) GlassToneCurves.Light else GlassToneCurves.Dark,
            lightIntensity = lightIntensity,
            glintLuminance = 2.34f,
            glintFaceGain = 3.58f,
            glintVibrancy = 0.78f,
            contourStrength = contourStrength,
            contourDirectionality = 1f,
            bevelShadowStrength = 0f,
        )
    }

    /**
     * Morphing parameters for the active bottom-bar droplet: passes through the
     * regular frost veil untouched at rest (`pressProgress = 0`) and lifts into
     * `Glass.clear` optical glass as the user holds and scrubs (`pressProgress -> 1`).
     */
    /**
     * Unfrosted clear crystal loupe matching glass `LoupeTabBar`: sits above the
     * regular frosted capsule + icons, shrinks its sample by 14%, and adds a
     * subtle rim glint and perimeter contour without flattening dark interiors.
     */
    fun dropletLens(
        isLightTheme: Boolean,
        @FloatRange(from = 0.0, to = 1.0) pressProgress: Float,
    ): GlassMaterialParams {
        val p = pressProgress.coerceIn(0f, 1f)
        return GlassMaterialParams(
            emissionColor = if (isLightTheme) Color.White else Color(220, 226, 236),
            emissionAlpha = lerp(0f, if (isLightTheme) 0.018f else 0.056f, p),
            transmittance = 1f,
            luminanceLift = 0f,
            chromaGain = lerp(1f, 1.08f, p),
            toneCurve = if (isLightTheme) GlassToneCurves.Light else GlassToneCurves.Dark,
            lightIntensity = lerp(0.10f, if (isLightTheme) 0.68f else 0.52f, p),
            highlightWidthDp = 0.85.dp,
            glintLuminance = if (isLightTheme) 1.40f else 0.98f,
            glintFaceGain = if (isLightTheme) 1.25f else 0.55f,
            glintVibrancy = 0f,
            glintBleed = 0.02f,
            rimWrap = lerp(0.35f, 0.72f, p),
            edgeIridescence = 0f,
            contourStrength = lerp(0f, if (isLightTheme) 0.44f else 0.50f, p),
            contourWidthDp = if (isLightTheme) 1.0.dp else 1.15.dp,
            contourDirectionality = if (isLightTheme) 0.85f else 0.62f,
            bevelShadowStrength = if (isLightTheme) 0.024f * p else 0f,
        )
    }
}

/**
 * Applies the measured glass surface color transfer, tone-mapped tinting,
 * dark perimeter contour, inner bevel shadow, and chroma-recolored rim glint.
 */
fun LiquidGlassEffectProvider.liquidGlassSurfaceMaterial(
    params: GlassMaterialParams,
) {
    if (!isAGSLShaderSupported()) {
        if (params.tintAmount > 0f) {
            legacyFrostStrength = max(legacyFrostStrength, params.tintAmount * 0.45f)
        }
        return
    }
    if (!size.isSpecified) return

    val cornerRadii = cornerRadii ?: return
    val shader = obtainAGSLShader("GlassSurfaceMaterial", GlassMaterialShader).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", cornerRadii)

        setFloatUniform(
            "emissionColor",
            params.emissionColor.red,
            params.emissionColor.green,
            params.emissionColor.blue,
        )
        setFloatUniform("emissionAlpha", params.emissionAlpha)
        setFloatUniform("transmittance", params.transmittance)
        setFloatUniform("luminanceLift", params.luminanceLift)
        setFloatUniform("chromaGain", params.chromaGain)
        setFloatUniform("saturation", params.saturation)
        setFloatUniform("vibrancy", params.vibrancy)

        val effectiveTintAlpha = if (params.tint.alpha > 0f && params.tintAmount > 0f) {
            (params.tint.alpha * params.tintAmount).coerceIn(0f, 1f)
        } else {
            params.tintAmount.coerceIn(0f, 1f).let { if (params.tint == Color.Transparent) 0f else it }
        }
        setFloatUniform(
            "tintColor",
            params.tint.red,
            params.tint.green,
            params.tint.blue,
            effectiveTintAlpha,
        )
        setFloatUniform(
            "toneLow",
            params.toneCurve.lowOffset,
            params.toneCurve.lowScale,
            params.toneCurve.lowKnee,
            params.toneCurve.lowPower,
        )
        setFloatUniform(
            "toneHigh",
            params.toneCurve.highOffset,
            params.toneCurve.highScale,
            params.toneCurve.highKnee,
            params.toneCurve.highPower,
        )
        setFloatUniform("toneGammaLum", params.toneCurve.gammaLuminanceWeight)

        val dirX = cos(params.lightAngleRad)
        val dirY = sin(params.lightAngleRad)
        setFloatUniform("lightDir", dirX, dirY)
        setFloatUniform("lightIntensity", params.lightIntensity)
        setFloatUniform("highlightWidth", params.highlightWidthDp.toPx())
        setFloatUniform(
            "glintParams",
            params.glintLuminance,
            params.glintFaceGain,
            params.glintVibrancy,
        )
        setFloatUniform("glintBleed", params.glintBleed)
        setFloatUniform("highlightOppositeStrength", params.highlightOppositeStrength)
        setFloatUniform("rimWrap", params.rimWrap)
        setFloatUniform("edgeIridescence", params.edgeIridescence)
        setFloatUniform("contourAlpha", params.contourStrength)
        setFloatUniform("contourWidth", params.contourWidthDp.toPx())
        setFloatUniform("contourDirectionality", params.contourDirectionality)
        setFloatUniform("bevelShadowStrength", params.bevelShadowStrength)
        setFloatUniform("bevelShadowDepth", params.bevelShadowDepthDp.toPx())
    }
    LiquidShaderEffect(shader, "content")?.let { effect(it) }
}

/**
 * Shared glass `Glass.regular` effect chain (blur -> fitted lens refraction ->
 * glass material transfer + rim glint + perimeter contour).
 */
fun LiquidGlassEffectProvider.applyRegularGlass(
    density: Density,
    isLightTheme: Boolean,
    tint: Color = Color.Transparent,
    @FloatRange(from = 0.0, to = 1.0) tintAmount: Float = 0f,
    frostDp: Dp = GlassMaterialPresets.regularFrostDp(tintAmount),
    refractionHeightDp: Dp = 20.dp,
    refractionAmountDp: Dp = 60.dp,
    @FloatRange(from = 0.0, to = 1.0) chromaticAberration: Float = 0f,
    @FloatRange(from = 0.25, to = 1.0) backdropScale: Float = 1f,
    lightIntensity: Float = 0.6f,
    contourStrength: Float? = null,
    bevelShadowStrength: Float = 0.036f,
    rimWrap: Float = 0f,
    highlightWidthDp: Dp = 1.2.dp,
    contourDirectionality: Float? = null,
    contourWidthDp: Dp = 0.75.dp,
) {
    val blurPx = with(density) { frostDp.toPx() }
    if (blurPx > 0f) {
        liquidBlur(blurPx, edgeTreatment = TileMode.Mirror)
    }

    val refHeightPx = with(density) { refractionHeightDp.toPx() }
    val refAmountPx = with(density) { refractionAmountDp.toPx() }
    if (LiquidGlass.supportsRefraction && refHeightPx > 0f && refAmountPx > 0f) {
        liquidLens(
            refractionHeight = refHeightPx,
            refractionAmount = refAmountPx,
            depthEffect = true,
            chromaticAberration = chromaticAberration,
            fitToShape = true,
            backdropScale = backdropScale,
        )
    }

    liquidGlassSurfaceMaterial(
        GlassMaterialPresets.regular(
            isLightTheme = isLightTheme,
            tint = tint,
            tintAmount = tintAmount,
            lightIntensity = lightIntensity,
            contourStrength = contourStrength,
            bevelShadowStrength = bevelShadowStrength,
            rimWrap = rimWrap,
            highlightWidthDp = highlightWidthDp,
            contourDirectionality = contourDirectionality,
            contourWidthDp = contourWidthDp,
        )
    )
}

/**
 * Shared floating chrome preset (bottom bar capsule, `+` orb, `🔍` orb) using the
 * original `2.6.dp` frost and `12.dp`/`22.dp` bevel refraction from `HEAD` (`0175295`)
 * while preserving the crisp 360° outer contact border.
 */
fun LiquidGlassEffectProvider.applyFloatingChromeGlass(
    density: Density,
    isLightTheme: Boolean,
    lightIntensity: Float = if (isLightTheme) 0.76f else 0.72f,
) {
    applyRegularGlass(
        density = density,
        isLightTheme = isLightTheme,
        tintAmount = 0f,
        frostDp = 2.6.dp,
        refractionHeightDp = 12.dp,
        refractionAmountDp = 22.dp,
        lightIntensity = lightIntensity,
        contourStrength = if (isLightTheme) 0.14f else 0.0f,
        bevelShadowStrength = if (isLightTheme) 0.020f else 0.0f,
        rimWrap = 0.24f,
        highlightWidthDp = if (isLightTheme) 1.05.dp else 1.0.dp,
        contourDirectionality = 0f,
        contourWidthDp = 1.0.dp,
    )
}

/** Shared outer drop shadow for floating bottom-bar and action-orb glass chrome. */
fun floatingChromeDepthShadow(isLightTheme: Boolean): LiquidDepthShadow =
    LiquidDepthShadow(
        radius = 16.dp,
        offset = DpOffset(0.dp, 6.dp),
        color = Color.Black.copy(alpha = if (isLightTheme) 0.10f else 0.40f),
    )

/** Legacy translucent fill used only when AGSL RuntimeShader is unavailable (API < 33). */
fun glassFallbackSurfaceColor(isLightTheme: Boolean): Color =
    if (isLightTheme) Color(0xFFFAFAFC).copy(alpha = 0.42f)
    else Color(0xFF17171C).copy(alpha = 0.24f)

/** Legacy specular border used only when AGSL RuntimeShader is unavailable (API < 33). */
fun glassFallbackSpecular(isLightTheme: Boolean): LiquidSpecular =
    LiquidSpecular.Default.copy(
        width = 0.70.dp,
        blurRadius = 0.28.dp,
        alpha = if (isLightTheme) 0.58f else 0.34f,
    )
