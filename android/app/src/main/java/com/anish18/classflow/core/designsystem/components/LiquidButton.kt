package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.R
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27FloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FloatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.engine.interaction.InteractiveHighlight
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.NeonBlue
import com.anish18.classflow.core.designsystem.theme.NeonRed
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue
import dev.chrisbanes.haze.HazeState

fun Modifier.iosClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    isInteractive: Boolean = true,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit
) = LiquidButton(
    onClick = onClick,
    modifier = modifier,
    backdrop = backdrop,
    tint = tint,
    surfaceColor = surfaceColor,
    shape = Capsule(),
    enabled = enabled,
    isInteractive = isInteractive,
    content = content
)

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    accentColor: Color = Color.Unspecified,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    cornerRadius: Dp = 24.dp,
    shape: Shape? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    enabled: Boolean = true,
    isInteractive: Boolean = true,
    consumesDrag: Boolean = true,
    hazeState: HazeState? = null,
    content: @Composable RowScope.() -> Unit
) {
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 14.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.08f,
        glowIntensity = 0.22f,
    )
    val buttonShape = remember(shape, cornerRadius) {
        shape ?: if (cornerRadius >= 24.dp) Capsule() else RoundedRectangle(cornerRadius)
    }
    val finalTint = when {
        tint.isSpecified -> tint
        accentColor.isSpecified && accentColor != NeonBlue && accentColor != Color.Transparent -> accentColor
        else -> Color.Unspecified
    }

    val indication = if (isInteractive) null else LocalIndication.current

    Row(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { buttonShape },
                layerBlock = if (isInteractive) {
                    { with(buttonMotion) { applyTransform() } }
                } else null,
                effects = {
                    vibrancy()
                    blur(2.dp.toPx())
                    lens(12.dp.toPx(), 24.dp.toPx())
                },
                onDrawSurface = {
                    if (surfaceColor.isSpecified && surfaceColor != Color.Unspecified) {
                        drawRect(surfaceColor)
                    } else if (finalTint.isSpecified && finalTint != Color.Unspecified) {
                        drawRect(finalTint.copy(alpha = if (ThemeState.isDark) 0.18f else 0.12f))
                    }
                }
            )
            .height(48.dp)
            .clip(buttonShape)
            .then(
                if (isInteractive) {
                    Modifier
                        .then(buttonMotion.highlightModifier { buttonShape })
                        .liquidGlassButtonInput(
                            motion = buttonMotion,
                            enabled = enabled,
                            consumesDrag = consumesDrag,
                            onClick = onClick
                        )
                } else {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = indication,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick
                    )
                }
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun LiquidSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    accentColor: Color = Color.Unspecified,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    enabled: Boolean = true,
    hazeState: HazeState? = null,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val surfaceColor = if (accentColor.isSpecified) {
        accentColor.copy(alpha = if (isDark) 0.18f else 0.14f)
    } else {
        if (isDark) Color(0xFF1C1C1E).copy(alpha = 0.12f) else Color(0xFF000000).copy(alpha = 0.06f)
    }
    LiquidButton(
        onClick = onClick,
        modifier = modifier,
        backdrop = backdrop,
        surfaceColor = surfaceColor,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        enabled = enabled,
        isInteractive = true,
        hazeState = hazeState,
        content = content
    )
}

@Composable
fun LiquidDangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    enabled: Boolean = true,
    hazeState: HazeState? = null,
    content: @Composable RowScope.() -> Unit
) = LiquidButton(
    onClick = onClick,
    modifier = modifier,
    backdrop = backdrop,
    accentColor = NeonRed,
    tint = NeonRed,
    cornerRadius = cornerRadius,
    contentPadding = contentPadding,
    enabled = enabled,
    isInteractive = true,
    hazeState = hazeState,
    content = content
)

@Composable
fun LiquidDialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    accentColor: Color = Color.Unspecified,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    hazeState: HazeState? = null,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val buttonTint = when {
        !enabled -> Color.Unspecified
        isDestructive -> NeonRed
        isPrimary -> if (accentColor.isSpecified && accentColor != Color.White && accentColor != WaterBlue) accentColor else Color(0xFF007AFF)
        else -> Color.Unspecified
    }
    val buttonSurface = when {
        !enabled -> if (isDark) Color(0xFFFFFFFF).copy(alpha = 0.08f) else Color(0xFF000000).copy(alpha = 0.05f)
        isDestructive || isPrimary -> Color.Unspecified
        else -> if (isDark) Color(0xFFFFFFFF).copy(alpha = 0.12f) else Color(0xFF000000).copy(alpha = 0.06f)
    }
    LiquidButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier.height(48.dp),
        backdrop = backdrop,
        tint = buttonTint,
        surfaceColor = buttonSurface,
        shape = Capsule(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        enabled = enabled,
        isInteractive = true,
        hazeState = null,
        content = content
    )
}

