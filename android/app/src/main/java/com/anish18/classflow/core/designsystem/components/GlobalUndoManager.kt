package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class UndoAction(
    val id: String = java.util.UUID.randomUUID().toString(),
    val message: String,
    val onUndo: suspend () -> Unit,
    val timestamp: Long = System.currentTimeMillis()
)

@Singleton
class GlobalUndoManager @Inject constructor() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var autoDismissJob: Job? = null

    private val _currentUndoAction = MutableStateFlow<UndoAction?>(null)
    val currentUndoAction: StateFlow<UndoAction?> = _currentUndoAction.asStateFlow()

    fun triggerUndo(message: String, onUndo: suspend () -> Unit) {
        autoDismissJob?.cancel()
        val action = UndoAction(message = message, onUndo = onUndo)
        _currentUndoAction.value = action

        autoDismissJob = scope.launch {
            delay(5000L)
            if (_currentUndoAction.value?.id == action.id) {
                _currentUndoAction.value = null
            }
        }
    }

    fun executeUndo() {
        val action = _currentUndoAction.value ?: return
        autoDismissJob?.cancel()
        _currentUndoAction.value = null
        scope.launch {
            try {
                action.onUndo()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun dismissUndo() {
        autoDismissJob?.cancel()
        _currentUndoAction.value = null
    }

    fun clear() {
        autoDismissJob?.cancel()
        autoDismissJob = null
        _currentUndoAction.value = null
    }
}

val LocalUndoManager = compositionLocalOf<GlobalUndoManager?> { null }

/**
 * iOS 27 Fluid Spec:
 * Compact Floating Undo Tinted Liquid Capsule Button :
 * - Uses tinted LiquidButton with real-time backdrop refraction, lens depth, and interactive highlight.
 * - Circular countdown progress ring around the Undo icon that smoothly depletes over 5 seconds.
 * - Entire capsule is clickable with bouncy tactile haptic feedback.
 */
@Composable
fun LiquidGlassUndoButton(
    message: String,
    onUndo: () -> Unit,
    visible: Boolean,
    modifier: Modifier = Modifier,
    actionId: String = message
) {
    val haptic = LocalHapticFeedback.current

    // Timeout countdown progress (1.0f -> 0.0f over 5 seconds)
    val progressAnim = remember(visible, actionId) { Animatable(1f) }

    LaunchedEffect(visible, actionId) {
        if (visible) {
            progressAnim.snapTo(1f)
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 5000, easing = LinearEasing)
            )
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.80f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = spring(
                dampingRatio = 0.65f,
                stiffness = 340f
            )
        ) + slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = 0.65f,
                stiffness = 340f
            )
        ) + fadeIn(tween(180)),
        exit = scaleOut(
            targetScale = 0.80f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = 340f
            )
        ) + slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = 340f
            )
        ) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        LiquidButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onUndo()
            },
            accentColor = NeonBlue,
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Integrated Circular Progress Ring around Undo Icon
                Box(
                    modifier = Modifier.size(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 2.dp.toPx()
                        // Subtle track ring
                        drawCircle(
                            color = Color.White.copy(alpha = 0.25f),
                            style = Stroke(width = strokeWidth)
                        )
                        // Progress arc
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * progressAnim.value,
                            useCenter = false,
                            style = Stroke(
                                width = strokeWidth,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }

                Text(
                    text = if (message.isNotBlank()) "Undo: $message" else "Undo",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
