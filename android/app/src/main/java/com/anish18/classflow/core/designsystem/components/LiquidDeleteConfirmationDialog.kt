package com.anish18.classflow.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27RegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedCornerStyle
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlinx.coroutines.launch

enum class LiquidAlertActionRole {
    Default,
    Primary,
    Destructive,
    Cancel
}

data class LiquidAlertAction(
    val label: String,
    val role: LiquidAlertActionRole = LiquidAlertActionRole.Default,
    val accentColor: Color? = null,
    val dismissOnClick: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Centered iOS 26 / iOS 27 Liquid Glass alert dialog:
 * - Uses native AGSL `applyIos27RegularGlass` inside the root `LiquidSheetPortal` so underlying
 *   screen icons/toggles glow and refract softly through both the alert card and capsule pills
 * - Zero artificial white outline border (relies on optical shader rim/contour + depth shadow)
 * - Concentric 35dp outer radius wrapping vertically stacked 46dp borderless glass capsule pills
 * - Left-aligned title & supporting message hierarchy matching iOS 27 alerts 1:1
 */
@Composable
fun LiquidAlertDialog(
    title: String,
    message: String? = null,
    actions: List<LiquidAlertAction>,
    onDismiss: () -> Unit
) {
    val portal = LocalLiquidSheetPortal.current
    val callerLiquidBackdrop = LocalLiquidGlassBackdrop.current ?: LocalBackdrop.current.toLiquidGlassBackdrop()

    if (portal != null) {
        val portalToken = remember { Any() }
        val latestSlot by rememberUpdatedState<@Composable () -> Unit> {
            BackHandler(enabled = true, onBack = onDismiss)
            LiquidAlertDialogContent(
                title = title,
                message = message,
                actions = actions,
                liquidBackdrop = callerLiquidBackdrop,
                useLiveGlass = true,
                onDismiss = onDismiss
            )
        }
        DisposableEffect(portal, portalToken) {
            portal.entries[portalToken] = @Composable { latestSlot() }
            onDispose {
                portal.entries.remove(portalToken)
            }
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            LiquidAlertDialogContent(
                title = title,
                message = message,
                actions = actions,
                liquidBackdrop = callerLiquidBackdrop,
                useLiveGlass = false,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun LiquidAlertDialogContent(
    title: String,
    message: String?,
    actions: List<LiquidAlertAction>,
    liquidBackdrop: LiquidGlassBackdrop,
    useLiveGlass: Boolean,
    onDismiss: () -> Unit
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val scale = remember { Animatable(0.92f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)
            )
        }
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 140)
            )
        }
    }

    val outerShape = remember { LiquidRoundedRectangle(36.dp, LiquidRoundedCornerStyle.Continuous) }
    val fallbackFill = if (isDark) Color(0xCC242428) else Color(0xE8F6F6FA)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1200f)
            .background(Color.Black.copy(alpha = (if (isDark) 0.20f else 0.12f) * alpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 314.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .then(
                    if (useLiveGlass) {
                        Modifier.drawLiquidGlass(
                            backdrop = liquidBackdrop,
                            shape = { outerShape },
                            effects = {
                                applyIos27RegularGlass(
                                    density = density,
                                    isLightTheme = !isDark,
                                    tint = if (isDark) Color(0xFF1F1F24) else Color.White,
                                    tintAmount = if (isDark) 0.16f else 0.44f,
                                    frostDp = 14.dp,
                                    refractionHeightDp = 18.dp,
                                    refractionAmountDp = 34.dp,
                                    lightIntensity = 0.48f,
                                    contourStrength = 0.24f,
                                    bevelShadowStrength = 0.03f,
                                    rimWrap = 0.20f
                                )
                            },
                            specular = if (LiquidGlass.supportsRefraction) null else {
                                { LiquidSpecular.Default }
                            },
                            depthShadow = {
                                LiquidDepthShadow(
                                    radius = 28.dp,
                                    offset = DpOffset(0.dp, 8.dp),
                                    color = Color.Black.copy(alpha = if (isDark) 0.46f else 0.16f)
                                )
                            },
                            nestedGlassSource = null,
                            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                { drawRect(fallbackFill) }
                            }
                        )
                    } else {
                        Modifier.background(fallbackFill, outerShape)
                    }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, end = 13.dp, top = 20.dp, bottom = 13.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = title,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        letterSpacing = (-0.2).sp,
                        textAlign = TextAlign.Start
                    )

                    if (!message.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = message,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = InterFontFamily,
                            color = if (isDark) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.65f),
                            textAlign = TextAlign.Start,
                            lineHeight = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    actions.forEach { action ->
                        LiquidAlertPillButton(
                            action = action,
                            onDismiss = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidAlertPillButton(
    action: LiquidAlertAction,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pillBrush = remember(isDark, isPressed) {
        if (isDark) {
            val boost = if (isPressed) 0.08f else 0f
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.135f + boost),
                    Color.White.copy(alpha = 0.085f + boost)
                )
            )
        } else {
            val boost = if (isPressed) 0.05f else 0f
            Brush.verticalGradient(
                listOf(
                    Color.Black.copy(alpha = 0.06f + boost),
                    Color.Black.copy(alpha = 0.04f + boost)
                )
            )
        }
    }

    val textColor = when (action.role) {
        LiquidAlertActionRole.Destructive -> action.accentColor ?: if (isDark) Color(0xFFFF4F44) else Color(0xFFFF3B30)
        LiquidAlertActionRole.Primary,
        LiquidAlertActionRole.Cancel -> action.accentColor ?: if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
        LiquidAlertActionRole.Default -> action.accentColor ?: TextPrimary
    }

    Box(
        modifier = modifier
            .height(46.dp)
            .clip(CircleShape)
            .background(pillBrush, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    action.onClick()
                    if (action.dismissOnClick) {
                        onDismiss()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = action.label,
            fontSize = 16.sp,
            fontWeight = if (action.role == LiquidAlertActionRole.Default) FontWeight.Medium else FontWeight.SemiBold,
            fontFamily = InterFontFamily,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

/**
 * Centered iOS 26 / iOS 27 Liquid Glass destructive / confirmation alert shown before delete operations.
 */
@Composable
fun LiquidDeleteConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    cancelLabel: String = "Cancel",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    LiquidAlertDialog(
        title = title,
        message = message,
        actions = listOf(
            LiquidAlertAction(
                label = confirmLabel,
                role = if (isDestructive) LiquidAlertActionRole.Destructive else LiquidAlertActionRole.Primary,
                dismissOnClick = true,
                onClick = onConfirm
            ),
            LiquidAlertAction(
                label = cancelLabel,
                role = LiquidAlertActionRole.Cancel,
                dismissOnClick = true,
                onClick = {}
            )
        ),
        onDismiss = onDismiss
    )
}
