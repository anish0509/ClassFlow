package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val CapsuleShape = Capsule()

/**
 * Authentic Liquid Glass Week / Day Selector with Interactive Fluid Jelly Glide.
 *
 * - Follows horizontal day swipe gestures 1:1 live when [swipeDayPositionProvider] supplies
 *   an active fractional slot index within the current week.
 * - Uses a bouncy horizontal spring (`dampingRatio = 0.62f, stiffness = 340f`) when tapping a
 *   day pill directly, applying volume-preserving horizontal jelly stretch (`scaleX` / `scaleY`)
 *   and smooth text/dot contrast crossfading across slots.
 */
@Composable
fun LiquidWeekSelector(
    weekDays: List<LocalDate>,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    swipeDayPositionProvider: (() -> Float?)? = null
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
        val pillGap = 8.dp
        val pillWidth = ((maxWidth - pillGap * 6) / 7f).coerceAtLeast(36.dp)
        val pillHeight = 68.dp

        val maxWidthPx = with(density) { maxWidth.toPx() }
        val pillWidthPx = with(density) { pillWidth.toPx() }
        val pillHeightPx = with(density) { pillHeight.toPx() }
        val pillGapPx = with(density) { pillGap.toPx() }
        val slotStepPx = pillWidthPx + pillGapPx

        val currentPosAnim = remember { Animatable(targetDayIndex.toFloat()) }
        val liveDragVelocityAnim = remember { Animatable(0f) }
        val currentSwipeProvider by rememberUpdatedState(swipeDayPositionProvider)

        val activeSwipePos by remember {
            derivedStateOf { currentSwipeProvider?.invoke() }
        }
        val isLiveSwiping = activeSwipePos != null

        LaunchedEffect(weekDays.firstOrNull()) {
            var prevPos: Float? = null
            var prevTimeNs = System.nanoTime()
            var decayJob: Job? = null
            snapshotFlow { currentSwipeProvider?.invoke() }
                .collect { rawPos ->
                    val nowNs = System.nanoTime()
                    val dt = ((nowNs - prevTimeNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    prevTimeNs = nowNs
                    if (rawPos != null) {
                        val clamped = rawPos.coerceIn(0f, (weekDays.size - 1).coerceAtLeast(0).toFloat())
                        val instantVel = if (prevPos != null) (clamped - prevPos!!) / dt else 0f
                        prevPos = clamped
                        currentPosAnim.snapTo(clamped)
                        decayJob?.cancel()
                        decayJob = launch {
                            liveDragVelocityAnim.snapTo(instantVel.coerceIn(-28f, 28f))
                            liveDragVelocityAnim.animateTo(0f, animationSpec = tween(durationMillis = 140))
                        }
                    } else {
                        prevPos = null
                    }
                }
        }

        LaunchedEffect(targetDayIndex, isLiveSwiping) {
            val target = targetDayIndex.toFloat()
            if (!isLiveSwiping && abs(currentPosAnim.value - target) > 0.001f) {
                currentPosAnim.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = 340f
                    )
                )
            }
        }

        val currentPos = currentPosAnim.value
        val activeSpeedSlots = max(abs(currentPosAnim.velocity), abs(liveDragVelocityAnim.value))
        val normSpeed = (activeSpeedSlots / 18f).coerceIn(0f, 1f)
        val stretchX = 1f + 0.20f * normSpeed
        val squishY = 1f / sqrt(stretchX)

        val drawnWidthPx = pillWidthPx * stretchX
        val drawnHeightPx = pillHeightPx * squishY
        val centerX = currentPos * slotStepPx + pillWidthPx * 0.5f
        val leftX = (centerX - drawnWidthPx * 0.5f).coerceIn(
            -pillGapPx * 0.35f,
            (maxWidthPx - drawnWidthPx + pillGapPx * 0.35f).coerceAtLeast(0f)
        )
        val topY = (pillHeightPx - drawnHeightPx) * 0.5f
        val isMoving = activeSpeedSlots > 0.15f

        // Selected capsule fill matching iOS CFTheme.selectedDayCapsuleFill (white dark / blue light)
        val dropletWashColor = if (isDark) {
            Color.White.copy(alpha = 0.92f)
        } else {
            Color(0xFF007AFF)
        }

        // Single cohesive Liquid Glass Jelly Capsule sliding smoothly between slots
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
                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftX.roundToInt(), topY.roundToInt()) }
                        .size(
                            width = with(density) { drawnWidthPx.toDp() },
                            height = with(density) { drawnHeightPx.toDp() }
                        )
                        .glassSurface(
                            shape = CapsuleShape,
                            dragging = isMoving,
                            stretching = isMoving,
                            interactiveHighlight = true,
                            onDrawSurface = { drawRect(dropletWashColor) }
                        )
                )
            }
        }

        val selectedDayLabelColor = if (isDark) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.90f)
        val selectedDateNumberColor = if (isDark) Color.Black else Color.White
        val baseUnselectedTint = if (isDark) Color.White else Color.Black
        val baseUnselectedAlpha = if (isDark) 0.055f else 0.045f

        // 7 Day Labels & Touch Targets overlay with continuous contrast crossfade under the gliding pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(pillGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            weekDays.forEachIndexed { index, date ->
                val isToday = date.isEqual(LocalDate.now())
                val overlap = (1f - abs(currentPos - index.toFloat())).coerceIn(0f, 1f)
                val blend = overlap * overlap * (3f - 2f * overlap)

                val dayName = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US).uppercase()
                val dateText = date.dayOfMonth.toString()

                val unselectedPillFill = baseUnselectedTint.copy(alpha = baseUnselectedAlpha * (1f - blend))
                val dayNameColor = lerp(TextSecondary, selectedDayLabelColor, blend)
                val dateNumberColor = lerp(TextPrimary, selectedDateNumberColor, blend)

                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(pillHeight)
                        .background(unselectedPillFill, CircleShape)
                        .iosClickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDateSelected(date)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = dayName,
                            color = dayNameColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(
                                lineHeight = 13.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                        Text(
                            text = dateText,
                            color = dateNumberColor,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(
                                lineHeight = 20.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )

                        if (isToday || blend > 0.04f) {
                            val dotColor = if (isToday) {
                                lerp(
                                    Color(0xFF007AFF).copy(alpha = 0.80f),
                                    if (isDark) Color(0xFF0A84FF) else Color.White,
                                    blend
                                )
                            } else {
                                (if (isDark) Color(0xFF0A84FF) else Color.White).copy(alpha = blend)
                            }
                            val dotScale = if (isToday) 1f else lerp(0.55f, 1f, blend)
                            Box(
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(4.dp * dotScale)
                                    .background(
                                        color = dotColor,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
