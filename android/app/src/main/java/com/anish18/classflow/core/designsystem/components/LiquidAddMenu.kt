package com.anish18.classflow.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Plus
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedCornerStyle
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign

private val QuickAddOpenSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 460f)
private val QuickAddCloseSpring = spring<Float>(dampingRatio = 0.90f, stiffness = 600f)

/**
 * Data model for an individual item inside [LiquidAddMenu].
 */
data class LiquidAddMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val tint: Color = Color.Unspecified,
    val showDividerBefore: Boolean = false,
    val onClick: () -> Unit
)

/**
 * 1:1 iOS Liquid Glass Floating Add Action Button & Pop-Up Quick Add Menu.
 * Uses constant measured geometry with GPU-accelerated [graphicsLayer] pivot scaling and
 * live frosted [drawLiquidGlass] refraction over screen content.
 */
@Composable
fun LiquidAddMenu(
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit,
    items: List<LiquidAddMenuItem>,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accentColor: Color = Color.Unspecified,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    buttonSize: Dp = 60.dp,
    panelWidth: Dp = 232.dp,
    panelHeight: Dp = 310.dp,
    panelGap: Dp = 10.dp,
    onButtonPositioned: ((Rect) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = ThemeState.isDark

    val localLiquidBackdrop = LocalLiquidGlassBackdrop.current
    val effectiveLiquidGlassBackdrop: LiquidGlassBackdrop = when {
        liquidBackdrop !is LiquidEmptySource -> liquidBackdrop
        localLiquidBackdrop != null && localLiquidBackdrop !is LiquidEmptySource -> localLiquidBackdrop
        else -> remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
    }
    effectiveLiquidGlassBackdrop.readSamplingState()

    val transition = updateTransition(isOpen, label = "quick_add_menu")
    val progress by transition.animateFloat(
        transitionSpec = {
            when {
                initialState == targetState -> snap()
                targetState -> QuickAddOpenSpring
                else -> QuickAddCloseSpring
            }
        },
        label = "add_menu_progress"
    ) { open -> if (open) 1f else 0f }

    val closing = !transition.targetState
    val isMenuAlive = isOpen || progress > 0.005f

    val contentColor = if (isDark) Color.White else Color(0xFF0B0F16)
    val panelSurfaceColor = if (isDark) {
        Color(0xFF1F1F24).copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }

    if (isMenuAlive) {
        BackHandler(enabled = isOpen, onBack = onDismiss)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        contentAlignment = Alignment.BottomEnd
    ) {
        if (isMenuAlive) {
            var hoveredIndex by remember(isOpen) { mutableIntStateOf(-1) }
            var dragStretchY by remember(isOpen) { mutableFloatStateOf(0f) }
            var dragStretchX by remember(isOpen) { mutableFloatStateOf(0f) }
            var menuPanelHeightPx by remember { mutableFloatStateOf(with(density) { panelHeight.toPx() }) }
            val itemYBounds = remember(isOpen) { mutableStateMapOf<Int, Pair<Float, Float>>() }
            val stretchScaleY by animateFloatAsState(
                targetValue = 1f + min(0.14f, abs(dragStretchY) / 180f),
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
                label = "menu_stretch_y"
            )
            val stretchScaleX by animateFloatAsState(
                targetValue = 1f - min(0.045f, abs(dragStretchY) / 520f),
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
                label = "menu_stretch_x"
            )
            val animatedOffsetY by animateFloatAsState(
                targetValue = dragStretchY * 0.35f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                label = "menu_drag_offset_y"
            )
            val animatedOffsetX by animateFloatAsState(
                targetValue = dragStretchX * 0.25f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                label = "menu_drag_offset_x"
            )
            val rowHighlightColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

            val animMorph = progress.coerceAtLeast(0f)
            val containerAlpha = if (closing) {
                ((progress - 0.04f) / 0.96f).coerceIn(0f, 1f)
            } else {
                (progress / 0.24f).coerceIn(0f, 1f)
            }
            val itemsAlpha = if (closing) {
                ((progress - 0.22f) / 0.78f).coerceIn(0f, 1f)
            } else {
                ((progress - 0.08f) / 0.52f).coerceIn(0f, 1f)
            }
            val anchorRisePx = with(density) { (buttonSize + panelGap).toPx() }
            val startTranslateY = with(density) { (buttonSize * 0.45f).toPx() }

            Box(
                modifier = Modifier
                    .padding(end = 16.dp, bottom = 14.dp + buttonSize + panelGap)
                    .width(panelWidth)
                    .heightIn(min = panelHeight)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.86f, 1.0f)
                        scaleX = lerp(0.16f, 1f, animMorph) * stretchScaleX
                        scaleY = lerp(0.12f, 1f, animMorph) * stretchScaleY
                        translationX = animatedOffsetX
                        translationY = lerp(startTranslateY, 0f, animMorph) + animatedOffsetY
                        alpha = containerAlpha
                    }
                    .onSizeChanged { size ->
                        if (size.height > 0) menuPanelHeightPx = size.height.toFloat()
                    }
                    .drawLiquidGlass(
                        backdrop = effectiveLiquidGlassBackdrop,
                        shape = { LiquidRoundedRectangle(26.dp, LiquidRoundedCornerStyle.Continuous) },
                        effects = {
                            applyLiquidGlassEffects(
                                density = density,
                                adaptiveLuminance = false,
                                luminance = if (!isDark) 0.72f else 0.26f,
                                blurRadiusPx = with(density) { 26.dp.toPx() },
                                refractionHeightPx = with(density) { 20.dp.toPx() },
                                refractionAmountPx = with(density) { 36.dp.toPx() },
                                useVibrancy = true
                            )
                        },
                        specular = {
                            LiquidSpecular.Default.copy(alpha = if (!isDark) 0.36f else 0.22f)
                        },
                        depthShadow = { LiquidDepthShadow.Default },
                        onDrawSurface = { drawRect(panelSurfaceColor) }
                    )
                    .pointerInput(isOpen, items) {
                        if (!isOpen || items.isEmpty()) return@pointerInput
                        var totalDy = 0f
                        var totalDx = 0f
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                totalDy = 0f
                                totalDx = 0f
                                val hitIdx = itemYBounds.entries.firstOrNull { (_, range) ->
                                    startOffset.y >= range.first && startOffset.y <= range.second
                                }?.key
                                val nextIdx = hitIdx ?: run {
                                    val headerOffsetPx = with(density) { 28.dp.toPx() }
                                    val bodyHeight = (menuPanelHeightPx - headerOffsetPx).coerceAtLeast(1f)
                                    val relY = (startOffset.y - headerOffsetPx).coerceIn(0f, bodyHeight - 1f)
                                    ((relY / bodyHeight) * items.size).toInt().coerceIn(0, items.lastIndex)
                                }
                                hoveredIndex = nextIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDragEnd = {
                                val selectedIdx = hoveredIndex
                                val dist = hypot(totalDx, totalDy)
                                hoveredIndex = -1
                                dragStretchY = 0f
                                dragStretchX = 0f
                                if (dist >= 6f && selectedIdx in items.indices) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismiss()
                                    items[selectedIdx].onClick()
                                } else if (totalDy > anchorRisePx * 0.6f && selectedIdx == -1) {
                                    onDismiss()
                                }
                            },
                            onDragCancel = {
                                hoveredIndex = -1
                                dragStretchY = 0f
                                dragStretchX = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDx += dragAmount.x
                                totalDy += dragAmount.y
                                val y = change.position.y
                                val hitIdx = itemYBounds.entries.firstOrNull { (_, range) ->
                                    y >= range.first && y <= range.second
                                }?.key ?: -1
                                if (hitIdx != hoveredIndex) {
                                    hoveredIndex = hitIdx
                                    if (hitIdx != -1) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                val dampedY = sign(totalDy) * 24f * (1f - exp(-abs(totalDy) / 90f))
                                val dampedX = sign(totalDx) * 14f * (1f - exp(-abs(totalDx) / 110f))
                                dragStretchY = dampedY
                                dragStretchX = dampedX
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .graphicsLayer { alpha = itemsAlpha },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Quick Add",
                        color = contentColor.copy(alpha = 0.52f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = InterFontFamily,
                        modifier = Modifier.padding(start = 42.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)
                    )
                    items.forEachIndexed { index, item ->
                        if (index > 0 && item.showDividerBefore) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .height(0.5.dp)
                                    .background(
                                        if (isDark) Color.White.copy(alpha = 0.14f)
                                        else Color.Black.copy(alpha = 0.10f)
                                    )
                            )
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val isActive = hoveredIndex == index || isPressed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .onGloballyPositioned { coords ->
                                    val top = coords.positionInParent().y
                                    itemYBounds[index] = top to (top + coords.size.height.toFloat())
                                }
                                .background(
                                    color = if (isActive) rowHighlightColor else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .graphicsLayer {
                                    val rowScale = if (isActive) 1.015f else 1.0f
                                    scaleX = rowScale
                                    scaleY = rowScale
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismiss()
                                    item.onClick()
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.icon != null) {
                                val iconTint = if (item.tint.isSpecified) item.tint
                                else if (isDark) Color.White.copy(alpha = 0.90f)
                                else Color(0xFF1C1C1E).copy(alpha = 0.90f)

                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                text = item.label,
                                color = contentColor,
                                fontSize = 15.5.sp,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Action Button — positioned at bottom end, matching iOS (keeps crisp + icon even while Quick Add is open)
        Box(
            modifier = Modifier
                .padding(end = 16.dp, bottom = 14.dp)
                .size(buttonSize)
                .onGloballyPositioned { coordinates ->
                    onButtonPositioned?.invoke(coordinates.boundsInWindow())
                }
                .drawLiquidGlass(
                    backdrop = effectiveLiquidGlassBackdrop,
                    shape = { LiquidCapsule() },
                    specular = {
                        LiquidSpecular.Default.copy(
                            width = 0.70.dp,
                            blurRadius = 0.28.dp,
                            alpha = if (!isDark) 0.58f else 0.34f
                        )
                    },
                    depthShadow = {
                        LiquidDepthShadow(
                            radius = 16.dp,
                            offset = DpOffset(0.dp, 6.dp),
                            color = Color.Black.copy(alpha = if (!isDark) 0.10f else 0.40f)
                        )
                    },
                    effects = {
                        applyLiquidGlassEffects(
                            density = density,
                            adaptiveLuminance = false,
                            luminance = if (!isDark) 0.72f else 0.28f,
                            blurRadiusPx = with(density) { 2.0.dp.toPx() },
                            refractionHeightPx = with(density) { 10.5.dp.toPx() },
                            refractionAmountPx = with(density) { 22.dp.toPx() },
                            depthEffect = true,
                            useVibrancy = true
                        )
                    },
                    onDrawSurface = {
                        val containerColor = if (!isDark) {
                            Color(0xFFFAFAFC).copy(alpha = 0.42f)
                        } else {
                            Color(0xFF17171C).copy(alpha = 0.24f)
                        }
                        drawRect(containerColor)
                    }
                )
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            tryAwaitRelease()
                        },
                        onTap = {
                            onToggleOpen()
                        }
                    )
                }
                .semantics {
                    role = Role.Button
                    contentDescription = if (isOpen) "Close menu" else "Add item"
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PhosphorIcons.Bold.Plus,
                contentDescription = null,
                tint = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000),
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        val s = 1f - 0.06f * progress.coerceIn(0f, 1f)
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}
