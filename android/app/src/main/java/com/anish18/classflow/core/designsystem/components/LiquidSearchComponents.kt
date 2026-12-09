package com.anish18.classflow.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.X
import com.adamglin.phosphoricons.bold.XCircle
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyLiquidGlassEffects
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.roundToInt

private val CapsuleShape: Shape = Capsule()

@Composable
fun BoxScope.LiquidSearchMenu(
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    buttonSize: Dp = 60.dp,
    barHeight: Dp = 52.dp,
    panelGap: Dp = 12.dp,
    onButtonPositioned: ((Rect) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val fullBarWidth = screenWidth - 32.dp
    val isDark = ThemeState.isDark

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    val localLiquidBackdrop = LocalLiquidGlassBackdrop.current
    val effectiveLiquidGlassBackdrop: LiquidGlassBackdrop = when {
        liquidBackdrop !is LiquidEmptySource -> liquidBackdrop
        localLiquidBackdrop != null && localLiquidBackdrop !is LiquidEmptySource -> localLiquidBackdrop
        else -> remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
    }
    effectiveLiquidGlassBackdrop.readSamplingState()

    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val navBottomDp = with(density) { navBottom.toDp() }
    val imeBottom = WindowInsets.ime.getBottom(density)
    val imeBottomDp = with(density) { imeBottom.toDp() }
    val isImeVisible = imeBottomDp > navBottomDp + 16.dp
    val imeHeightAboveNav = (imeBottomDp - navBottomDp).coerceAtLeast(0.dp)

    // Base resting rise when keyboard is not visible: sits directly above the FAB with panelGap
    val basePanelRise = buttonSize + panelGap

    // When IME is up, position typebox right above the keyboard top (exactly 8.dp margin, no extra dp)
    // Since the typebox has bottom padding of 16.dp, targetRise ensures:
    // bottomOfBox = 16.dp + targetRise = imeHeightAboveNav + 8.dp
    val targetPanelRise = if (isImeVisible) {
        (imeHeightAboveNav + 8.dp - 16.dp).coerceAtLeast(basePanelRise)
    } else {
        basePanelRise
    }

    val animatedPanelRise by animateDpAsState(
        targetValue = targetPanelRise,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "search_typebox_panel_rise"
    )

    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "search_menu"
    )

    val iconRotation by animateFloatAsState(
        targetValue = if (isOpen) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "search_icon_rotation"
    )

    val contentColor = if (isDark) Color.White else Color(0xFF000000)

    LaunchedEffect(isOpen) {
        if (isOpen) {
            kotlinx.coroutines.delay(340)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) { }
        } else {
            try {
                focusManager.clearFocus()
                keyboardController?.hide()
            } catch (_: Exception) { }
        }
    }

    val progressClamped = progress.coerceIn(0f, 1f)
    val currentBarWidth = lerp(buttonSize, fullBarWidth, progressClamped)
    val currentBarHeight = lerp(buttonSize, barHeight, progressClamped)
    val totalRise = with(density) { lerp(0.dp, animatedPanelRise, progressClamped).toPx() }
    val currentRightPadding = lerp(20.dp, 16.dp, progressClamped)
    val groupHeight = buttonSize + barHeight + panelGap + 32.dp + (animatedPanelRise - basePanelRise).coerceAtLeast(0.dp)

    if (isOpen || progress > 0.005f) {
        BackHandler(onBack = onDismiss)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(groupHeight),
        contentAlignment = Alignment.BottomEnd
    ) {
        // Search Input Typebox — authentic Prismal AGSL Liquid Glass with drag-to-dismiss
        if (progress > 0.005f) {
            var dragDismissOffset by remember { mutableFloatStateOf(0f) }
            val animatedDragDismiss by animateFloatAsState(
                targetValue = dragDismissOffset,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 480f),
                label = "search_drag_dismiss"
            )
            Box(
                modifier = Modifier
                    .padding(end = currentRightPadding, bottom = 16.dp)
                    .offset { IntOffset(0, (-totalRise + animatedDragDismiss.coerceAtLeast(0f)).roundToInt()) }
                    .size(currentBarWidth, currentBarHeight)
                    .pointerInput(isOpen) {
                        if (!isOpen) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragDismissOffset > 56f) {
                                    dragDismissOffset = 0f
                                    onDismiss()
                                } else {
                                    dragDismissOffset = 0f
                                }
                            },
                            onDragCancel = { dragDismissOffset = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f || dragDismissOffset > 0f) {
                                    dragDismissOffset = (dragDismissOffset + dragAmount).coerceAtLeast(0f)
                                }
                            }
                        )
                    }
                    .graphicsLayer {
                        alpha = (progress * progress).coerceIn(0f, 1f)
                    }
                    .drawLiquidGlass(
                        backdrop = effectiveLiquidGlassBackdrop,
                        shape = { LiquidCapsule() },
                        effects = {
                            applyLiquidGlassEffects(
                                density = density,
                                adaptiveLuminance = false,
                                luminance = if (!isDark) 0.7f else 0.25f,
                                blurRadiusPx = with(density) { 22.dp.toPx() },
                                refractionHeightPx = with(density) { 14.dp.toPx() },
                                refractionAmountPx = with(density) { 20.dp.toPx() },
                                useVibrancy = true
                            )
                        },
                        specular = { LiquidSpecular.Default },
                        depthShadow = {
                            LiquidDepthShadow(
                                radius = 20.dp,
                                offset = DpOffset(0.dp, 4.dp),
                                color = Color.Black.copy(alpha = if (!isDark) 0.08f else 0.35f)
                            )
                        },
                        depthInset = {
                            LiquidDepthInset(
                                radius = 8.dp,
                                offset = DpOffset(0.dp, 2.dp),
                                color = Color.Black.copy(alpha = 0.12f),
                                alpha = 0.45f
                            )
                        },
                        onDrawSurface = {
                            val containerColor = if (!isDark) {
                                Color.White.copy(alpha = 0.90f)
                            } else {
                                Color(0xFF1C1C20).copy(alpha = 0.90f)
                            }
                            drawRect(containerColor)
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        try {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        } catch (_: Exception) { }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (progress > 0.15f) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = PhosphorIcons.Bold.MagnifyingGlass,
                            contentDescription = "Search",
                            tint = contentColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search settings, alerts, widgets...",
                                    color = contentColor.copy(alpha = 0.45f),
                                    fontSize = 15.sp,
                                    fontFamily = InterFontFamily,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                                textStyle = TextStyle(
                                    color = contentColor,
                                    fontSize = 15.sp,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    keyboardController?.hide()
                                }),
                                cursorBrush = SolidColor(if (isDark) Color(0xFF0091FF) else Color(0xFF0088FF))
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = PhosphorIcons.Bold.XCircle,
                                contentDescription = "Clear",
                                tint = contentColor.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onQueryChange("")
                                    }
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Surface(
                            modifier = Modifier.clickable { onDismiss() },
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                            border = BorderStroke(
                                0.5.dp,
                                if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                            )
                        ) {
                            Text(
                                text = "Done",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = InterFontFamily,
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Floating Action Button — STRICTLY FIXED at bottom right (never moves with keyboard or typebox)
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
                    contentDescription = if (isOpen) "Close Search" else "Open Search"
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isOpen) PhosphorIcons.Bold.X else PhosphorIcons.Bold.MagnifyingGlass,
                contentDescription = null,
                tint = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000),
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        rotationZ = iconRotation
                        val s = 1f - 0.06f * progress
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}

@Composable
fun BoxScope.LiquidSearchActionButton(
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    buttonSize: Dp = 60.dp,
    @Suppress("UNUSED_PARAMETER") slotSize: Dp = 56.dp
) {
    LiquidSearchMenu(
        isOpen = isOpen,
        onToggleOpen = onToggle,
        onDismiss = onToggle,
        query = "",
        onQueryChange = {},
        modifier = modifier,
        backdrop = backdrop,
        liquidBackdrop = liquidBackdrop,
        buttonSize = buttonSize
    )
}
