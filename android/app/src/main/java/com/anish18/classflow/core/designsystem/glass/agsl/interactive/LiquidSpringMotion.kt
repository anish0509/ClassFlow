package com.anish18.classflow.core.designsystem.glass.agsl.interactive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Spring-based drag controller for glass sliders, toggles, and tab indicators.
 *
 * Manages value animation, press scale, and velocity tracking. Attach [modifier] to
 * the draggable surface and read [value], [pressProgress], and [scaleX]/[scaleY] in
 * glass effect blocks.
 *
 * @param initialValue Starting value within [valueRange].
 * @param initialScale Resting scale factor applied while not pressed.
 * @param pressedScale Scale factor while the user is dragging.
 */
class LiquidSpringMotion(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    val onDragStarted: LiquidSpringMotion.(position: Offset) -> Unit,
    val onDragStopped: LiquidSpringMotion.() -> Unit,
    val onDrag: LiquidSpringMotion.(size: IntSize, dragAmount: Offset) -> Unit,
    val pressedScaleY: Float = pressedScale,
) {

    private val valueAnimationSpec =
        spring(0.68f, 360f, visibilityThreshold)
    private val dragTrackingSpec =
        spring(0.88f, 1300f, visibilityThreshold)
    private val velocityAnimationSpec =
        spring(0.55f, 320f, visibilityThreshold * 8f)
    private val pressProgressAnimationSpec =
        spring(0.82f, 420f, 0.001f)
    private val scaleXAnimationSpec =
        spring(0.64f, 380f, 0.001f)
    private val scaleYAnimationSpec =
        spring(0.64f, 380f, 0.001f)

    private val valueAnimation =
        Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation =
        Animatable(0f, 5f)
    private val pressProgressAnimation =
        Animatable(0f, 0.001f)
    private val scaleXAnimation =
        Animatable(initialScale, 0.001f)
    private val scaleYAnimation =
        Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val progress: Float
        get() = (value - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    /** Reads all animated properties for [snapshotFlow] observers. */
    fun animationSnapshot(): Float {
        pressProgress
        scaleX
        scaleY
        velocity
        return value
    }

    val modifier: Modifier = Modifier.pointerInput(Unit) {
        inspectLiquidDragGestures(
            onDragStart = { down ->
                onDragStarted(down.position)
                press()
            },
            onDragEnd = {
                onDragStopped()
                release()
            },
            onDragCancel = {
                onDragStopped()
                release()
            }
        ) { change, dragAmount ->
            onDrag(size, dragAmount)
        }
    }

    fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScaleY, scaleYAnimationSpec) }
        }
    }

    fun release() {
        animationScope.launch {
            withFrameNanos { }
            if (abs(value - targetValue) > 0.16f) {
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) <= 0.16f }
                    .first()
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
            launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
        }
    }

    fun snapDragValue(value: Float, dragVelocityPxPerTab: Float = 0f) {
        val targetValue = value.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.snapTo(targetValue)
            if (abs(dragVelocityPxPerTab) > 0.01f) {
                velocityAnimation.snapTo(dragVelocityPxPerTab.coerceIn(-25f, 25f))
            } else {
                updateVelocity(snap = true)
            }
        }
    }

    fun updateValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimation.snapTo(targetValue)
                updateVelocity(snap = true)
            }
        }
    }

    fun snapToValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.snapTo(targetValue)
            updateVelocity(snap = true)
        }
    }

    fun animateToValue(value: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                val targetValue = value.coerceIn(valueRange)
                val traveling = abs(valueAnimation.value - targetValue) > 0.08f
                if (traveling) press()
                launch {
                    valueAnimation.animateTo(targetValue, valueAnimationSpec) {
                        updateVelocity()
                    }
                }
                if (traveling) release()
            }
        }
    }

    private fun updateVelocity(snap: Boolean = false) {
        velocityTracker.addPosition(
            System.currentTimeMillis(),
            Offset(value, 0f)
        )
        val targetVelocity =
            velocityTracker.calculateVelocity().x / (valueRange.endInclusive - valueRange.start)
        animationScope.launch {
            if (snap) {
                velocityAnimation.snapTo(targetVelocity)
            } else {
                velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec)
            }
        }
    }
}
