package com.anish18.classflow.core.designsystem.glass.agsl.interactive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
    valueDampingRatio: Float = 0.62f,
    valueStiffness: Float = 350f,
    pressDampingRatio: Float = 0.58f,
    pressStiffness: Float = 400f,
    releaseDampingRatio: Float = pressDampingRatio,
    releaseStiffness: Float = pressStiffness,
    private val releaseWaitThreshold: Float = 0.18f,
) {

    private val valueAnimationSpec =
        spring(valueDampingRatio, valueStiffness, visibilityThreshold)
    private val velocityAnimationSpec =
        spring(0.55f, 320f, visibilityThreshold * 8f)
    private val pressProgressAnimationSpec =
        spring(pressDampingRatio, pressStiffness, 0.001f)
    private val releaseProgressAnimationSpec =
        spring(releaseDampingRatio, releaseStiffness, 0.001f)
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
    private val dragVelocityState = mutableFloatStateOf(0f)
    private var dragTargetValue = initialValue
    private var activeDragJob: Job? = null
    private var pressJob: Job? = null
    private var releaseJob: Job? = null
    private var isTraveling = false

    val value: Float get() = valueAnimation.value
    val dragVelocity: Float get() = dragVelocityState.floatValue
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
        ) { _, dragAmount ->
            onDrag(size, dragAmount)
        }
    }

    fun press(targetProgress: Float = 1f) {
        val clamped = targetProgress.coerceIn(0f, 1f)
        velocityTracker.resetTracking()
        releaseJob?.cancel()
        releaseJob = null
        pressJob?.cancel()
        pressJob = animationScope.launch {
            launch { pressProgressAnimation.animateTo(clamped, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale + (pressedScale - initialScale) * clamped, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale + (pressedScaleY - initialScale) * clamped, scaleYAnimationSpec) }
        }
    }

    fun release(waitForTarget: Float = targetValue, waitThreshold: Float = releaseWaitThreshold) {
        activeDragJob?.cancel()
        activeDragJob = null
        if (!isTraveling) {
            dragVelocityState.floatValue = 0f
        }
        releaseJob?.cancel()
        releaseJob = animationScope.launch {
            withFrameNanos { }
            if (isTraveling && abs(valueAnimation.value - waitForTarget) > waitThreshold) {
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - waitForTarget) <= waitThreshold || !isTraveling }
                    .first()
            }
            pressJob?.cancel()
            pressJob = null
            launch {
                pressProgressAnimation.animateTo(
                    targetValue = 0f,
                    animationSpec = releaseProgressAnimationSpec,
                    initialVelocity = pressProgressAnimation.velocity,
                )
            }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
            launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
        }
    }

    /** Updates drag target and advances a single persistent vsync spring loop without touch-rate starvation. */
    fun trackDragValue(value: Float) {
        val clamped = value.coerceIn(valueRange)
        dragTargetValue = clamped
        if (activeDragJob?.isActive == true) return
        isTraveling = false
        val job = animationScope.launch {
            val currentJob = coroutineContext[Job]
            try {
                mutatorMutex.mutate {
                    var lastNanos = 0L
                    var vel = dragVelocityState.floatValue
                    val omega = 38f
                    val damping = 2f * 0.82f * omega
                    while (coroutineContext.isActive && activeDragJob === currentJob) {
                        val now = withFrameNanos { it }
                        if (lastNanos == 0L) {
                            lastNanos = now
                            continue
                        }
                        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                        lastNanos = now
                        val target = dragTargetValue
                        var pos = valueAnimation.value
                        val subSteps = 4
                        val subDt = dt / subSteps
                        repeat(subSteps) {
                            val acc = (target - pos) * (omega * omega) - vel * damping
                            vel += acc * subDt
                            pos += vel * subDt
                        }
                        val clampedPos = pos.coerceIn(valueRange)
                        if (clampedPos != pos) {
                            vel = 0f
                        }
                        dragVelocityState.floatValue = vel
                        valueAnimation.snapTo(clampedPos)
                        velocityAnimation.snapTo(vel)
                    }
                }
            } finally {
                if (activeDragJob === currentJob) {
                    activeDragJob = null
                }
            }
        }
        activeDragJob = job
    }

    fun snapDragValue(value: Float, dragVelocityPxPerTab: Float = 0f) {
        val targetValue = value.coerceIn(valueRange)
        activeDragJob?.cancel()
        activeDragJob = null
        isTraveling = false
        dragTargetValue = targetValue
        dragVelocityState.floatValue = 0f
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimation.snapTo(targetValue)
                if (abs(dragVelocityPxPerTab) > 0.01f) {
                    velocityAnimation.snapTo(dragVelocityPxPerTab.coerceIn(-25f, 25f))
                } else {
                    updateVelocity(snap = true)
                }
            }
        }
    }

    fun updateValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        activeDragJob?.cancel()
        activeDragJob = null
        isTraveling = false
        dragTargetValue = targetValue
        dragVelocityState.floatValue = 0f
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimation.snapTo(targetValue)
                updateVelocity(snap = true)
            }
        }
    }

    fun snapToValue(value: Float) {
        val targetValue = value.coerceIn(valueRange)
        activeDragJob?.cancel()
        activeDragJob = null
        isTraveling = false
        dragTargetValue = targetValue
        dragVelocityState.floatValue = 0f
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimation.snapTo(targetValue)
                updateVelocity(snap = true)
            }
        }
    }

    fun animateToValue(
        value: Float,
        initialVelocity: Float = dragVelocityState.floatValue,
        liftLoupe: Boolean = true,
        liftPeak: Float = 0.94f,
        glideDelayMs: Long = 0L,
    ) {
        val targetValue = value.coerceIn(valueRange)
        activeDragJob?.cancel()
        activeDragJob = null
        dragTargetValue = targetValue
        val travelDistance = abs(valueAnimation.value - targetValue)
        val traveling = travelDistance > 0.08f
        val shouldPress = liftLoupe && traveling
        val shouldRelease = shouldPress ||
            pressJob?.isActive == true ||
            pressProgressAnimation.targetValue > 0.01f ||
            pressProgressAnimation.value > 0.01f
        val dropThreshold = if (shouldPress) {
            (travelDistance * 0.42f).coerceAtLeast(releaseWaitThreshold)
        } else {
            releaseWaitThreshold
        }
        isTraveling = traveling
        animationScope.launch {
            mutatorMutex.mutate {
                if (shouldPress) {
                    press(targetProgress = liftPeak)
                    // Brief in-place lift anticipation matching iOS 27.2 TabView (frames 0..4).
                    if (glideDelayMs > 0L) delay(glideDelayMs)
                }
                if (shouldRelease) release(waitForTarget = targetValue, waitThreshold = dropThreshold)
                try {
                    valueAnimation.animateTo(
                        targetValue = targetValue,
                        animationSpec = valueAnimationSpec,
                        initialVelocity = initialVelocity
                    ) {
                        dragVelocityState.floatValue = velocity
                        updateVelocity()
                    }
                } finally {
                    isTraveling = false
                    dragVelocityState.floatValue = 0f
                }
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
