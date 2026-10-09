package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidWrappedSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidMergedSource
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidBlur
import com.anish18.classflow.core.designsystem.glass.agsl.effects.liquidLens
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.interactive.LiquidSpringMotion
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import kotlinx.coroutines.flow.collectLatest

/**
 * Glass-styled toggle switch with spring-animated thumb and track refraction.
 *
 * @param selected Current selection state.
 * @param onSelect Called when the user toggles the switch.
 * @param backdrop Source sampled through the track and thumb glass.
 */
@Composable
fun LiquidGlassToggle(
    selected: () -> Boolean,
    onSelect: (Boolean) -> Unit,
    backdrop: LiquidGlassBackdrop,
    modifier: Modifier = Modifier,
    adaptiveLuminance: Boolean = false,
    luminance: () -> Float = { 0.5f }
) {
    val density = LocalDensity.current
    val isLightTheme = !com.anish18.classflow.core.designsystem.theme.ThemeState.isDark
    val accentColor =
        if (isLightTheme) Color(0xFF34C759)
        else Color(0xFF30D158)
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.2f)
        else Color(0xFF787880).copy(0.36f)

    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidth = with(density) { 20.dp.toPx() }
    val animationScope = rememberCoroutineScope()
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (selected()) 1f else 0f) }
    val dampedDragAnimation = remember(animationScope) {
        LiquidSpringMotion(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {
                if (didDrag) {
                    fraction = if (targetValue >= 0.5f) 1f else 0f
                    onSelect(fraction == 1f)
                    didDrag = false
                } else {
                    fraction = if (selected()) 0f else 1f
                    onSelect(fraction == 1f)
                }
            },
            onDrag = { _, dragAmount ->
                if (!didDrag) {
                    didDrag = dragAmount.x != 0f
                }
                val delta = dragAmount.x / dragWidth
                fraction =
                    if (isLtr) (fraction + delta).fastCoerceIn(0f, 1f)
                    else (fraction - delta).fastCoerceIn(0f, 1f)
            }
        )
    }
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { fraction }
            .collectLatest { current ->
                dampedDragAnimation.updateValue(current)
            }
    }
    LaunchedEffect(dampedDragAnimation, selected) {
        snapshotFlow { selected() }
            .collectLatest { isSelected ->
                val target = if (isSelected) 1f else 0f
                if (target != fraction) {
                    fraction = target
                    dampedDragAnimation.animateToValue(target)
                }
            }
    }

    val trackBackdrop = rememberLiquidGlassLayer()
    val parentGlassLayer = LocalParentGlassLayer.current
    val underlayBackdrop = parentGlassLayer ?: backdrop

    trackBackdrop.readSamplingState()
    parentGlassLayer?.readSamplingState()

    Box(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .liquidGlassLayer(trackBackdrop)
                .clip(LiquidCapsule())
                .drawBehind {
                    val trackFraction = dampedDragAnimation.value
                    drawRect(lerp(trackColor, accentColor, trackFraction))
                }
                .size(64.dp, 28.dp)
        )

        Box(
            Modifier
                .graphicsLayer {
                    val trackFraction = dampedDragAnimation.value
                    val padding = 2.dp.toPx()
                    translationX =
                        if (isLtr) lerp(padding, padding + dragWidth, trackFraction)
                        else lerp(-padding, -(padding + dragWidth), trackFraction)
                }
                .semantics { role = Role.Switch }
                .then(dampedDragAnimation.modifier)
                .drawLiquidGlass(
                    backdrop = rememberLiquidMergedSource(
                        underlayBackdrop,
                        rememberLiquidWrappedSource(trackBackdrop) { drawLiquidGlass ->
                            val progress = dampedDragAnimation.pressProgress
                            val scaleX = lerp(2f / 3f, 0.75f, progress)
                            val scaleY = lerp(0f, 0.75f, progress)
                            scale(scaleX, scaleY) {
                                drawLiquidGlass()
                            }
                        }
                    ),
                    shape = { LiquidCapsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        if (adaptiveLuminance) {
                            applyLiquidGlassEffects(
                                density = density,
                                adaptiveLuminance = true,
                                luminance = luminance(),
                                blurRadiusPx = with(density) { 8.dp.toPx() } * (1f - progress),
                                refractionHeightPx = with(density) { 5.dp.toPx() } * progress,
                                refractionAmountPx = with(density) { 10.dp.toPx() } * progress,
                                chromaticAberration = 1f
                            )
                        } else {
                            liquidBlur(with(density) { 8.dp.toPx() } * (1f - progress))
                            liquidLens(
                                refractionHeight = with(density) { 5.dp.toPx() } * progress,
                                refractionAmount = with(density) { 10.dp.toPx() } * progress,
                                chromaticAberration = 1f
                            )
                        }
                    },
                    specular = {
                        val progress = dampedDragAnimation.pressProgress
                        LiquidSpecular.Ambient.copy(
                            width = LiquidSpecular.Ambient.width / 1.5f,
                            blurRadius = LiquidSpecular.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    depthShadow = {
                        LiquidDepthShadow(
                            radius = 4.dp,
                            color = Color.Black.copy(alpha = 0.05f)
                        )
                    },
                    depthInset = {
                        val progress = dampedDragAnimation.pressProgress
                        LiquidDepthInset(
                            radius = 4.dp * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 50f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress))
                    }
                )
                .size(40.dp, 24.dp)
        )
    }
}