@Composable
fun LiquidDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    accentColor: Color = WaterBlue,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    hazeState: HazeState? = null
) {
    val isDark = ThemeState.isDark
    val textColor = when {
        enabled -> if (isDestructive || isPrimary || isDark) Color.White else Color(0xFF000000)
        else -> if (isDark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.35f)
    }
    LiquidDialogButton(
        onClick = onClick,
        modifier = modifier,
        backdrop = backdrop,
        accentColor = accentColor,
        isPrimary = isPrimary,
        isDestructive = isDestructive,
        enabled = enabled,
        hazeState = hazeState
    ) {
        Text(
            text = text,
            color = textColor,
            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 15.sp
        )
    }
}

@Composable
fun LiquidIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    tint: Color = Color.White,
    accentColor: Color? = null,
    backgroundColor: Color? = null,
    surfaceColor: Color = backgroundColor ?: Color.Unspecified,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    shape: Shape = CircleShape,
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    consumesDrag: Boolean = true
) {
    val isDark = ThemeState.isDark
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 13.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.22f,
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.4f
            }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    vibrancy()
                    blur(2.dp.toPx())
                    lens(12.dp.toPx(), 24.dp.toPx())
                },
                onDrawSurface = {
                    val color = accentColor ?: surfaceColor
                    if (color.isSpecified && color != Color.Unspecified) {
                        drawRect(color)
                    } else if (isDark) {
                        drawRect(Color.White.copy(alpha = 0.08f))
                    } else {
                        drawRect(Color.Black.copy(alpha = 0.04f))
                    }
                }
            )
            .border(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                shape = shape
            )
            .clip(shape)
            .then(buttonMotion.highlightModifier { shape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = enabled,
                consumesDrag = consumesDrag,
                contentDescription = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun LiquidTransparentIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    tint: Color = TextPrimary,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    enabled: Boolean = true
) {
    val isDark = ThemeState.isDark
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.20f,
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    vibrancy()
                    blur(2.dp.toPx())
                    lens(12.dp.toPx(), size.toPx())
                },
                onDrawSurface = {
                    if (isDark) {
                        drawRect(Color.White.copy(alpha = 0.04f))
                    } else {
                        drawRect(Color.Black.copy(alpha = 0.02f))
                    }
                }
            )
            .border(
                width = 0.8.dp,
                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                shape = CircleShape
            )
            .clip(CircleShape)
            .then(buttonMotion.highlightModifier { CircleShape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = enabled,
                consumesDrag = true,
                contentDescription = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun LiquidGlassTodayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    hazeState: HazeState? = null
) {
    if (visible) {
        val isDark = ThemeState.isDark
        LiquidGlassButton(
            onClick = onClick,
            modifier = modifier.height(36.dp),
            surfaceColor = Color.Unspecified
        ) {
            Text(
                text = "Today",
                color = if (isDark) Color.White else Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun GlassTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = NeonBlue,
    enabled: Boolean = true
) {
    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        enabled = enabled,
        surfaceColor = color.copy(alpha = if (ThemeState.isDark) 0.16f else 0.10f)
    ) {
        Text(
            text = text,
            color = if (enabled) color else color.copy(alpha = 0.40f),
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        enabled = enabled
    ) {
        content()
    }
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
    enabled: Boolean = true,
    isVisible: Boolean = true,
    onPositioned: ((Rect) -> Unit)? = null
) {
    if (!isVisible) return

    val isDark = ThemeState.isDark
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 14.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.22f,
    )

    val fillTop = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f)
    val fillBottom = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.35f)
    val borderTop = if (isDark) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.14f)
    val borderBottom = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.04f)
    val sheenAlpha = if (isDark) 0.32f else 0.55f

    Box(
        modifier = modifier
            .size(size)
            .onGloballyPositioned { coordinates ->
                if (coordinates.isAttached) {
                    onPositioned?.invoke(coordinates.boundsInRoot())
                }
            }
            .graphicsLayer {
                with(buttonMotion) { applyTransform() }
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(CircleShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(fillTop, fillBottom)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(borderTop, borderBottom)
                ),
                shape = CircleShape
            )
            .then(buttonMotion.highlightModifier { CircleShape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = enabled,
                consumesDrag = true,
                contentDescription = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.50f)
                .align(Alignment.TopCenter)
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = sheenAlpha),
                            Color.Transparent
                        )
                    )
                )
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isDark) tint else tint.copy(alpha = 0.85f),
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Floating iOS 26/27 circular Liquid Glass back chevron (`<`) button used across pushed subpages.
 */
