package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import com.anish18.classflow.core.designsystem.glass.engine.glassSurface
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule

private val CapsuleShape = Capsule()

/**
 * Authentic Apple iOS Liquid Glass Attendance Status Badge Button.
 *
 * Provides liquid physics matching the Add action button:
 * - Dynamic interior illumination hotspot tracking finger position
 * - Fluid translation with rubber-band damping on hold & drag
 * - Directional scaling and stretching along drag direction
 * - Snap-back spring release and micro-haptic tap triggers
 */
@Composable
fun LiquidAttendanceBadge(
    badgeText: String,
    badgeColor: Color,
    badgeBgColor: Color,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    isOngoing: Boolean = false,
    liveGlowScale: Float = 1f,
    liveGlowAlpha: Float = 0f,
    pulseAlpha: Float = 1f,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val haptic = LocalHapticFeedback.current
    val engineBackdrop = remember(backdrop) { backdrop.asGlassEngineBackdrop() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(top = 1.dp)
            .onGloballyPositioned { coordinates ->
                onPositioned(coordinates.boundsInRoot())
            }
            .graphicsLayer {
                alpha = if (isVisible) 1f else 0f
            }
    ) {
        if (isOngoing) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = liveGlowScale
                        scaleY = liveGlowScale
                        alpha = liveGlowAlpha
                    }
                    .background(WaterBlue.copy(alpha = 0.35f), CapsuleShape)
                    .border(1.dp, WaterBlue.copy(alpha = 0.8f), CapsuleShape)
            )
        }

        Box(
            modifier = Modifier
                .glassSurface(
                    shape = CapsuleShape,
                    backdrop = engineBackdrop,
                    tint = badgeBgColor,
                    dragging = true,
                    stretching = true,
                    interactiveHighlight = true
                )
                .border(1.dp, badgeColor.copy(alpha = 0.25f), CapsuleShape)
                .pointerInput(Unit) {
                    detectTapGestures {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                }
                .padding(horizontal = 10.dp, vertical = 4.5.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = "Mark attendance: $badgeText"
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isOngoing) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .graphicsLayer { alpha = pulseAlpha }
                            .background(Color.Red, RoundedCornerShape(100.dp))
                    )
                }
                Text(
                    text = badgeText.uppercase(),
                    color = badgeColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
