package com.anish18.classflow.core.designsystem.glass.engine.interaction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.glass.engine.RuntimeShader
import com.anish18.classflow.core.designsystem.glass.engine.asComposeShader
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.engine.highlight.HighlightStyle
import com.anish18.classflow.core.designsystem.glass.engine.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.intellij.lang.annotations.Language
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

@Language("AGSL")
private const val ILLUMINATION_SHADER = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float intensity = smoothstep(radius, radius * 0.5, distance(coord, position));
    return color * intensity;
}"""

private const val MinimumRelativeStretch = 0.06f

@Stable
public class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
    private val glowColor: Color = Color.White,
    private val glowIntensity: Float = 0.15f,
    private val dragScaleAmount: Dp = 4.dp,
    private val dragResponse: Float = 0.15f,
    private val tracksConsumedDrags: Boolean = false
) {

    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero

    private var elementSize: Size = Size.Zero

    private val shader: RuntimeShader? =
        if (isRuntimeShaderSupported()) RuntimeShader(ILLUMINATION_SHADER) else null

    public val pressProgress: Float get() = pressProgressAnimation.value

    public val offset: Offset get() = positionAnimation.value - startPosition

    public val pointer: Offset get() = positionAnimation.value

    public val pointerFromCenter: Offset
        get() = positionAnimation.value - Offset(elementSize.width / 2f, elementSize.height / 2f)

    public fun dynamicHighlight(width: Dp = 1.dp, color: Color = Color.White.copy(alpha = 0.75f)): Highlight =
        Highlight(
            width = width,
            style = HighlightStyle.Dynamic(
                color = color,
                pointer = pointerFromCenter,
                focus = pressProgress
            )
        )

    public fun dragTranslation(size: Size): Offset {
        if (!size.isSpecified) return Offset.Zero
        val maxOffset = size.minDimension
        if (maxOffset <= 0f) return Offset.Zero
        val offset = offset
        return Offset(
            maxOffset * tanh(dragResponse * offset.x / maxOffset),
            maxOffset * tanh(dragResponse * offset.y / maxOffset)
        )
    }

    public fun dragScale(size: Size, density: Density): Offset {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return Offset(1f, 1f)

        val growth = maxOf(
            with(density) { dragScaleAmount.toPx() },
            size.minDimension * MinimumRelativeStretch
        )
        val base = lerp(1f, 1f + growth / height, pressProgressAnimation.value)
        val maxDragScale = growth / height

        val offset = offset
        val offsetAngle = atan2(offset.y, offset.x)
        return Offset(
            base + maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                (width / height).fastCoerceAtMost(1f),
            base + maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                (height / width).fastCoerceAtMost(1f)
        )
    }

    public fun GraphicsLayerScope.applyDragTransform() {
        if (size.width <= 0f || size.height <= 0f) return

        val translation = dragTranslation(size)
        translationX = translation.x
        translationY = translation.y

        if (!stretches) return

        val scale = dragScale(size, this)
        scaleX = scale.x
        scaleY = scale.y
    }

    public val modifier: Modifier = Modifier.drawWithContent {
        elementSize = size
        val progress = pressProgressAnimation.value

        if (progress > 0f) {
            val shader = shader
            if (isRuntimeShaderSupported() && shader != null && shader.isUsable) {
                drawRect(glowColor.copy(alpha = 0.08f * progress), blendMode = BlendMode.Plus)

                val litPosition = position(size, positionAnimation.value)
                shader.apply {
                    setFloatUniform("size", size.width, size.height)
                    setColorUniform("color", glowColor.copy(alpha = glowIntensity * progress))
                    setFloatUniform("radius", size.minDimension * 1.5f)
                    setFloatUniform(
                        "position",
                        litPosition.x.fastCoerceIn(0f, size.width),
                        litPosition.y.fastCoerceIn(0f, size.height)
                    )
                }
                drawRect(ShaderBrush(shader.asComposeShader()), blendMode = BlendMode.Plus)
            } else {
                drawRect(glowColor.copy(alpha = 0.25f * progress), blendMode = BlendMode.Plus)
            }
        }

        drawContent()
    }

    internal var consumesDrag: Boolean = false

    internal var stretches: Boolean = true

    private var travelled: Offset = Offset.Zero

    private var crossedSlop: Boolean = false

    public val gestureModifier: Modifier = Modifier.pointerInput(animationScope) {
        val touchSlop = viewConfiguration.touchSlop
        inspectDragGestures(
            onDragStart = { down ->
                startPosition = down.position
                travelled = Offset.Zero
                crossedSlop = false
                animationScope.launch {
                    launch { positionAnimation.snapTo(startPosition) }
                    launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                }
            },
            onDragEnd = { release() },
            onDragCancel = { release() },
            stopOnConsumed = !tracksConsumedDrags
        ) { change, dragAmount ->
            if (dragAmount != Offset.Zero) {
                travelled += dragAmount
                if (!crossedSlop && travelled.getDistance() > touchSlop) {
                    crossedSlop = true
                }
                if (consumesDrag && crossedSlop) {
                    change.consume()
                }
            }
            animationScope.launch { positionAnimation.snapTo(change.position) }
        }
    }

    private fun release() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
        }
    }
}

@Composable
public fun rememberInteractiveHighlight(
    position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
    glowColor: Color = Color.White,
    glowIntensity: Float = 0.15f,
    dragScaleAmount: Dp = 4.dp,
    dragResponse: Float = 0.15f,
    tracksConsumedDrags: Boolean = false
): InteractiveHighlight {
    val animationScope = rememberCoroutineScope()
    return remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = position,
            glowColor = glowColor,
            glowIntensity = glowIntensity,
            dragScaleAmount = dragScaleAmount,
            dragResponse = dragResponse,
            tracksConsumedDrags = tracksConsumedDrags
        )
    }
}