@Composable
fun LiquidBackCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Back",
    backdrop: Backdrop = LocalBackdrop.current,
    size: Dp = 38.dp
) {
    val isDark = ThemeState.isDark
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.22f,
    )
    val surfaceColor = if (isDark) Color(0xFF1E1E22).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val borderBrush = remember(isDark) {
        Brush.linearGradient(
            if (isDark) listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.09f))
            else listOf(Color.White.copy(alpha = 0.94f), Color.Black.copy(alpha = 0.08f))
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    vibrancy()
                    blur(14.dp.toPx())
                    lens(8.dp.toPx(), 16.dp.toPx())
                },
                onDrawSurface = { drawRect(surfaceColor) }
            )
            .clip(CircleShape)
            .then(buttonMotion.highlightModifier { CircleShape })
            .border(0.8.dp, borderBrush, CircleShape)
            .liquidGlassButtonInput(
                motion = buttonMotion,
                consumesDrag = true,
                contentDescription = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = com.anish18.classflow.core.designsystem.icons.AppIcons.Back,
            contentDescription = contentDescription,
            tint = if (isDark) Color.White else Color(0xFF1C1C1E),
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Floating iOS 26/27 Liquid Glass toolbar capsule pill (used for "Today" jump actions).
 */
@Composable
fun LiquidHeaderTextPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    textColor: Color? = null,
    height: Dp = 40.dp,
    horizontalPadding: Dp = 14.dp
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val resolvedColor = textColor ?: if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.5.dp,
        maxTravel = 11.dp,
        dragResponse = 0.26f,
        stretchAmount = 0.08f,
        glowIntensity = 0.20f,
    )

    Box(
        modifier = modifier
            .height(height)
            .drawLiquidGlass(
                backdrop = liquidBackdrop,
                shape = { LiquidCapsule() },
                specular = if (LiquidGlass.supportsRefraction) null else {
                    { ios27FallbackSpecular(!isDark) }
                },
                depthShadow = { ios27FloatingChromeDepthShadow(!isDark) },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    applyIos27FloatingChromeGlass(
                        density = density,
                        isLightTheme = !isDark,
                    )
                },
                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                    { drawRect(ios27FallbackSurfaceColor(!isDark)) }
                }
            )
            .then(buttonMotion.highlightModifier { CircleShape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                consumesDrag = true,
                contentDescription = text,
                onClick = onClick
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFontFamily,
            color = resolvedColor,
            maxLines = 1
        )
    }
}

/**
 * Floating iOS 26/27 circular Liquid Glass Flow AI button (`✦`) matching iOS HomeView toolbar orb.
 */
@Composable
fun LiquidFlowAiOrbButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    size: Dp = 44.dp
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val sparkleTint = if (isDark) Color(0xFF19A8FF) else Color(0xFF007AFF)
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.085f,
        glowIntensity = 0.22f,
    )

    Box(
        modifier = modifier
            .size(size)
            .drawLiquidGlass(
                backdrop = liquidBackdrop,
                shape = { LiquidCapsule() },
                specular = if (LiquidGlass.supportsRefraction) null else {
                    { ios27FallbackSpecular(!isDark) }
                },
                depthShadow = { ios27FloatingChromeDepthShadow(!isDark) },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                effects = {
                    applyIos27FloatingChromeGlass(
                        density = density,
                        isLightTheme = !isDark,
                    )
                },
                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                    { drawRect(ios27FallbackSurfaceColor(!isDark)) }
                }
            )
            .then(buttonMotion.highlightModifier { CircleShape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                consumesDrag = true,
                contentDescription = "Open Flow AI",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_settings_sparkles),
            contentDescription = "Open Flow AI",
            tint = sparkleTint,
            modifier = Modifier.size(width = 18.dp, height = 23.dp)
        )
    }
}
