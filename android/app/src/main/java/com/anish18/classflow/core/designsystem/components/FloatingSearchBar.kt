package com.anish18.classflow.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthInset
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyRegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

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
    buttonSize: Dp = 62.dp,
    barHeight: Dp = 50.dp,
    panelGap: Dp = 12.dp,
    showButton: Boolean = true,
    onButtonPositioned: ((Rect) -> Unit)? = null
) {
    val density = LocalDensity.current
    val layoutSpec = LocalClassFlowLayoutSpec.current
    val horizontalPad = layoutSpec.horizontalPadding
    val bottomPad = layoutSpec.bottomBarBottomPadding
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
    val imeHeightAboveNav = (imeBottomDp - navBottomDp).coerceAtLeast(0.dp)

    // Track live WindowInsets.ime directly with no spring lag so the bar rides Gboard frame-for-frame.
    val basePanelRise = buttonSize + panelGap
    val livePanelRise = maxOf(basePanelRise, imeHeightAboveNav + 8.dp - bottomPad)

    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
        label = "search_menu"
    )

    val iconRotation by animateFloatAsState(
        targetValue = if (isOpen) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "search_icon_rotation"
    )

    val contentColor = if (isDark) Color.White else Color(0xFF0B0F16)

    LaunchedEffect(isOpen) {
        if (isOpen) {
            kotlinx.coroutines.delay(160)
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
    val totalRisePx = with(density) { lerp(0.dp, livePanelRise, progressClamped).toPx() }
    val groupHeight = bottomPad + barHeight + livePanelRise + 8.dp

    if (!showButton && !isOpen && progress <= 0.005f) return

    if (isOpen || progress > 0.005f) {
        BackHandler(onBack = onDismiss)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(groupHeight),
        contentAlignment = Alignment.BottomEnd
    ) {
        val fullBarWidth = (maxWidth - horizontalPad * 2).coerceAtLeast(buttonSize)
        val currentBarWidth = lerp(buttonSize, fullBarWidth, progressClamped)
        val currentBarHeight = lerp(buttonSize, barHeight, progressClamped)

        // Search Input Typebox — crisp frosted Liquid Glass with drag-to-dismiss & live IME tracking
        if (progress > 0.005f) {
            var dragDismissOffset by remember { mutableFloatStateOf(0f) }
            val animatedDragDismiss by animateFloatAsState(
                targetValue = dragDismissOffset,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 480f),
                label = "search_drag_dismiss"
            )
            Box(
                modifier = Modifier
                    .padding(end = horizontalPad, bottom = bottomPad)
                    .offset { IntOffset(0, (-totalRisePx + animatedDragDismiss.coerceAtLeast(0f)).roundToInt()) }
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
                            applyRegularGlass(
                                density = density,
                                isLightTheme = !isDark,
                                tint = if (isDark) Color(0xFF1F1F23) else Color.White,
                                tintAmount = if (isDark) 0.80f else 0.88f,
                                frostDp = 18.dp,
                                refractionHeightDp = 8.dp,
                                refractionAmountDp = 12.dp,
                                lightIntensity = if (isDark) 0.50f else 0.62f,
                                rimWrap = 0.22f,
                            )
                        },
                        specular = if (LiquidGlass.supportsRefraction) null else {
                            { LiquidSpecular.Default }
                        },
                        depthShadow = {
                            LiquidDepthShadow(
                                radius = 18.dp,
                                offset = DpOffset(0.dp, 5.dp),
                                color = Color.Black.copy(alpha = if (!isDark) 0.09f else 0.36f)
                            )
                        },
                        onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                            {
                                val containerColor = if (!isDark) {
                                    Color.White.copy(alpha = 0.94f)
                                } else {
                                    Color(0xFF1F1F23).copy(alpha = 0.92f)
                                }
                                drawRect(containerColor)
                            }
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
                            .padding(start = 16.dp, end = if (query.isNotEmpty()) 8.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = PhosphorIcons.Bold.MagnifyingGlass,
                            contentDescription = "Search",
                            tint = contentColor.copy(alpha = 0.58f),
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
                                    color = contentColor.copy(alpha = 0.42f),
                                    fontSize = 15.5.sp,
                                    fontFamily = InterFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                    fontSize = 15.5.sp,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    keyboardController?.hide()
                                }),
                                cursorBrush = SolidColor(if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF))
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClickLabel = "Clear search"
                                    ) {
                                        onQueryChange("")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = PhosphorIcons.Bold.XCircle,
                                    contentDescription = "Clear",
                                    tint = contentColor.copy(alpha = 0.48f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showButton) {
            LiquidFloatingActionOrb(
                onClick = onToggleOpen,
                contentDescription = if (isOpen) "Close Search" else "Open Search",
                buttonSize = buttonSize,
                backdrop = backdrop,
                liquidBackdrop = effectiveLiquidGlassBackdrop,
                onButtonPositioned = onButtonPositioned,
                modifier = Modifier.padding(end = 16.dp, bottom = 14.dp)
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
