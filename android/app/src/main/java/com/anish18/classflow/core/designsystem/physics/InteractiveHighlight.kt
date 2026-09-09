package com.anish18.classflow.core.designsystem.physics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun rememberInteractiveHighlight(
    position: (Size, Offset) -> Offset = { size, offset -> offset }
): InteractiveHighlight {
    val coroutineScope = rememberCoroutineScope()
    return remember(coroutineScope, position) {
        InteractiveHighlight(coroutineScope, position)
    }
}

@Stable
class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (Size, Offset) -> Offset = { size, offset -> offset }
) {
    var isPressed: Boolean by mutableStateOf(false)
        private set

    private val pressProgressAnimatable = Animatable(0f)
    val pressProgress: Float
        get() = pressProgressAnimatable.value

    var offset: Offset by mutableStateOf(Offset.Zero)
        private set

    val modifier: Modifier = Modifier.pointerInput(Unit) {
        detectTapGestures(
            onPress = { touchOffset ->
                isPressed = true
                offset = touchOffset - Offset(size.width / 2f, size.height / 2f)
                animationScope.launch {
                    pressProgressAnimatable.animateTo(
                        1f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                tryAwaitRelease()
                isPressed = false
                animationScope.launch {
                    pressProgressAnimatable.animateTo(
                        0f,
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
        )
    }

    val gestureModifier: Modifier = Modifier.pointerInput(Unit) {
        detectDragGestures(
            onDragStart = { startOffset ->
                isPressed = true
                offset = startOffset - Offset(size.width / 2f, size.height / 2f)
            },
            onDragEnd = {
                isPressed = false
                offset = Offset.Zero
            },
            onDragCancel = {
                isPressed = false
                offset = Offset.Zero
            },
            onDrag = { change, dragAmount ->
                change.consume()
                offset += dragAmount
            }
        )
    }
}
