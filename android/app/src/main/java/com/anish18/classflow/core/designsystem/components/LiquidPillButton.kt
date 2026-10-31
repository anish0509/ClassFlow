package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.engine.glassSurface
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule

private val CapsuleShape = Capsule()

/**
 * Authentic Apple iOS Liquid Glass Pill Button.
 *
 * Provides liquid physics identical to the Add action button:
 * - Dynamic interior illumination hotspot that tracks finger position
 * - Fluid translation with rubber-band damping on hold & drag
 * - Directional scaling and stretching along drag direction
 * - Snap-back spring release and micro-haptic tap triggers
 */
@Composable
fun LiquidPillButton(
    text: String,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    backdrop: Backdrop = LocalBackdrop.current,
    tint: Color = if (ThemeState.isDark) Color.White else Color.Black
) {
    val haptic = LocalHapticFeedback.current
    val engineBackdrop = remember(backdrop) { backdrop.asGlassEngineBackdrop() }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                onPositioned(coordinates.boundsInRoot())
            }
            .graphicsLayer {
                alpha = if (isVisible) 1f else 0f
            }
            .glassSurface(
                shape = CapsuleShape,
                backdrop = engineBackdrop,
                tint = if (ThemeState.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f),
                dragging = true,
                stretching = true,
                interactiveHighlight = true
            )
            .border(
                0.8.dp,
                if (ThemeState.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f),
                CapsuleShape
            )
            .pointerInput(Unit) {
                detectTapGestures {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics {
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = text,
                color = tint,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
