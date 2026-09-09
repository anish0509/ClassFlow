package com.anish18.classflow.core.designsystem.physics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun rememberDampedDragAnimation(
    initialValue: Float = 0f,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChanged: (Float) -> Unit = {}
): DampedDragAnimation {
    val scope = rememberCoroutineScope()
    return remember(scope, initialValue, valueRange) {
        DampedDragAnimation(scope, initialValue, valueRange, onValueChanged)
    }
}

@Stable
class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val onValueChanged: (Float) -> Unit
) {
    private val animatable = Animatable(initialValue)
    val value: Float get() = animatable.value

    var isDragging: Boolean by mutableStateOf(false)
        private set

    var velocity: Float by mutableFloatStateOf(0f)
        private set

    val pressProgress: Float get() = if (isDragging) 1f else 0f

    fun animateToValue(target: Float) {
        animationScope.launch {
            animatable.animateTo(
                target.coerceIn(valueRange.start, valueRange.endInclusive),
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
            )
            onValueChanged(animatable.value)
        }
    }

    fun snapToValue(target: Float) {
        animationScope.launch {
            animatable.snapTo(target.coerceIn(valueRange.start, valueRange.endInclusive))
            onValueChanged(animatable.value)
        }
    }
}
