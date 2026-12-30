package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import org.intellij.lang.annotations.Language
import com.anish18.classflow.core.designsystem.glass.agsl.internal.LiquidPressRippleShader
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.engine.asComposeShader
import com.anish18.classflow.core.designsystem.glass.engine.isRuntimeShaderSupported
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Language("AGSL")
private const val BUTTON_ILLUMINATION_SHADER = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float innerEdge = radius * 0.35;
    float outerEdge = max(radius, innerEdge + 0.001);
    float intensity = 1.0 - smoothstep(innerEdge, outerEdge, distance(coord, position));
    return color * intensity;
}"""

private val ButtonPressSpring = spring(dampingRatio = 0.54f, stiffness = 420f, visibilityThreshold = 0.001f)
private val ButtonReleaseSpring = spring(dampingRatio = 0.45f, stiffness = 310f, visibilityThreshold = 0.001f)
private val ButtonPositionReleaseSpring = spring(
    dampingRatio = 0.46f,
    stiffness = 320f,
    visibilityThreshold = Offset.VisibilityThreshold
)

/**
 * Shared native glass interactive Liquid Glass button motion & illumination state.
 *
 * Drives three synchronized tactile effects on press, hold, and drag:
 * 1. Optical glass swell (`pressProgress`) on touch down.
 * 2. Elastic rubber-band translation (`dragOffset`) & volume-conserving directional jelly stretch.
 * 3. Live AGSL radial fingertip illumination clipped accurately to the button's [Shape].
 */
@Stable
class LiquidGlassButtonMotion(
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    private val isDarkProvider: () -> Boolean,
    private val pressLiftPx: Float,
    private val maxTravelPx: Float,
    private val dragResponse: Float,
    private val stretchAmount: Float,
    private val glowIntensity: Float,
    private val hapticOnPress: Boolean,
    private val cancelMarginPx: Float,
) {
    private val pressProgressAnim = Animatable(0f, 0.001f)
    private val dragOffsetAnim = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var pointerPos by mutableStateOf(Offset.Zero)
    private var elementSize = Size.Zero
    private var draggedOut by mutableStateOf(false)
    private var lastTx = 0f
    private var lastTy = 0f
    private var lastScaleX = 1f
    private var lastScaleY = 1f

    private val illuminationShader: RuntimeShader? =
        if (isRuntimeShaderSupported()) {
            try {
                val source = LiquidPressRippleShader.takeIf { it.isNotBlank() } ?: BUTTON_ILLUMINATION_SHADER
                RuntimeShader(source).takeIf { it.isUsable }
            } catch (_: RuntimeException) {
                null
            }
        } else {
            null
        }
    private val illuminationBrush: ShaderBrush? =
        if (isRuntimeShaderSupported() && illuminationShader?.isUsable == true) {
            ShaderBrush(illuminationShader.asComposeShader())
        } else {
            null
        }
    private val reusableClipPath = Path()
    private var cachedOutlineSize = Size.Zero
    private var cachedShape: Shape? = null

    val pressProgress: Float get() = pressProgressAnim.value
    val dragDelta: Offset get() = dragOffsetAnim.value

    internal fun localToParent(local: Offset): Offset {
        val cx = elementSize.width * 0.5f
        val cy = elementSize.height * 0.5f
        return Offset(
            cx + (local.x - cx) * lastScaleX + lastTx,
            cy + (local.y - cy) * lastScaleY + lastTy
        )
    }

    internal fun parentToLocal(parent: Offset): Offset {
        val cx = elementSize.width * 0.5f
        val cy = elementSize.height * 0.5f
        val sx = lastScaleX.coerceAtLeast(0.01f)
        val sy = lastScaleY.coerceAtLeast(0.01f)
        return Offset(
            cx + (parent.x - lastTx - cx) / sx,
            cy + (parent.y - lastTy - cy) / sy
        )
    }

    /**
     * Applies pixel-balanced Liquid Glass swell, rubber-band finger follow, and aspect-safe
     * jelly stretch inside any `drawLiquidGlass`, `drawBackdrop`, or `graphicsLayer` `layerBlock`.
     */
    fun GraphicsLayerScope.applyTransform(extraScale: Float = 1f) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            scaleX = extraScale
            scaleY = extraScale
            lastTx = 0f
            lastTy = 0f
            lastScaleX = extraScale
            lastScaleY = extraScale
            return
        }

        val minDim = min(w, h)
        val progress = pressProgressAnim.value.coerceIn(0f, 1.35f)
        val activeMultiplier = if (draggedOut) 0.40f else 1f
        // Normalize swell in pixels so wide pills grow evenly instead of ballooning sideways.
        val swellPx = min(pressLiftPx, minDim * 0.085f) * progress * activeMultiplier
        val baseScaleX = ((w + swellPx) / w) * extraScale
        val baseScaleY = ((h + swellPx) / h) * extraScale

        val travelCap = min(maxTravelPx, minDim * 0.42f).coerceAtLeast(1f)
        val delta = dragOffsetAnim.value
        val tx = travelCap * tanh(dragResponse * delta.x / travelCap)
        val ty = travelCap * tanh(dragResponse * delta.y / travelCap)
        translationX = tx
        translationY = ty

        val pull = (hypot(tx, ty) / travelCap).coerceIn(0f, 1.15f)
        val outScaleX: Float
        val outScaleY: Float
        if (pull > 0.004f && stretchAmount > 0f) {
            val angle = atan2(ty, tx)
            val cos2 = cos(angle).let { it * it }
            val sin2 = sin(angle).let { it * it }
            val stretchPx = minDim * stretchAmount * pull
            outScaleX = (baseScaleX + (stretchPx * (cos2 - 0.42f * sin2)) / w).coerceAtLeast(0.88f)
            outScaleY = (baseScaleY + (stretchPx * (sin2 - 0.42f * cos2)) / h).coerceAtLeast(0.88f)
        } else {
            outScaleX = baseScaleX
            outScaleY = baseScaleY
        }
        scaleX = outScaleX
        scaleY = outScaleY
        lastTx = tx
        lastTy = ty
        lastScaleX = outScaleX
        lastScaleY = outScaleY
    }

    /**
     * Draws fingertip-tracking spotlight clipped cleanly to [shape], tuned separately for light
     * and dark glass so white pills show clear tactile depth instead of clipping to flat white.
     */
    internal fun Modifier.applyHighlight(shape: () -> Shape): Modifier = drawWithContent {
        drawContent()
        elementSize = size
        val rawProgress = pressProgressAnim.value
        val dimFactor = if (draggedOut) 0.30f else 1f
        val progress = rawProgress * dimFactor
        if (progress <= 0.002f) return@drawWithContent

        val resolvedShape = shape()
        if (cachedShape != resolvedShape || cachedOutlineSize != size) {
            cachedShape = resolvedShape
            cachedOutlineSize = size
            reusableClipPath.reset()
            outlineToPath(resolvedShape.createOutline(size, layoutDirection, this), reusableClipPath)
        }
        val isDark = isDarkProvider()
        val litPos = Offset(
            pointerPos.x.fastCoerceIn(0f, size.width.coerceAtLeast(1f)),
            pointerPos.y.fastCoerceIn(0f, size.height.coerceAtLeast(1f))
        )
        val lightRadius = (size.minDimension * 1.45f).coerceAtLeast(1f)

        clipPath(reusableClipPath) {
            if (isDark) {
                val washAlpha = 0.055f
                val radialAlpha = glowIntensity * 0.78f * progress
                drawRect(Color.White.copy(alpha = washAlpha * progress), blendMode = BlendMode.Plus)
                val shader = illuminationShader
                val brush = illuminationBrush
                if (shader != null && brush != null && isRuntimeShaderSupported()) {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setColorUniform("color", Color.White.copy(alpha = radialAlpha))
                    shader.setFloatUniform("radius", lightRadius)
                    shader.setFloatUniform("position", litPos.x, litPos.y)
                    drawRect(brush, blendMode = BlendMode.Plus)
                } else {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = radialAlpha), Color.Transparent),
                            center = litPos,
                            radius = lightRadius
                        ),
                        blendMode = BlendMode.Plus
                    )
                }
            } else {
                // Light-mode glass needs subtle cool contact shading so presses don't wash out white.
                drawRect(Color(0xFF0B1220).copy(alpha = 0.048f * progress))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.50f * progress),
                            Color.Transparent
                        ),
                        center = litPos,
                        radius = lightRadius
                    )
                )
            }
        }
    }

    internal fun onPressDown(localPosition: Offset) {
        pointerPos = localPosition
        draggedOut = false
        if (hapticOnPress) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        scope.launch {
            launch { pressProgressAnim.animateTo(1f, ButtonPressSpring) }
            launch { dragOffsetAnim.snapTo(Offset.Zero) }
        }
    }

    internal fun onDragMove(localPosition: Offset, parentPosition: Offset, delta: Offset, canCancelOutside: Boolean) {
        pointerPos = localPosition
        if (canCancelOutside && elementSize.width > 0f && elementSize.height > 0f) {
            val outside = parentPosition.x < -cancelMarginPx ||
                parentPosition.y < -cancelMarginPx ||
                parentPosition.x > elementSize.width + cancelMarginPx ||
                parentPosition.y > elementSize.height + cancelMarginPx
            if (outside != draggedOut) draggedOut = outside
        }
        scope.launch {
            dragOffsetAnim.snapTo(delta)
        }
    }

    internal fun release() {
        draggedOut = false
        scope.launch {
            launch { pressProgressAnim.animateTo(0f, ButtonReleaseSpring) }
            launch { dragOffsetAnim.animateTo(Offset.Zero, ButtonPositionReleaseSpring) }
        }
    }

    internal fun isReleaseInside(parentPosition: Offset): Boolean {
        val w = elementSize.width
        val h = elementSize.height
        if (w <= 0f || h <= 0f) return true
        return parentPosition.x >= -cancelMarginPx &&
            parentPosition.y >= -cancelMarginPx &&
            parentPosition.x <= w + cancelMarginPx &&
            parentPosition.y <= h + cancelMarginPx
    }
}

@Composable
fun rememberLiquidGlassButtonMotion(
    pressLift: Dp = 4.dp,
    maxTravel: Dp = 14.dp,
    dragResponse: Float = 0.28f,
    stretchAmount: Float = 0.085f,
    glowIntensity: Float = 0.22f,
    hapticOnPress: Boolean = true,
    cancelMargin: Dp = 36.dp,
): LiquidGlassButtonMotion {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val isDarkState = rememberUpdatedState(isDark)
    val pressLiftPx = with(density) { pressLift.toPx() }
    val maxTravelPx = with(density) { maxTravel.toPx() }
    val cancelMarginPx = with(density) { cancelMargin.toPx() }

    return remember(scope, haptic, density, pressLiftPx, maxTravelPx, dragResponse, stretchAmount, glowIntensity, hapticOnPress, cancelMarginPx) {
        LiquidGlassButtonMotion(
            scope = scope,
            haptic = haptic,
            isDarkProvider = { isDarkState.value },
            pressLiftPx = pressLiftPx,
            maxTravelPx = maxTravelPx,
            dragResponse = dragResponse,
            stretchAmount = stretchAmount,
            glowIntensity = glowIntensity,
            hapticOnPress = hapticOnPress,
            cancelMarginPx = cancelMarginPx,
        )
    }
}

/**
 * Attaches unified tap + hold + rubber-band drag gesture & accessibility semantics to a glass button.
 *
 * When [consumesDrag] is true (floating orbs, header actions, dialog buttons), dragging past
 * `touchSlop` keeps full finger tracking without leaking stray drags underneath and supports
 * drag-outside cancel like native buttons. Set [consumesDrag] = false inside scrollable lists so
 * vertical scrolling yields cleanly to the parent scroll container.
 */
fun Modifier.liquidGlassButtonInput(
    motion: LiquidGlassButtonMotion,
    enabled: Boolean = true,
    consumesDrag: Boolean = true,
    contentDescription: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestConsumesDrag by rememberUpdatedState(consumesDrag)
    val latestOnClick by rememberUpdatedState(onClick)

    this
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (contentDescription != null) {
                this.contentDescription = contentDescription
            }
            if (!latestEnabled) disabled()
            this.onClick(label = contentDescription) {
                if (latestEnabled) {
                    latestOnClick()
                    true
                } else {
                    false
                }
            }
        }
        .pointerInput(motion) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                if (!latestEnabled) return@awaitEachGesture

                val pointerId = down.id
                // Convert to stationary parent coordinates so button translation never causes jitter.
                val startParentPos = motion.localToParent(down.position)
                var crossedSlop = false
                motion.onPressDown(down.position)

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.fastFirstOrNull { it.id == pointerId }
                    if (change == null) {
                        motion.release()
                        break
                    }

                    if (!latestConsumesDrag && change.isConsumed) {
                        motion.release()
                        break
                    }

                    val curParentPos = motion.localToParent(change.position)
                    if (change.changedToUpIgnoreConsumed()) {
                        val shouldClick = !change.isConsumed && motion.isReleaseInside(curParentPos)
                        if (shouldClick) {
                            change.consume()
                            motion.release()
                            latestOnClick()
                        } else {
                            motion.release()
                        }
                        break
                    }

                    val totalDelta = curParentPos - startParentPos
                    if (!crossedSlop && totalDelta.getDistance() > touchSlop) {
                        crossedSlop = true
                    }
                    if (crossedSlop && latestConsumesDrag) {
                        change.consume()
                    }
                    motion.onDragMove(
                        localPosition = motion.parentToLocal(curParentPos),
                        parentPosition = curParentPos,
                        delta = totalDelta,
                        canCancelOutside = latestConsumesDrag
                    )
                }
            }
        }
}

/**
 * Draws fingertip-tracking spotlight clipped cleanly to [shape] using [motion].
 */
fun Modifier.liquidGlassButtonHighlight(
    motion: LiquidGlassButtonMotion,
    shape: () -> Shape
): Modifier = with(motion) { applyHighlight(shape) }

private fun outlineToPath(outline: Outline, out: Path) {
    when (outline) {
        is Outline.Rectangle -> out.addRect(outline.rect)
        is Outline.Rounded -> out.addRoundRect(outline.roundRect)
        is Outline.Generic -> out.addPath(outline.path)
    }
}
