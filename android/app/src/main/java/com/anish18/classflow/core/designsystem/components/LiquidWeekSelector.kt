package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.group.LiquidGlassGroup
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.engine.highlight.HighlightStyle
import com.anish18.classflow.core.designsystem.glass.engine.glassSurface
import com.anish18.classflow.core.designsystem.glass.engine.shadow.Shadow
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

private val CapsuleShape = Capsule()

/**
 * Authentic Liquid Glass Week / Day Selector with Gooey Metaball Physics.
 *
 * Implements a unified [LiquidGlassGroup] with merge = 0.7f across the 7 day pills:
 * - When selecting or switching days, the active pill stretches like an organic fluid droplet
 *   into the destination day, pulling a viscous liquid neck that thins and snaps cleanly.
 * - When touching and sliding across days, the mercury hotspot trails under the fingertip
 *   with dynamic rim illumination, chromatic aberration, and live refraction along the
 *   connecting neck.
 */
@Composable
fun LiquidWeekSelector(
    weekDays: List<LocalDate>,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val engineBackdrop = remember(backdrop) { backdrop.asGlassEngineBackdrop() }

    val targetDayIndex = remember(weekDays, selectedDate) {
        weekDays.indexOfFirst { it.isEqual(selectedDate) }.coerceAtLeast(0)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val pillWidth = 44.dp
        val pillHeight = 58.dp
        val slotWidth = maxWidth / 7

        val pillWidthPx = with(density) { pillWidth.toPx() }
        val pillHeightPx = with(density) { pillHeight.toPx() }
        val slotWidthPx = with(density) { slotWidth.toPx() }

        fun slotLeftPx(index: Int): Float =
            index * slotWidthPx + (slotWidthPx - pillWidthPx) / 2f

        // Transition animation state between day selections
        var sourceIndex by remember { mutableIntStateOf(targetDayIndex) }
        var destIndex by remember { mutableIntStateOf(targetDayIndex) }
        val transitionProgress = remember { Animatable(1f) }

        LaunchedEffect(targetDayIndex) {
            if (targetDayIndex != destIndex) {
                sourceIndex = destIndex
                destIndex = targetDayIndex
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.72f, // Viscous organic liquid bounce
                        stiffness = 240f      // Crisp tactile responsiveness
                    )
                )
            }
        }

        // Calculate active droplet geometry
        val t = transitionProgress.value
        val isTransitioning = t < 1f && sourceIndex != destIndex

        val leadFactor = (t * 1.35f).coerceIn(0f, 1f)
        val trailFactor = ((t - 0.15f) * 1.25f).coerceIn(0f, 1f)

        val srcLeft = slotLeftPx(sourceIndex)
        val dstLeft = slotLeftPx(destIndex)
        val deltaX = dstLeft - srcLeft

        val leadDropletX = srcLeft + deltaX * leadFactor
        val trailDropletX = srcLeft + deltaX * trailFactor

        // Droplet sizes during stretch
        val leadScale = if (isTransitioning) (0.65f + 0.35f * t).coerceIn(0.65f, 1f) else 1f
        val trailScale = if (isTransitioning) (1f - t * 1.35f).coerceAtLeast(0f) else 0f

        val currentLeadWidth = pillWidth * leadScale
        val currentLeadHeight = pillHeight * leadScale
        val currentTrailWidth = pillWidth * trailScale
        val currentTrailHeight = pillHeight * trailScale

        // Selected capsule fill matching iOS CFTheme.selectedDayCapsuleFill (white dark / blue light)
        val dropletWashColor = if (isDark) {
            Color.White.copy(alpha = 0.92f)
        } else {
            Color(0xFF007AFF)
        }

        // Liquid Glass Group fusing droplets via SDF smooth minimum (merge = 0.7f)
        // Re-keyed on isDark so the initial startup frame transition never caches a light-mode wash.
        key(isDark) {
            LiquidGlassGroup(
                backdrop = engineBackdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pillHeight),
                effects = {
                    blur(8f)
                    lens(
                        refractionHeight = 14f,
                        refractionAmount = 22f,
                        depthEffect = true
                    )
                },
                merge = 0.7f,
                highlight = {
                    Highlight(
                        style = HighlightStyle.Ambient,
                        width = 1.dp,
                        blurRadius = 0.6.dp,
                        alpha = if (isDark) 0.45f else 0.75f
                    )
                },
                shadow = {
                    Shadow(
                        radius = 8.dp,
                        offset = DpOffset(0.dp, 2.dp),
                        color = Color.Black.copy(alpha = if (isDark) 0.25f else 0.14f)
                    )
                },
                contentAlignment = Alignment.CenterStart
            ) {
                // 1. Trailing Droplet (Origin Droplet during transition or drag)
                if (isTransitioning && trailScale > 0.05f) {
                    val trailYOffset = with(density) { ((pillHeightPx - currentTrailHeight.toPx()) / 2f).roundToInt() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(trailDropletX.roundToInt(), trailYOffset) }
                            .size(currentTrailWidth, currentTrailHeight)
                            .glassSurface(
                                shape = CapsuleShape,
                                dragging = true,
                                stretching = true,
                                interactiveHighlight = false,
                                onDrawSurface = { drawRect(dropletWashColor) }
                            )
                    )
                }

                // 2. Primary / Leading Droplet (Destination Droplet or active drag thumb)
                val leadYOffset = with(density) { ((pillHeightPx - currentLeadHeight.toPx()) / 2f).roundToInt() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(leadDropletX.roundToInt(), leadYOffset) }
                        .size(currentLeadWidth, currentLeadHeight)
                        .glassSurface(
                            shape = CapsuleShape,
                            dragging = true,
                            stretching = true,
                            interactiveHighlight = true,
                            onDrawSurface = { drawRect(dropletWashColor) }
                        )
                )
            }
        }

        // 7 Day Labels & Touch Targets overlay
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            weekDays.forEach { date ->
                val isSelected = date.isEqual(selectedDate)
                val isToday = date.isEqual(LocalDate.now())
                val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US).uppercase()
                val dateText = date.dayOfMonth.toString()

                // CFTheme.unselectedDayCapsuleFill
                val unselectedPillFill = if (!isSelected) {
                    if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.035f)
                } else Color.Transparent

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .iosClickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDateSelected(date)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(pillHeight)
                            .background(unselectedPillFill, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayName,
                                color = when {
                                    isSelected -> if (isDark) Color.Black.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.90f)
                                    else -> TextSecondary
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dateText,
                                color = when {
                                    isSelected -> if (isDark) Color.Black else Color.White
                                    else -> TextPrimary
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(3.dp))
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .background(
                                            color = if (isDark) Color(0xFF0099FF) else Color.White,
                                            shape = CircleShape
                                        )
                                )
                            } else if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .background(
                                            color = Color(0xFF007AFF).copy(alpha = 0.75f),
                                            shape = CircleShape
                                        )
                                )
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
